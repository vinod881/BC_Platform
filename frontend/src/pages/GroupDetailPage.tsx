import { Alert, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, Grid2 as Grid, IconButton, Menu, MenuItem, Stack, Tab, Tabs, TextField, Tooltip, Typography } from '@mui/material';
import Add from '@mui/icons-material/Add';
import Delete from '@mui/icons-material/Delete';
import Edit from '@mui/icons-material/Edit';
import FileDownload from '@mui/icons-material/FileDownload';
import FileUpload from '@mui/icons-material/FileUpload';
import NavigateNext from '@mui/icons-material/NavigateNext';
import Lock from '@mui/icons-material/Lock';
import LockOpen from '@mui/icons-material/LockOpen';
import MoreVert from '@mui/icons-material/MoreVert';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { FormEvent, useEffect, useMemo, useRef, useState } from 'react';
import { useParams, useSearchParams } from 'react-router-dom';
import { createExport, downloadExport, generateNextMonth, listExports } from '../api/bc';
import { api, download, errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import type { Collection, ExportInfo, Group, GroupSummary, ImportResult, Member, MemberStatus, PageResponse, Winner } from '../api/types';
import DataTable from '../components/DataTable';
import MonthPanel from '../components/MonthPanel';
import ReceiptsPanel from '../components/ReceiptsPanel';
import OfficeGroupHistory from '../components/OfficeGroupHistory';
import PhoneActions from '../components/PhoneActions';
import { useBcRefresh } from '../hooks/useBcRefresh';
import { ConfirmDialog, PageHeader, QueryState, StatCard, StatusChip, useDebounced, useNotify } from '../components/ui';
import { bytes, currentMonth, dateTime, money, monthLabel } from '../format';
import { GroupFormDialog } from './GroupsPage';

export default function GroupDetailPage() {
  const { id } = useParams();
  const gid = Number(id);
  const qc = useQueryClient();
  const notify = useNotify();
  const [params] = useSearchParams();
  const [tab, setTab] = useState<number | null>(null);
  const [editing, setEditing] = useState(false);
  const [menu, setMenu] = useState<HTMLElement | null>(null);
  const group = useQuery({ queryKey: ['group', gid], queryFn: async () => (await api.get<Group>(`/groups/${gid}`)).data });
  const summary = useQuery({ queryKey: ['group', gid, 'summary'], queryFn: async () => (await api.get<GroupSummary>(`/groups/${gid}/summary`)).data });
  const g = group.data;
  // A BC with no members opens on the Members tab so they can be added; otherwise it opens on the monthly page.
  useEffect(() => {
    if (g && tab === null) {
      if (params.get('collection')) setTab(0);
      else setTab(params.get('tab') === 'members' || g.memberCount === 0 ? 1 : 0);
    }
  }, [g, tab, params]);
  const activeTab = tab ?? 0;

  const action = useMutation({
    mutationFn: async (name: 'close' | 'reopen' | 'archive' | 'unarchive') => (await api.post<Group>(`/groups/${gid}/${name}`)).data,
    onSuccess: () => { notify.success('Group updated.'); void qc.invalidateQueries({ queryKey: ['group', gid] }); void qc.invalidateQueries({ queryKey: ['groups'] }); },
    onError: notify.error,
  });

  return (
    <>
      <QueryState isLoading={group.isLoading} error={group.error} refetch={() => void group.refetch()}>
        {g && (
          <>
            <PageHeader
              title={g.name}
              subtitle={`${money(g.monthlyAmount)} per month · ${g.seats} seats · ${monthLabel(g.startMonth)} to ${monthLabel(g.endMonth)} · BC on the ${g.bcDay}th, pay by the ${g.dueDay}th`}
              actions={
                <>
                  <StatusChip value={g.status} />
                  <Button variant="outlined" startIcon={<Edit />} onClick={() => setEditing(true)} disabled={g.status === 'ARCHIVED'}>Edit</Button>
                  <IconButton onClick={(e) => setMenu(e.currentTarget)} aria-label="More actions"><MoreVert /></IconButton>
                  <Menu anchorEl={menu} open={!!menu} onClose={() => setMenu(null)}>
                    {g.status === 'ACTIVE' && <MenuItem onClick={() => { setMenu(null); action.mutate('close'); }}>Close group</MenuItem>}
                    {g.status === 'CLOSED' && <MenuItem onClick={() => { setMenu(null); action.mutate('reopen'); }}>Reopen group</MenuItem>}
                    {g.status === 'CLOSED' && <MenuItem onClick={() => { setMenu(null); action.mutate('archive'); }}>Archive group</MenuItem>}
                    {g.status === 'ARCHIVED' && <MenuItem onClick={() => { setMenu(null); action.mutate('unarchive'); }}>Restore from archive</MenuItem>}
                    <MenuItem onClick={() => { setMenu(null); void download(`/reports/groups/${gid}/register`, { format: 'XLSX' }).catch(notify.error); }}>Download full register (Excel)</MenuItem>
                    <MenuItem onClick={() => { setMenu(null); void download(`/reports/groups/${gid}/register`, { format: 'PDF' }).catch(notify.error); }}>Download full register (PDF)</MenuItem>
                  </Menu>
                </>
              }
            />
            {g.status !== 'ACTIVE' && <Alert severity="info" sx={{ mb: 2 }}>This group is {g.status.toLowerCase()}. Members, payments and winners cannot be changed until it is active again.</Alert>}
            {summary.data && (
              <Grid container spacing={2} sx={{ mb: 3 }}>
                <Grid size={{ xs: 6, md: 3 }}><StatCard label="Collected so far" value={money(summary.data.totalCollected)} color="#2e7d32" /></Grid>
                <Grid size={{ xs: 6, md: 3 }}><StatCard label="Pending to date" value={money(summary.data.pendingToDate)} color="#ed6c02" /></Grid>
                <Grid size={{ xs: 6, md: 3 }}><StatCard label="Members" value={`${summary.data.activeMembers}/${summary.data.seats}`} /></Grid>
                <Grid size={{ xs: 6, md: 3 }}><StatCard label="Winners" value={`${summary.data.winnersCount}/${summary.data.monthsTotal}`} hint={`${summary.data.monthsGenerated} months generated`} /></Grid>
              </Grid>
            )}
            <Tabs value={activeTab} onChange={(_, v: number) => setTab(v)} sx={{ mb: 2 }} variant="scrollable">
              <Tab label="Monthly BC" /><Tab label="Members" /><Tab label="Winners" /><Tab label="Excel files" />
            </Tabs>
            {activeTab === 0 && <MonthlyTab group={g} initialCollection={Number(params.get('collection')) || null} onAddMembers={() => setTab(1)} />}
            {activeTab === 1 && <MembersTab group={g} />}
            {activeTab === 2 && <WinnersTab gid={gid} />}
            {activeTab === 3 && <ExportsTab group={g} />}
            {editing && (
              <GroupFormDialog open editing={g.id} onClose={() => setEditing(false)}
                initial={{ name: g.name, monthlyAmount: g.monthlyAmount, seats: g.seats, durationMonths: g.durationMonths, startMonth: g.startMonth, bcDay: g.bcDay, dueDay: g.dueDay, notes: g.notes ?? '' }}
                onSaved={() => { setEditing(false); void qc.invalidateQueries({ queryKey: ['group', gid] }); void qc.invalidateQueries({ queryKey: ['groups'] }); }} />
            )}
          </>
        )}
      </QueryState>
    </>
  );
}

function MonthlyTab({ group, initialCollection, onAddMembers }: { group: Group; initialCollection: number | null; onAddMembers: () => void }) {
  const notify = useNotify();
  const { isSuper } = useAuth();
  const refresh = useBcRefresh(group.id);
  const [selected, setSelected] = useState<number | null>(initialCollection);
  const [confirmNext, setConfirmNext] = useState(false);
  const list = useQuery({ queryKey: ['collections', group.id], queryFn: async () => (await api.get<Collection[]>(`/groups/${group.id}/collections`)).data });
  const months = useMemo(() => [...(list.data ?? [])].sort((a, b) => a.month.localeCompare(b.month)), [list.data]);

  // Default to the current calendar month, or the latest month that exists.
  const current = months.find((m) => m.id === selected)
    ?? months.find((m) => m.month === currentMonth())
    ?? months[months.length - 1];
  const index = current ? months.findIndex((m) => m.id === current.id) : -1;
  const generated = months.length;
  const canNext = group.status === 'ACTIVE' && generated < group.durationMonths && generated > 0 && index === generated - 1;

  const lock = useMutation({
    mutationFn: async ({ id, lock }: { id: number; lock: boolean }) => (await api.post(`/collections/${id}/${lock ? 'lock' : 'unlock'}`)).data,
    onSuccess: () => { notify.success('Month updated.'); refresh(); },
    onError: notify.error,
  });
  const next = useMutation({
    mutationFn: () => generateNextMonth(group.id),
    onSuccess: (c) => {
      notify.success('Next month created. Every member was copied with payments reset to pending, and the previous month is now read only.');
      setConfirmNext(false);
      setSelected(c.id);
      refresh();
    },
    onError: (e) => { setConfirmNext(false); notify.error(e); },
  });

  return (
    <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
      {months.length === 0 ? (
        <Alert severity="info" action={<Button color="inherit" size="small" onClick={onAddMembers}>Add members</Button>}>
          No month has been created yet. Add the members first; the monthly page appears automatically.
        </Alert>
      ) : (
        <>
          <Stack direction={{ xs: 'column', md: 'row' }} spacing={1} justifyContent="space-between" alignItems={{ md: 'center' }} sx={{ mb: 2 }}>
            <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap aria-label="Months">
              {Array.from({ length: group.durationMonths }, (_, i) => {
                const m = months[i];
                return (
                  <Chip key={i} label={m ? `Month ${i + 1} · ${monthLabel(m.month)}` : `Month ${i + 1}`}
                    color={m && current && m.id === current.id ? 'primary' : 'default'}
                    variant={m && current && m.id === current.id ? 'filled' : 'outlined'}
                    disabled={!m} onClick={m ? () => setSelected(m.id) : undefined}
                    icon={m?.status === 'LOCKED' ? <Lock fontSize="small" /> : undefined} />
                );
              })}
            </Stack>
            <Stack direction="row" spacing={1}>
              {current && current.status === 'OPEN' && group.status === 'ACTIVE' && (
                <Button size="small" startIcon={<Lock />} onClick={() => lock.mutate({ id: current.id, lock: true })} disabled={lock.isPending}>Lock month</Button>
              )}
              {current && current.status === 'LOCKED' && isSuper && (
                <Button size="small" startIcon={<LockOpen />} onClick={() => lock.mutate({ id: current.id, lock: false })} disabled={lock.isPending}>Unlock</Button>
              )}
              {canNext && <Button variant="contained" endIcon={<NavigateNext />} onClick={() => setConfirmNext(true)}>Next month</Button>}
            </Stack>
          </Stack>
          {current && <ReceiptsPanel group={group} collectionId={current.id} />}
          {current && <MonthPanel key={current.id} group={group} collection={current} />}
          {current && <OfficeGroupHistory groupId={group.id} />}
          <ConfirmDialog open={confirmNext} title="Start the next month" confirmLabel="Next month" busy={next.isPending} onClose={() => setConfirmNext(false)} onConfirm={() => next.mutate()}
            message={<>All members and their monthly amounts are copied, every payment starts as <b>Pending</b>, and {current ? monthLabel(current.month) : 'this month'} becomes read only with its winner kept in history. An Excel file for the finished month is saved automatically.</>} />
        </>
      )}
    </QueryState>
  );
}

function ExportsTab({ group }: { group: Group }) {
  const notify = useNotify();
  const refresh = useBcRefresh(group.id);
  const files = useQuery({ queryKey: ['exports', group.id], queryFn: () => listExports(group.id) });
  const months = useQuery({ queryKey: ['collections', group.id], queryFn: async () => (await api.get<Collection[]>(`/groups/${group.id}/collections`)).data });
  const make = useMutation({
    mutationFn: (id: number) => createExport(id),
    onSuccess: () => { notify.success('Excel file saved.'); refresh(); },
    onError: notify.error,
  });
  const have = new Set((files.data ?? []).map((f: ExportInfo) => f.collectionId));
  const missing = (months.data ?? []).filter((m) => m.status === 'LOCKED' && !have.has(m.id));
  return (
    <>
      <Alert severity="info" sx={{ mb: 2 }}>One Excel file is saved automatically each time a month is finished. The files are kept in the <b>exports</b> folder of the project.</Alert>
      {missing.length > 0 && (
        <Stack direction="row" spacing={1} sx={{ mb: 2 }} flexWrap="wrap" useFlexGap>
          {missing.map((m) => (
            <Button key={m.id} size="small" variant="outlined" disabled={make.isPending} onClick={() => make.mutate(m.id)}>Create file for {monthLabel(m.month)}</Button>
          ))}
        </Stack>
      )}
      <QueryState isLoading={files.isLoading} error={files.error} refetch={() => void files.refetch()}>
        <DataTable rows={files.data ?? []} rowKey={(f) => f.collectionId} empty="No Excel files yet. The first one is created when a month is finished."
          columns={[
            { header: 'Month', render: (f) => monthLabel(f.month) },
            { header: 'File', render: (f) => f.fileName },
            { header: 'Size', align: 'right', hideOnMobile: true, render: (f) => bytes(f.sizeBytes) },
            { header: 'Created', hideOnMobile: true, render: (f) => dateTime(f.generatedAt) },
            { header: '', align: 'right', render: (f) => (
              <Button size="small" startIcon={<FileDownload />} onClick={() => void downloadExport(group.id, f.collectionId).catch(notify.error)}>Download</Button>
            ) },
          ]} />
      </QueryState>
    </>
  );
}

function MembersTab({ group }: { group: Group }) {
  const qc = useQueryClient();
  const notify = useNotify();
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(50);
  const [edit, setEdit] = useState<Member | 'new' | null>(null);
  const [del, setDel] = useState<Member | null>(null);
  const [result, setResult] = useState<ImportResult | null>(null);
  const [bulk, setBulk] = useState(false);
  const file = useRef<HTMLInputElement>(null);
  const dq = useDebounced(q);
  const active = group.status === 'ACTIVE';
  const list = useQuery({
    queryKey: ['members', group.id, dq, page, size],
    queryFn: async () => (await api.get<PageResponse<Member>>(`/groups/${group.id}/members`, { params: { q: dq || undefined, page, size } })).data,
  });
  const refresh = () => { void qc.invalidateQueries({ queryKey: ['members', group.id] }); void qc.invalidateQueries({ queryKey: ['group', group.id] }); void qc.invalidateQueries({ queryKey: ['collections', group.id] }); };
  const remove = useMutation({
    mutationFn: async (m: Member) => (await api.delete(`/members/${m.id}`)).data,
    onSuccess: () => { notify.success('Member removed.'); setDel(null); refresh(); }, onError: (e) => { setDel(null); notify.error(e); },
  });
  const upload = useMutation({
    mutationFn: async (f: File) => { const fd = new FormData(); fd.append('file', f); return (await api.post<ImportResult>(`/groups/${group.id}/members/import`, fd)).data; },
    onSuccess: (r) => { setResult(r); refresh(); }, onError: notify.error,
  });
  return (
    <>
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} justifyContent="space-between" sx={{ mb: 2 }}>
        <TextField size="small" label="Search name, phone or seat" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} sx={{ minWidth: 260 }} />
        <Stack direction="row" spacing={1}>
          <Button size="small" onClick={() => void download('/reports/members-template').catch(notify.error)}>Excel template</Button>
          <input ref={file} type="file" hidden accept=".xlsx" onChange={(e) => { const f = e.target.files?.[0]; if (f) upload.mutate(f); e.target.value = ''; }} />
          <Button variant="outlined" startIcon={<FileUpload />} disabled={!active || upload.isPending} onClick={() => file.current?.click()}>Import Excel</Button>
          <Button variant="outlined" onClick={() => void download(`/reports/groups/${group.id}/members`, { format: 'XLSX' }).catch(notify.error)}>Export</Button>
          <Button variant="outlined" startIcon={<Add />} disabled={!active} onClick={() => setBulk(true)}>Add many</Button>
          <Button variant="contained" startIcon={<Add />} disabled={!active} onClick={() => setEdit('new')}>Add member</Button>
        </Stack>
      </Stack>
      {list.data && list.data.totalElements === 0 && !dq && active && (
        <Alert severity="info" sx={{ mb: 2 }} action={<Button color="inherit" size="small" onClick={() => setBulk(true)}>Add members</Button>}>
          This BC has no members yet. Add them one by one, paste a list with <b>Add many</b>, or use <b>Import Excel</b>.
        </Alert>
      )}
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable
          rows={list.data?.content ?? []} rowKey={(m) => m.id}
          page={page} size={size} total={list.data?.totalElements ?? 0} onPage={setPage} onSize={setSize}
          empty="No members yet."
          columns={[
            { header: 'Seat', render: (m) => m.seatNo },
            { header: 'Name', render: (m) => m.name },
            { header: 'Phone', render: (m) => <PhoneActions phone={m.phone} /> },
            { header: 'Amount', align: 'right', hideOnMobile: true, render: (m) => money(m.monthlyAmount) },
            { header: 'Won', render: (m) => (m.hasWon ? 'Yes' : '—') },
            { header: 'Status', render: (m) => <StatusChip value={m.status} /> },
            { header: '', align: 'right', render: (m) => (
              <>
                <Tooltip title="Edit"><span><IconButton size="small" disabled={!active} onClick={() => setEdit(m)}><Edit fontSize="small" /></IconButton></span></Tooltip>
                <Tooltip title="Delete"><span><IconButton size="small" disabled={!active} onClick={() => setDel(m)}><Delete fontSize="small" /></IconButton></span></Tooltip>
              </>
            ) },
          ]}
        />
      </QueryState>
      {bulk && <BulkAddDialog groupId={group.id} onClose={() => setBulk(false)} onDone={refresh} />}
      {edit && <MemberDialog groupId={group.id} member={edit === 'new' ? null : edit} onClose={() => setEdit(null)} onSaved={() => { setEdit(null); refresh(); }} />}
      <ConfirmDialog open={!!del} danger title="Delete member" confirmLabel="Delete" busy={remove.isPending} onClose={() => setDel(null)} onConfirm={() => del && remove.mutate(del)}
        message={<>Delete <b>{del?.name}</b>? A member who already paid or won cannot be deleted; mark them inactive instead.</>} />
      <Dialog open={!!result} onClose={() => setResult(null)} maxWidth="sm" fullWidth>
        <DialogTitle>Import finished</DialogTitle>
        <DialogContent>
          <Typography gutterBottom>{result?.created} members were added.</Typography>
          {result?.warnings.map((w, i) => <Alert key={`w${i}`} severity="warning" sx={{ mb: 1 }}>{w}</Alert>)}
          {result?.errors.map((w, i) => <Alert key={`e${i}`} severity="error" sx={{ mb: 1 }}>{w}</Alert>)}
        </DialogContent>
        <DialogActions><Button onClick={() => setResult(null)}>Close</Button></DialogActions>
      </Dialog>
    </>
  );
}

