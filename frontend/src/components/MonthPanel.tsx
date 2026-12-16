import Cancel from '@mui/icons-material/Cancel';
import EditNote from '@mui/icons-material/EditNote';
import EmojiEvents from '@mui/icons-material/EmojiEvents';
import MoneyOff from '@mui/icons-material/MoneyOff';
import Receipt from '@mui/icons-material/Receipt';
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, Grid2 as Grid, IconButton, MenuItem, Select, Stack, TextField, ToggleButton, ToggleButtonGroup, Tooltip, Typography } from '@mui/material';
import { useMutation, useQuery } from '@tanstack/react-query';
import { useEffect, useMemo, useState } from 'react';
import { updatePayment } from '../api/bc';
import { collectedForMonth, officeWinners } from '../api/office';
import { api, download } from '../api/client';
import type { AdminLookup, Collection, EligibleMember, Group, PageResponse, Payment } from '../api/types';
import { useBcRefresh } from '../hooks/useBcRefresh';
import { useAuth } from '../auth/AuthContext';
import { date, money, monthLabel } from '../format';
import DataTable from './DataTable';
import PhoneActions from './PhoneActions';
import { ConfirmDialog, QueryState, StatCard, StatusChip, useNotify } from './ui';

const today = () => new Date().toISOString().slice(0, 10);

/** Ajay and Akash are the two collectors; if neither exists yet, every enabled admin is offered. */
function pickReceivers(all: AdminLookup[]): AdminLookup[] {
  const two = all.filter((a) => /^(ajay|akash)/i.test(a.fullName.trim()));
  return two.length > 0 ? two : all;
}

