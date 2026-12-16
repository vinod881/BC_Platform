import Delete from '@mui/icons-material/Delete';
import Edit from '@mui/icons-material/Edit';
import { Alert, Box, Link, Button, Card, CardContent, Chip, Dialog, DialogActions, DialogContent, DialogTitle, Grid2 as Grid, IconButton, MenuItem, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import { api, download } from '../api/client';
import type { AdminLookup, Group, PageResponse } from '../api/types';
import { addEntry, deleteEntry, EntryType, officeEntries, OfficeFilter, OfficeWinnerRow, officeSummary, officeWinners, removePayout, savePayout } from '../api/office';
import { Empty, PageHeader, QueryState, StatCard, useNotify } from '../components/ui';
import { date, money, monthLabel } from '../format';

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const TYPE_LABEL: Record<EntryType, string> = { DEPOSIT: 'Deposit', WITHDRAWAL: 'Withdrawal', EXPENSE: 'Expense' };
const today = () => new Date().toISOString().slice(0, 10);

export default function OfficeAccountPage() {
  const notify = useNotify();
  const qc = useQueryClient();
  const [groupId, setGroupId] = useState<number | ''>('');
  const [year, setYear] = useState<number | ''>('');
  const [month, setMonth] = useState<number | ''>('');
  const filter: OfficeFilter = { groupId, year, month };
  const [payoutFor, setPayoutFor] = useState<OfficeWinnerRow | null>(null);
  const [entryOpen, setEntryOpen] = useState(false);

  const groups = useQuery({ queryKey: ['groups', 'all-names'], queryFn: async () => (await api.get<PageResponse<Group>>('/groups', { params: { page: 0, size: 200 } })).data.content });
  const admins = useQuery({ queryKey: ['admins', 'lookup'], queryFn: async () => (await api.get<AdminLookup[]>('/admins/lookup')).data });
  const summary = useQuery({ queryKey: ['office', 'summary', filter], queryFn: () => officeSummary(filter) });
  const winners = useQuery({ queryKey: ['office', 'winners', filter], queryFn: () => officeWinners(filter) });
  const entries = useQuery({ queryKey: ['office', 'entries', filter.year, filter.month], queryFn: () => officeEntries(filter) });

  const refresh = () => void qc.invalidateQueries({ queryKey: ['office'] });
  const removeP = useMutation({ mutationFn: removePayout, onSuccess: () => { notify.success('Payment removed'); refresh(); }, onError: notify.error });
  const removeE = useMutation({ mutationFn: deleteEntry, onSuccess: () => { notify.success('Entry removed'); refresh(); }, onError: notify.error });

  const thisYear = new Date().getFullYear();
  const s = summary.data;
  const person = (re: RegExp) => s?.byAdmin.find((a) => re.test(a.adminName.trim()));
  const ajay = person(/^ajay/i);
  const akash = person(/^akash/i);

  return (
    <>
      <PageHeader title="Office Account" subtitle="What the office collected, what was paid to winners, and the money in hand."
        actions={(
          <Stack direction="row" spacing={1}>
            <Button variant="outlined" onClick={() => void download('/office/report', { groupId: groupId || undefined, year: year || undefined, month: month || undefined }).catch(notify.error)}>Excel report</Button>
            <Button variant="contained" onClick={() => setEntryOpen(true)}>Add deposit / withdrawal / expense</Button>
          </Stack>
        )} />

      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mb: 2 }}>
        <TextField select size="small" label="BC" value={groupId} onChange={(e) => setGroupId(e.target.value === '' ? '' : Number(e.target.value))} sx={{ minWidth: 200 }}>
          <MenuItem value="">All BCs</MenuItem>
          {groups.data?.map((g) => <MenuItem key={g.id} value={g.id}>{g.name}</MenuItem>)}
        </TextField>
        <TextField select size="small" label="Month" value={month} onChange={(e) => setMonth(e.target.value === '' ? '' : Number(e.target.value))} sx={{ minWidth: 120 }}>
          <MenuItem value="">All months</MenuItem>
          {MONTHS.map((m, i) => <MenuItem key={m} value={i + 1}>{m}</MenuItem>)}
        </TextField>
        <TextField select size="small" label="Year" value={year} onChange={(e) => setYear(e.target.value === '' ? '' : Number(e.target.value))} sx={{ minWidth: 120 }}>
          <MenuItem value="">All years</MenuItem>
          {[thisYear - 2, thisYear - 1, thisYear, thisYear + 1].map((y) => <MenuItem key={y} value={y}>{y}</MenuItem>)}
        </TextField>
      </Stack>

      <QueryState isLoading={summary.isLoading} error={summary.error} refetch={() => void summary.refetch()}>
        {s && (
          <>
            <Grid container spacing={2} sx={{ mb: 2 }}>
              <Grid size={{ xs: 6, md: 4 }}><StatCard label="Total BC groups" value={s.totalGroups} hint="Every BC, all together" /></Grid>
              <Grid size={{ xs: 6, md: 4 }}><StatCard label="Active BC groups" value={s.activeGroups} color="success.main" /></Grid>
              <Grid size={{ xs: 6, md: 4 }}><StatCard label="Completed BC groups" value={s.completedGroups} color="text.secondary" /></Grid>
              <Grid size={{ xs: 12, sm: 6, md: 4 }}><StatCard label="Total collected (all BCs)" value={money(s.totalCollected)} hint="BC amounts received from members" /></Grid>
              <Grid size={{ xs: 12, sm: 6, md: 4 }}><StatCard label="Total given to winners" value={money(s.totalPaidToWinners)} color="warning.main" hint={s.pendingPayouts > 0 ? `${s.pendingPayouts} winner payment(s) not entered yet` : 'Sum of the amounts you entered'} /></Grid>
              <Grid size={{ xs: 12, sm: 6, md: 4 }}><StatCard label="Office saving" value={money(s.officeSaving)} color="success.main" hint="Collected − paid to winner, month by month" /></Grid>
              <Grid size={{ xs: 12, sm: 6, md: 4 }}><StatCard label="Current office balance (money in hand)" value={money(s.officeBalance)} color="success.main" hint="Collected + fines + deposits − winners − withdrawals − expenses" /></Grid>
              <Grid size={{ xs: 6, md: 4 }}><StatCard label="Total fine collected" value={money(s.totalFines)} color="error.main" /></Grid>
              <Grid size={{ xs: 6, md: 4 }}><StatCard label="Total fine pending" value={money(s.finePending)} color="error.main" /></Grid>
              <Grid size={{ xs: 12, sm: 6, md: 6 }}><StatCard label="Cash with Ajay" value={money(ajay?.holding ?? 0)} hint={`Received ${money(ajay?.received ?? 0)} − paid out ${money(ajay?.paidOut ?? 0)}`} color="info.main" /></Grid>
              <Grid size={{ xs: 12, sm: 6, md: 6 }}><StatCard label="Cash with Akash" value={money(akash?.holding ?? 0)} hint={`Received ${money(akash?.received ?? 0)} − paid out ${money(akash?.paidOut ?? 0)}`} color="info.main" /></Grid>
            </Grid>
            {groupId !== '' && <Alert severity="info" sx={{ mb: 2 }}>Deposits, withdrawals and expenses are not tied to one BC, so they are left out while a BC is selected.</Alert>}
            {(s.deposits > 0 || s.withdrawals > 0 || s.expenses > 0) && (
              <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                Deposits {money(s.deposits)} · Withdrawals {money(s.withdrawals)} · Expenses {money(s.expenses)}
              </Typography>
            )}
          </>
        )}
      </QueryState>

      <Card sx={{ mb: 2 }}><CardContent>
        <Typography variant="h6" sx={{ mb: 1 }}>Winner payments</Typography>
        <QueryState isLoading={winners.isLoading} error={winners.error} refetch={() => void winners.refetch()}>
          {winners.data && winners.data.length === 0 ? <Empty text="No winners in this selection." /> : (
            <Box sx={{ overflowX: 'auto' }}>
              <Table size="small">
                <TableHead><TableRow>
                  <TableCell>Month</TableCell><TableCell>BC</TableCell><TableCell>Winner</TableCell>
                  <TableCell align="right">Collected</TableCell><TableCell align="right">Paid to winner</TableCell>
                  <TableCell align="right">Saving</TableCell><TableCell>Paid by</TableCell><TableCell />
                </TableRow></TableHead>
                <TableBody>
                  {winners.data?.map((w) => (
                    <TableRow key={w.winnerId} hover>
                      <TableCell>{monthLabel(w.monthStart.slice(0, 7))}</TableCell>
                      <TableCell><Link component={RouterLink} to={`/groups/${w.groupId}`} underline="hover">{w.groupName}</Link></TableCell>
                      <TableCell>#{w.seatNo} {w.memberName}</TableCell>
                      <TableCell align="right">{money(w.collected)}</TableCell>
                      <TableCell align="right">{w.amountPaid === null ? <Chip size="small" color="warning" label="Payout pending" /> : money(w.amountPaid)}</TableCell>
                      <TableCell align="right">{w.saving === null ? '—' : money(w.saving)}</TableCell>
                      <TableCell>{w.paidByName ?? '—'}{w.paidOn ? ` · ${date(w.paidOn)}` : ''}</TableCell>
                      <TableCell align="right">
                        <IconButton size="small" aria-label="Enter payment" onClick={() => setPayoutFor(w)}><Edit fontSize="small" /></IconButton>
                        {w.amountPaid !== null && <IconButton size="small" aria-label="Remove payment" onClick={() => { if (window.confirm('Remove this winner payment?')) removeP.mutate(w.winnerId); }}><Delete fontSize="small" /></IconButton>}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </Box>
          )}
        </QueryState>
      </CardContent></Card>

      <Card><CardContent>
        <Typography variant="h6" sx={{ mb: 1 }}>Deposits, withdrawals and expenses</Typography>
        <QueryState isLoading={entries.isLoading} error={entries.error} refetch={() => void entries.refetch()}>
          {entries.data && entries.data.length === 0 ? <Empty text="No entries yet." /> : (
            <Box sx={{ overflowX: 'auto' }}>
              <Table size="small">
                <TableHead><TableRow><TableCell>Date</TableCell><TableCell>Type</TableCell><TableCell align="right">Amount</TableCell><TableCell>By</TableCell><TableCell>Note</TableCell><TableCell /></TableRow></TableHead>
                <TableBody>
                  {entries.data?.map((e) => (
                    <TableRow key={e.id} hover>
                      <TableCell>{date(e.entryDate)}</TableCell>
                      <TableCell>{TYPE_LABEL[e.entryType]}</TableCell>
                      <TableCell align="right">{e.entryType === 'DEPOSIT' ? '+' : '−'}{money(e.amount)}</TableCell>
                      <TableCell>{e.handledByName ?? '—'}</TableCell>
                      <TableCell>{e.notes}</TableCell>
                      <TableCell align="right"><IconButton size="small" aria-label="Remove entry" onClick={() => { if (window.confirm('Remove this entry?')) removeE.mutate(e.id); }}><Delete fontSize="small" /></IconButton></TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </Box>
          )}
        </QueryState>
      </CardContent></Card>

      {payoutFor && <PayoutDialog row={payoutFor} admins={admins.data ?? []} onClose={() => setPayoutFor(null)} onSaved={() => { setPayoutFor(null); refresh(); }} />}
      {entryOpen && <EntryDialog admins={admins.data ?? []} onClose={() => setEntryOpen(false)} onSaved={() => { setEntryOpen(false); refresh(); }} />}
    </>
  );
}

function PayoutDialog({ row, admins, onClose, onSaved }: { row: OfficeWinnerRow; admins: AdminLookup[]; onClose: () => void; onSaved: () => void }) {
  const notify = useNotify();
  const [amount, setAmount] = useState(row.amountPaid === null ? '' : String(row.amountPaid));
  const [paidOn, setPaidOn] = useState(row.paidOn ?? today());
  const [by, setBy] = useState<number | ''>(row.paidByAdminId ?? '');
  const [notes, setNotes] = useState(row.notes ?? '');
  const m = useMutation({
    mutationFn: () => savePayout(row.winnerId, { amountPaid: Number(amount), paidOn, paidByAdminId: by === '' ? null : by, notes }),
    onSuccess: () => { notify.success('Winner payment saved'); onSaved(); }, onError: notify.error,
  });
  const valid = amount !== '' && Number(amount) >= 0 && !!paidOn;
  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Paid to winner — #{row.seatNo} {row.memberName}</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ mt: 1 }}>
          <Typography variant="body2" color="text.secondary">{row.groupName} · {monthLabel(row.monthStart.slice(0, 7))} · collected {money(row.collected)}</Typography>
          <TextField autoFocus label="Amount paid to winner" type="number" value={amount} onChange={(e) => setAmount(e.target.value)} />
          <TextField label="Paid on" type="date" value={paidOn} onChange={(e) => setPaidOn(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
          <TextField select label="Paid by" value={by} onChange={(e) => setBy(e.target.value === '' ? '' : Number(e.target.value))}>
            <MenuItem value="">Me (signed-in admin)</MenuItem>
            {admins.map((a) => <MenuItem key={a.id} value={a.id}>{a.fullName}</MenuItem>)}
          </TextField>
          <TextField label="Note (optional)" value={notes} onChange={(e) => setNotes(e.target.value)} />
          {amount !== '' && <Typography variant="body2">Saving kept by office: <b>{money(row.collected - Number(amount))}</b></Typography>}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!valid || m.isPending} onClick={() => m.mutate()}>Save</Button>
      </DialogActions>
    </Dialog>
  );
}

function EntryDialog({ admins, onClose, onSaved }: { admins: AdminLookup[]; onClose: () => void; onSaved: () => void }) {
  const notify = useNotify();
  const [type, setType] = useState<EntryType>('DEPOSIT');
  const [amount, setAmount] = useState('');
  const [entryDate, setEntryDate] = useState(today());
  const [by, setBy] = useState<number | ''>('');
  const [notes, setNotes] = useState('');
  const m = useMutation({
    mutationFn: () => addEntry({ entryType: type, amount: Number(amount), entryDate, handledByAdminId: by === '' ? null : by, notes }),
    onSuccess: () => { notify.success('Entry added'); onSaved(); }, onError: notify.error,
  });
  const valid = Number(amount) > 0 && !!entryDate && notes.trim() !== '';
  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Add office entry</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ mt: 1 }}>
          <TextField select label="Type" value={type} onChange={(e) => setType(e.target.value as EntryType)}>
            {(Object.keys(TYPE_LABEL) as EntryType[]).map((t) => <MenuItem key={t} value={t}>{TYPE_LABEL[t]}</MenuItem>)}
          </TextField>
          <TextField label="Amount" type="number" value={amount} onChange={(e) => setAmount(e.target.value)} />
          <TextField label="Date" type="date" value={entryDate} onChange={(e) => setEntryDate(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
          <TextField select label="Handled by" value={by} onChange={(e) => setBy(e.target.value === '' ? '' : Number(e.target.value))}>
            <MenuItem value="">Me (signed-in admin)</MenuItem>
            {admins.map((a) => <MenuItem key={a.id} value={a.id}>{a.fullName}</MenuItem>)}
          </TextField>
          <TextField label="Note (required)" value={notes} onChange={(e) => setNotes(e.target.value)} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!valid || m.isPending} onClick={() => m.mutate()}>Add</Button>
      </DialogActions>
    </Dialog>
  );
}