function MemberDialog({ groupId, member, onClose, onSaved }: { groupId: number; member: Member | null; onClose: () => void; onSaved: () => void }) {
  const notify = useNotify();
  const [f, setF] = useState({
    name: member?.name ?? '', phone: member?.phone ?? '', email: member?.email ?? '', language: member?.language ?? '', details: member?.details ?? '',
    monthlyAmount: member ? String(member.monthlyAmount) : '', seatNo: member ? String(member.seatNo) : '',
    status: (member?.status ?? 'ACTIVE') as MemberStatus,
  });
  const save = useMutation({
    mutationFn: async () => {
      const body = { name: f.name, phone: f.phone || null, email: f.email.trim() || null, language: f.language || null, details: f.details || null, monthlyAmount: f.monthlyAmount ? Number(f.monthlyAmount) : null, seatNo: f.seatNo ? Number(f.seatNo) : null, status: f.status };
      return member ? (await api.put(`/members/${member.id}`, body)).data : (await api.post(`/groups/${groupId}/members`, body)).data;
    },
    onSuccess: () => { notify.success(member ? 'Member updated.' : 'Member added.'); onSaved(); }, onError: notify.error,
  });
  const submit = (e: FormEvent) => { e.preventDefault(); save.mutate(); };
  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <form onSubmit={submit}>
        <DialogTitle>{member ? 'Edit member' : 'Add member'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            <TextField label="Name" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required autoFocus />
            <TextField label="Phone (10 digits)" value={f.phone} onChange={(e) => setF({ ...f, phone: e.target.value })} slotProps={{ htmlInput: { inputMode: 'numeric' } }} />
            <Stack direction="row" spacing={2}>
              <TextField label="E-mail (for reminders)" type="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} fullWidth />
              <TextField select label="Message language" value={f.language} onChange={(e) => setF({ ...f, language: e.target.value })} sx={{ minWidth: 170 }}>
                <MenuItem value="">Default</MenuItem><MenuItem value="EN">English</MenuItem><MenuItem value="KN">Kannada</MenuItem><MenuItem value="MR">Marathi</MenuItem>
              </TextField>
            </Stack>
            <Stack direction="row" spacing={2}>
              <TextField label="Seat number" type="number" value={f.seatNo} onChange={(e) => setF({ ...f, seatNo: e.target.value })} fullWidth helperText="Leave empty for the next free seat" />
              <TextField label="Monthly amount (₹)" type="number" value={f.monthlyAmount} onChange={(e) => setF({ ...f, monthlyAmount: e.target.value })} fullWidth helperText="Leave empty for the group amount" />
            </Stack>
            <TextField label="Details" value={f.details} onChange={(e) => setF({ ...f, details: e.target.value })} />
            {member && (
              <TextField select label="Status" value={f.status} onChange={(e) => setF({ ...f, status: e.target.value as MemberStatus })}>
                <MenuItem value="ACTIVE">Active</MenuItem><MenuItem value="INACTIVE">Inactive</MenuItem>
              </TextField>
            )}
          </Stack>
        </DialogContent>
        <DialogActions><Button onClick={onClose}>Cancel</Button><Button type="submit" variant="contained" disabled={save.isPending}>Save</Button></DialogActions>
      </form>
    </Dialog>
  );
}