/** One month of a BC: totals, winner, and every member with payment status, receiver and notes. */
export default function MonthPanel({ group, collection }: { group: Group; collection: Collection }) {
  const c = collection;
  const notify = useNotify();
  const refresh = useBcRefresh(group.id);
  const [paying, setPaying] = useState<Payment | null>(null);
  const [noting, setNoting] = useState<Payment | null>(null);
  const [undo, setUndo] = useState<Payment | null>(null);
  const [waive, setWaive] = useState<Payment | null>(null);
  const [picking, setPicking] = useState(false);
  const [editingWinner, setEditingWinner] = useState(false);
  const [removeWinner, setRemoveWinner] = useState(false);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(100);
  const { me } = useAuth();
  const [storedReceiver, setStoredReceiver] = useState<number | null>(() => {
    try {
      const v = localStorage.getItem('bc.lastReceiver');
      return v ? Number(v) : null;
    } catch {
      return null;
    }
  });
  const setLastReceiver = (id: number) => {
    setStoredReceiver(id);
    try {
      localStorage.setItem('bc.lastReceiver', String(id));
    } catch {
      // remembering the choice is a convenience only
    }
  };
  const [drafts, setDrafts] = useState<Record<number, number>>({});
  const readOnly = c.status === 'LOCKED' || group.status !== 'ACTIVE';

  const list = useQuery({
    queryKey: ['payments', c.id, page, size],
    queryFn: async () => (await api.get<PageResponse<Payment>>(`/collections/${c.id}/payments`, { params: { page, size } })).data,
  });
  const admins = useQuery({ queryKey: ['admins', 'lookup'], queryFn: async () => (await api.get<AdminLookup[]>('/admins/lookup')).data });
  const receivers = useMemo(() => pickReceivers(admins.data ?? []), [admins.data]);

  const save = useMutation({
    mutationFn: ({ p, body }: { p: Payment; body: Parameters<typeof updatePayment>[1] }) => updatePayment(p.id, body),
    onSuccess: () => refresh(),
    onError: notify.error,
  });
  const delWinner = useMutation({
    mutationFn: async () => (await api.delete(`/collections/${c.id}/winner`)).data,
    onSuccess: () => { notify.success('Winner removed.'); setRemoveWinner(false); refresh(); },
    onError: (e) => { setRemoveWinner(false); notify.error(e); },
  });

  // Who gets the money when nobody is chosen: the row's own choice, the last choice (remembered even after a
  // reload), the signed-in admin if that is Ajay or Akash, or the only receiver there is.
  const allowed = (id: number | null | undefined): number | null => (id != null && receivers.some((r) => r.id === id) ? id : null);
  const defaultReceiver = allowed(storedReceiver) ?? allowed(me?.id) ?? (receivers.length === 1 ? receivers[0].id : null);
  const receiverFor = (p: Payment): number | null => p.paidToAdminId ?? allowed(drafts[p.id]) ?? defaultReceiver;

  const markPaid = (p: Payment) => {
    const receiver = receiverFor(p);
    if (receiver === null) {
      setPaying(p);
      return;
    }
    setLastReceiver(receiver);
    save.mutate({ p, body: { status: 'PAID', paidDate: today(), paidToAdminId: receiver, notes: p.notes } }, { onSuccess: () => notify.success(`#${p.seatNo} ${p.memberName} marked paid.`) });
  };

  const changeReceiver = (p: Payment, adminId: number) => {
    setLastReceiver(adminId);
    if (p.status === 'PAID') {
      save.mutate({ p, body: { status: 'PAID', paidDate: p.paidDate, paidToAdminId: adminId, notes: p.notes } });
    } else {
      setDrafts((d) => ({ ...d, [p.id]: adminId }));
    }
  };

  const markPending = useMutation({
    mutationFn: (p: Payment) => updatePayment(p.id, { status: 'PENDING', notes: p.notes }),
    onSuccess: () => { notify.success('Payment marked as pending.'); setUndo(null); refresh(); },
    onError: (e) => { setUndo(null); notify.error(e); },
  });

  const waiveFine = useMutation({
    mutationFn: async (p: Payment) => (await api.delete(`/payments/${p.id}/fine`)).data,
    onSuccess: () => { notify.success('Fine removed.'); setWaive(null); refresh(); },
    onError: (e) => { setWaive(null); notify.error(e); },
  });

  return (
    <>
      {c.status === 'LOCKED' && <Alert severity="info" sx={{ mb: 2 }}>This month is finished and read only. Its Excel file is under the Excel files tab. A super admin can unlock it from the month menu if a correction is needed.</Alert>}
      <Grid container spacing={2} sx={{ mb: 2 }}>
        <Grid size={{ xs: 6, md: 3 }}><StatCard label="Collected" value={money(c.collectedAmount)} color="#2e7d32" /></Grid>
        <Grid size={{ xs: 6, md: 3 }}><StatCard label="Pending" value={money(c.pendingAmount)} color="#ed6c02" /></Grid>
        <Grid size={{ xs: 6, md: 3 }}><StatCard label="Paid" value={`${c.paidCount}/${c.paidCount + c.pendingCount}`} hint={`BC ${date(c.bcDate)} · pay by ${date(c.dueDate)}`} /></Grid>
        <Grid size={{ xs: 6, md: 3 }}><StatCard label="Winner" value={c.winnerName ? `#${c.winnerSeatNo} ${c.winnerName}` : 'Not chosen'} color="#9c27b0" /></Grid>
      </Grid>
      <Stack direction="row" spacing={1} sx={{ mb: 2 }} flexWrap="wrap" useFlexGap>
        {c.winnerName ? (
          <>
            <Button variant="outlined" color="secondary" disabled={readOnly} onClick={() => setEditingWinner(true)}>Edit winner / payment</Button>
            <Button color="error" variant="outlined" disabled={readOnly} onClick={() => setRemoveWinner(true)}>Remove winner</Button>
          </>
        ) : (
          <Button variant="contained" color="secondary" startIcon={<EmojiEvents />} disabled={readOnly} onClick={() => setPicking(true)}>Choose winner</Button>
        )}
        <Button variant="outlined" onClick={() => void download('/reports/monthly', { groupId: group.id, month: c.month, format: 'XLSX' }).catch(notify.error)}>Excel</Button>
        <Button variant="outlined" onClick={() => void download('/reports/monthly', { groupId: group.id, month: c.month, format: 'PDF' }).catch(notify.error)}>PDF</Button>
      </Stack>
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable
          rows={list.data?.content ?? []} rowKey={(p) => p.id}
          page={page} size={size} total={list.data?.totalElements ?? 0} onPage={setPage} onSize={setSize}
          empty="No members in this month yet. Add members on the Members tab."
          columns={[
            { header: 'Seat', render: (p) => p.seatNo },
            { header: 'Name', render: (p) => <Typography variant="body2" sx={{ fontWeight: 600 }}>{p.memberName}</Typography> },
            { header: 'Phone', render: (p) => <PhoneActions phone={p.memberPhone} paymentId={p.id} paid={p.status === 'PAID'} /> },
            {
              header: 'Amount', align: 'right',
              render: (p) => (
                <>
                  {money(p.amountDue)}
                  {p.fineAmount > 0 && <Typography variant="caption" color="error" display="block">incl. fine {money(p.fineAmount)}</Typography>}
                </>
              ),
            },
            {
              header: 'Payment status',
              render: (p) => (
                <ToggleButtonGroup size="small" exclusive value={p.status} disabled={readOnly || save.isPending}
                  onChange={(_, v: 'PENDING' | 'PAID' | null) => {
                    if (v === 'PAID' && p.status !== 'PAID') markPaid(p);
                    if (v === 'PENDING' && p.status !== 'PENDING') setUndo(p);
                  }}>
                  <ToggleButton value="PENDING" color="warning" sx={{ px: 1.2 }}>Pending</ToggleButton>
                  <ToggleButton value="PAID" color="success" sx={{ px: 1.2 }}>Paid</ToggleButton>
                </ToggleButtonGroup>
              ),
            },
            {
              header: 'Paid to',
              render: (p) => (
                <Select size="small" displayEmpty value={receiverFor(p) ?? ''} disabled={readOnly || save.isPending} sx={{ minWidth: 110 }}
                  onChange={(e) => changeReceiver(p, Number(e.target.value))}>
                  <MenuItem value="" disabled>Choose</MenuItem>
                  {receivers.map((a) => <MenuItem key={a.id} value={a.id}>{a.fullName}</MenuItem>)}
                  {p.paidToAdminId != null && !receivers.some((a) => a.id === p.paidToAdminId) && (
                    <MenuItem value={p.paidToAdminId} disabled>{p.paidToName ?? 'Other admin'} (change to Ajay or Akash)</MenuItem>
                  )}
                </Select>
              ),
            },
            {
              header: 'Notes',
              render: (p) => (
                <Stack direction="row" alignItems="center" spacing={0.5}>
                  <Typography variant="body2" color={p.notes ? 'text.primary' : 'text.secondary'} sx={{ maxWidth: 160 }} noWrap title={p.notes ?? ''}>{p.notes ?? '—'}</Typography>
                  <Tooltip title="Edit note"><span><IconButton size="small" disabled={readOnly} onClick={() => setNoting(p)}><EditNote fontSize="small" /></IconButton></span></Tooltip>
                </Stack>
              ),
            },
            {
              header: '', align: 'right',
              render: (p) => (p.status === 'PAID' ? (
                <Stack direction="row" justifyContent="flex-end">
                  <Tooltip title="Receipt (PDF)"><IconButton size="small" onClick={() => void download(`/payments/${p.id}/receipt`).catch(notify.error)}><Receipt fontSize="small" /></IconButton></Tooltip>
                  <Tooltip title="Mark as not paid"><span><IconButton size="small" disabled={readOnly} onClick={() => setUndo(p)}><Cancel fontSize="small" /></IconButton></span></Tooltip>
                </Stack>
              ) : (
                <Stack direction="row" justifyContent="flex-end" alignItems="center">
                  {p.fineAmount > 0 && (
                    <Tooltip title="Remove the fine"><span><IconButton size="small" disabled={readOnly} onClick={() => setWaive(p)}><MoneyOff fontSize="small" /></IconButton></span></Tooltip>
                  )}
                  {p.overdue && <StatusChip value="OVERDUE" />}
                </Stack>
              )),
            },
          ]} />
      </QueryState>
      {paying && <PayDialog payment={paying} receivers={receivers} onClose={() => setPaying(null)} onSaved={(adminId) => { setLastReceiver(adminId); setPaying(null); refresh(); }} />}
      {noting && <NoteDialog payment={noting} onClose={() => setNoting(null)} onSaved={() => { setNoting(null); refresh(); }} />}
      {(picking || editingWinner) && (
        <WinnerDialog collection={c} editing={editingWinner} receivers={receivers} defaultReceiver={defaultReceiver}
          onClose={() => { setPicking(false); setEditingWinner(false); }}
          onSaved={() => { setPicking(false); setEditingWinner(false); refresh(); }} />
      )}
      <ConfirmDialog open={!!undo} danger title="Mark as pending" confirmLabel="Mark pending" busy={markPending.isPending} onClose={() => setUndo(null)} onConfirm={() => undo && markPending.mutate(undo)}
        message={<>This clears the date, receipt and amount for <b>{undo?.memberName}</b> in {monthLabel(c.month)}. The dashboard totals update automatically.</>} />
      <ConfirmDialog open={!!waive} title="Remove the fine" confirmLabel="Remove fine" busy={waiveFine.isPending} onClose={() => setWaive(null)} onConfirm={() => waive && waiveFine.mutate(waive)}
        message={<>The fine of <b>{money(waive?.fineAmount ?? 0)}</b> for <b>{waive?.memberName}</b> is removed and will not be added again.</>} />
      <ConfirmDialog open={removeWinner} danger title="Remove winner" confirmLabel="Remove" busy={delWinner.isPending} onClose={() => setRemoveWinner(false)} onConfirm={() => delWinner.mutate()}
        message="The winner for this month will be removed so another member can be chosen." />
    </>
  );
}

