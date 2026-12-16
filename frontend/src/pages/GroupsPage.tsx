import { Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Stack, TextField } from '@mui/material';
import Add from '@mui/icons-material/Add';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { FormEvent, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import type { Group, GroupForm, GroupStatus, PageResponse } from '../api/types';
import DataTable from '../components/DataTable';
import { PageHeader, QueryState, StatusChip, useDebounced, useNotify } from '../components/ui';
import { currentMonth, money, monthLabel } from '../format';

export const emptyGroup = (): GroupForm => ({ name: '', monthlyAmount: 5000, seats: 20, durationMonths: 20, startMonth: currentMonth(), bcDay: 5, dueDay: 15, notes: '' });

export function GroupFormDialog({ open, initial, editing, onClose, onSaved }: { open: boolean; initial: GroupForm; editing?: number; onClose: () => void; onSaved: (g: Group) => void }) {
  const notify = useNotify();
  const [f, setF] = useState<GroupForm>(initial);
  const save = useMutation({
    mutationFn: async () => (editing ? await api.put<Group>(`/groups/${editing}`, f) : await api.post<Group>('/groups', f)).data,
    onSuccess: (g) => { notify.success(editing ? 'Group updated.' : 'Group created.'); onSaved(g); },
    onError: notify.error,
  });
  const set = <K extends keyof GroupForm>(k: K, v: GroupForm[K]) => setF((p) => ({ ...p, [k]: v }));
  const num = (k: keyof GroupForm) => (e: React.ChangeEvent<HTMLInputElement>) => set(k, Number(e.target.value) as never);
  const submit = (e: FormEvent) => { e.preventDefault(); save.mutate(); };
  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth>
      <form onSubmit={submit}>
        <DialogTitle>{editing ? 'Edit BC group' : 'New BC group'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            <TextField label="Name" value={f.name} onChange={(e) => set('name', e.target.value)} required autoFocus />
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField label="Monthly amount (₹)" type="number" value={f.monthlyAmount} onChange={num('monthlyAmount')} required fullWidth slotProps={{ htmlInput: { min: 1 } }} />
              <TextField label="Seats" type="number" value={f.seats} onChange={num('seats')} required fullWidth slotProps={{ htmlInput: { min: 1, max: 200 } }} />
            </Stack>
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField label="Number of months" type="number" value={f.durationMonths} onChange={num('durationMonths')} required fullWidth slotProps={{ htmlInput: { min: 1, max: 120 } }} />
              <TextField label="First month" type="month" value={f.startMonth} onChange={(e) => set('startMonth', e.target.value)} required fullWidth slotProps={{ inputLabel: { shrink: true } }} />
            </Stack>
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField label="BC day of month" type="number" value={f.bcDay} onChange={num('bcDay')} required fullWidth helperText="1 to 28" slotProps={{ htmlInput: { min: 1, max: 28 } }} />
              <TextField label="Last day to pay" type="number" value={f.dueDay} onChange={num('dueDay')} required fullWidth helperText="1 to 28" slotProps={{ htmlInput: { min: 1, max: 28 } }} />
            </Stack>
            <TextField label="Notes" value={f.notes} onChange={(e) => set('notes', e.target.value)} multiline minRows={2} />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" disabled={save.isPending}>Save</Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}

export default function GroupsPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const [q, setQ] = useState('');
  const [status, setStatus] = useState<GroupStatus | ''>('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(25);
  const [creating, setCreating] = useState(false);
  const dq = useDebounced(q);
  const list = useQuery({
    queryKey: ['groups', dq, status, page, size],
    queryFn: async () => (await api.get<PageResponse<Group>>('/groups', { params: { q: dq || undefined, status: status || undefined, page, size } })).data,
  });
  return (
    <>
      <PageHeader title="BC groups" subtitle="Every chit group run by the office." actions={<Button variant="contained" startIcon={<Add />} onClick={() => setCreating(true)}>New group</Button>} />
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mb: 2 }}>
        <TextField size="small" label="Search by name" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} sx={{ minWidth: 240 }} />
        <TextField size="small" select label="Status" value={status} onChange={(e) => { setStatus(e.target.value as GroupStatus | ''); setPage(0); }} sx={{ minWidth: 160 }}>
          <MenuItem value="">All</MenuItem>
          <MenuItem value="ACTIVE">Active</MenuItem>
          <MenuItem value="CLOSED">Closed</MenuItem>
          <MenuItem value="ARCHIVED">Archived</MenuItem>
        </TextField>
      </Stack>
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable
          rows={list.data?.content ?? []}
          rowKey={(g) => g.id}
          page={page} size={size} total={list.data?.totalElements ?? 0} onPage={setPage} onSize={setSize}
          empty="No BC groups yet. Create the first one."
          onRowClick={(g) => navigate(`/groups/${g.id}`)}
          columns={[
            { header: 'Name', render: (g) => g.name },
            { header: 'Monthly', align: 'right', render: (g) => money(g.monthlyAmount) },
            { header: 'Members', align: 'right', render: (g) => `${g.memberCount}/${g.seats}` },
            { header: 'Period', hideOnMobile: true, render: (g) => `${monthLabel(g.startMonth)} – ${monthLabel(g.endMonth)}` },
            { header: 'BC day', hideOnMobile: true, align: 'right', render: (g) => g.bcDay },
            { header: 'Status', render: (g) => <StatusChip value={g.status} /> },
          ]}
        />
      </QueryState>
      {creating && <GroupFormDialog open initial={emptyGroup()} onClose={() => setCreating(false)} onSaved={(g) => { setCreating(false); void qc.invalidateQueries({ queryKey: ['groups'] }); navigate(`/groups/${g.id}`); }} />}
    </>
  );
}