function WinnersTab({ gid }: { gid: number }) {
  const list = useQuery({ queryKey: ['winners', gid], queryFn: async () => (await api.get<Winner[]>(`/groups/${gid}/winners`)).data });
  const notify = useNotify();
  return (
    <>
      <Stack direction="row" justifyContent="flex-end" sx={{ mb: 1 }}>
        <Button onClick={() => void download(`/reports/groups/${gid}/winners`, { format: 'PDF' }).catch(notify.error)}>Download PDF</Button>
      </Stack>
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable rows={list.data ?? []} rowKey={(w) => w.id} empty="No winners chosen yet."
          columns={[
            { header: 'Month', render: (w) => monthLabel(w.month) },
            { header: 'Seat', render: (w) => w.seatNo },
            { header: 'Winner', render: (w) => w.memberName },
            { header: 'Phone', hideOnMobile: true, render: (w) => w.memberPhone ?? '—' },
            { header: 'Payout', align: 'right', render: (w) => money(w.payoutAmount) },
            { header: 'Chosen by', hideOnMobile: true, render: (w) => w.selectedBy },
          ]} />
      </QueryState>
    </>
  );
}

interface BulkRow { name: string; phone: string; amount: number | null; line: number }

function parseBulk(text: string): BulkRow[] {
  const rows: BulkRow[] = [];
  text.split(/\r?\n/).forEach((raw, i) => {
    const line = raw.trim();
    if (!line) return;
    const parts = line.split(/\t|,|;/).map((p) => p.trim());
    if (i === 0 && /^name$/i.test(parts[0])) return; // header row copied from Excel
    const amount = parts[2] ? Number(parts[2].replace(/[^0-9.]/g, '')) : NaN;
    rows.push({ name: parts[0], phone: parts[1] ?? '', amount: Number.isFinite(amount) && amount > 0 ? amount : null, line: i + 1 });
  });
  return rows;
}