function PayDialog({ payment, receivers, onClose, onSaved }: { payment: Payment; receivers: AdminLookup[]; onClose: () => void; onSaved: (adminId: number) => void }) {
  const notify = useNotify();
  const [paidDate, setPaidDate] = useState(today());
  const [admin, setAdmin] = useState<string>(receivers.length === 1 ? String(receivers[0].id) : '');
  const save = useMutation({
    mutationFn: () => updatePayment(payment.id, { status: 'PAID', paidDate, paidToAdminId: Number(admin), notes: payment.notes }),
    onSuccess: () => { notify.success('Payment recorded.'); onSaved(Number(admin)); },
    onError: notify.error,
  });
  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>Mark paid — #{payment.seatNo} {payment.memberName}</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          <Typography>Amount received: <b>{money(payment.amountDue)}</b></Typography>
          <TextField label="Date received" type="date" value={paidDate} onChange={(e) => setPaidDate(e.target.value)} slotProps={{ inputLabel: { shrink: true }, htmlInput: { max: today() } }} />
          <TextField select label="Paid to" value={admin} onChange={(e) => setAdmin(e.target.value)} required>
            {receivers.map((a) => <MenuItem key={a.id} value={String(a.id)}>{a.fullName}</MenuItem>)}
          </TextField>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending || !paidDate || !admin}>Save payment</Button>
      </DialogActions>
    </Dialog>
  );
}