function BulkAddDialog({ groupId, onClose, onDone }: { groupId: number; onClose: () => void; onDone: () => void }) {
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [progress, setProgress] = useState(0);
  const [errors, setErrors] = useState<string[]>([]);
  const [added, setAdded] = useState<number | null>(null);
  const rows = parseBulk(text);

  const run = async () => {
    setBusy(true);
    setErrors([]);
    let ok = 0;
    const failed: string[] = [];
    const remaining: string[] = [];
    for (let i = 0; i < rows.length; i++) {
      const r = rows[i];
      setProgress(i + 1);
      try {
        await api.post(`/groups/${groupId}/members`, { name: r.name, phone: r.phone || null, monthlyAmount: r.amount });
        ok++;
      } catch (e) {
        failed.push(`Line ${r.line} (${r.name}): ${errorMessage(e)}`);
        remaining.push([r.name, r.phone, r.amount ?? ''].join(', '));
      }
    }
    setBusy(false);
    setAdded(ok);
    setErrors(failed);
    setText(remaining.join('\n')); // keep only the rows that failed so they can be fixed and retried
    onDone();
    if (failed.length === 0) onClose();
  };

  return (
    <Dialog open onClose={busy ? undefined : onClose} maxWidth="md" fullWidth>
      <DialogTitle>Add many members</DialogTitle>
      <DialogContent>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
          Type or paste one member per line: <b>Name, Phone, Amount</b>. Phone is 10 digits; amount is optional (the BC amount is used when empty).
          You can copy columns straight from Excel. Seats are numbered automatically in order.
        </Typography>
        <TextField multiline minRows={10} maxRows={18} fullWidth autoFocus value={text} onChange={(e) => setText(e.target.value)} disabled={busy}
          placeholder={'Sujeet Jadhav, 9945989991\nRamesh Patil, 9876543210, 6500\nSunita Kale\t9123456780'} />
        <Typography variant="caption" color="text.secondary">{rows.length} members ready to add{busy ? ` — adding ${progress} of ${rows.length}…` : ''}</Typography>
        {added !== null && <Alert severity={errors.length ? 'warning' : 'success'} sx={{ mt: 1 }}>{added} members added.{errors.length ? ' These lines need fixing, then press Add again:' : ''}</Alert>}
        {errors.map((e, i) => <Alert key={i} severity="error" sx={{ mt: 1 }}>{e}</Alert>)}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={busy}>Close</Button>
        <Button variant="contained" onClick={() => void run()} disabled={busy || rows.length === 0}>Add {rows.length || ''} members</Button>
      </DialogActions>
    </Dialog>
  );
}