function NoteDialog({ payment, onClose, onSaved }: { payment: Payment; onClose: () => void; onSaved: () => void }) {
  const notify = useNotify();
  const [notes, setNotes] = useState(payment.notes ?? '');
  const save = useMutation({
    mutationFn: () => updatePayment(payment.id, payment.status === 'PAID'
      ? { status: 'PAID', paidDate: payment.paidDate, paidToAdminId: payment.paidToAdminId, notes: notes.trim() || null }
      : { status: 'PENDING', notes: notes.trim() || null }),
    onSuccess: () => { notify.success('Note saved.'); onSaved(); },
    onError: notify.error,
  });
  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>Note — #{payment.seatNo} {payment.memberName}</DialogTitle>
      <DialogContent>
        <TextField sx={{ mt: 1 }} fullWidth multiline minRows={3} autoFocus label="Notes" value={notes} onChange={(e) => setNotes(e.target.value)} slotProps={{ htmlInput: { maxLength: 255 } }} />
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending}>Save</Button>
      </DialogActions>
    </Dialog>
  );
}

function WinnerDialog({ collection, editing, receivers, defaultReceiver, onClose, onSaved }: {
  collection: Collection; editing: boolean; receivers: AdminLookup[]; defaultReceiver: number | null; onClose: () => void; onSaved: () => void;
}) {
  const notify = useNotify();
  const collectionId = collection.id;
  const [member, setMember] = useState(editing && collection.winnerMemberId ? String(collection.winnerMemberId) : '');
  const [amount, setAmount] = useState('');
  const [paidBy, setPaidBy] = useState<number | ''>(defaultReceiver ?? '');
  const [paidOn, setPaidOn] = useState(today());
  const [notes, setNotes] = useState('');
  const eligible = useQuery({ queryKey: ['eligible', collectionId], queryFn: async () => (await api.get<EligibleMember[]>(`/collections/${collectionId}/winner/eligible`)).data });
  const collected = useQuery({ queryKey: ['office', 'collected', collectionId], queryFn: () => collectedForMonth(collectionId) });
  const current = useQuery({
    queryKey: ['office', 'winner-row', collectionId],
    queryFn: async () => (await officeWinners({ groupId: collection.groupId })).find((w) => w.collectionId === collectionId) ?? null,
    enabled: editing,
  });
  useEffect(() => {
    const w = current.data;
    if (editing && w) {
      setAmount(w.amountPaid === null ? '' : String(w.amountPaid));
      if (w.paidByAdminId) setPaidBy(w.paidByAdminId);
      if (w.paidOn) setPaidOn(w.paidOn);
      setNotes(w.notes ?? '');
    }
  }, [editing, current.data]);

  const total = collected.data?.collected ?? 0;
  const saving = amount === '' ? null : total - Number(amount);
  const save = useMutation({
    mutationFn: async () => {
      const body = { memberId: Number(member), notes: notes || null, amountPaid: Number(amount), paidByAdminId: paidBy === '' ? null : paidBy, paidOn };
      return editing ? (await api.put(`/collections/${collectionId}/winner`, body)).data : (await api.post(`/collections/${collectionId}/winner`, body)).data;
    },
    onSuccess: () => { notify.success(editing ? 'Winner updated.' : 'Winner chosen.'); onSaved(); },
    onError: notify.error,
  });
  const valid = member !== '' && amount !== '' && Number(amount) >= 0 && paidBy !== '' && paidOn !== '';
  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>{editing ? 'Edit winner and payment' : 'Choose winner'}</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          <QueryState isLoading={eligible.isLoading} error={eligible.error}>
            {(eligible.data ?? []).length > 0 && (eligible.data ?? []).every((m) => m.alreadyWon && m.memberId !== collection.winnerMemberId) && <Alert severity="warning">Every member has already won this BC.</Alert>}
            {(eligible.data ?? []).length === 0 && <Alert severity="warning">This BC has no active members.</Alert>}
            <TextField select label="Winner" value={member} onChange={(e) => setMember(e.target.value)} helperText="A member can win only once in a BC, so members who already won are greyed out.">
              {(eligible.data ?? []).map((m) => (
                <MenuItem key={m.memberId} value={String(m.memberId)} disabled={m.alreadyWon && m.memberId !== collection.winnerMemberId}>
                  #{m.seatNo} {m.name}{m.alreadyWon && m.memberId !== collection.winnerMemberId ? ' — already won' : m.paidThisMonth ? '' : ' (not paid this month)'}
                </MenuItem>
              ))}
            </TextField>
          </QueryState>
          <TextField label="Total collected" value={collected.data ? money(collected.data.collected) : '…'} disabled
            helperText={collected.data && collected.data.fines > 0 ? `Collected so far. Fines of ${money(collected.data.fines)} are kept separately.` : 'Collected so far this month.'} />
          <TextField label="Amount paid to winner" type="number" value={amount} onChange={(e) => setAmount(e.target.value)} required
            helperText="Type the amount you really gave the winner." />
          {saving !== null && (
            <Alert severity={saving < 0 ? 'warning' : 'info'}>
              Office saving: <b>{money(saving)}</b>{saving < 0 ? ' — more than collected so far. Check the amount.' : ''}
            </Alert>
          )}
          <TextField select label="Paid by" value={paidBy} onChange={(e) => setPaidBy(e.target.value === '' ? '' : Number(e.target.value))} required>
            {receivers.map((a) => <MenuItem key={a.id} value={a.id}>{a.fullName}</MenuItem>)}
          </TextField>
          <TextField label="Payment date" type="date" value={paidOn} onChange={(e) => setPaidOn(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
          <TextField label="Notes (optional)" value={notes} onChange={(e) => setNotes(e.target.value)} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending || !valid}>{editing ? 'Save changes' : 'Confirm winner'}</Button>
      </DialogActions>
    </Dialog>
  );
}
