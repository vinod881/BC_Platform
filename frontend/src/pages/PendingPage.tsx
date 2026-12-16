import { Button, FormControlLabel, MenuItem, Stack, Switch, TextField } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, download } from '../api/client';
import type { GroupOption, PageResponse, Payment } from '../api/types';
import DataTable from '../components/DataTable';
import { PageHeader, QueryState, StatusChip, useDebounced, useNotify } from '../components/ui';
import { date, money, monthLabel } from '../format';

export default function PendingPage() {
  const navigate = useNavigate();
  const notify = useNotify();
  const [q, setQ] = useState('');
  const [groupId, setGroupId] = useState('');
  const [overdueOnly, setOverdueOnly] = useState(false);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(25);
  const dq = useDebounced(q);
  const groups = useQuery({ queryKey: ['groups', 'options'], queryFn: async () => (await api.get<GroupOption[]>('/groups/options')).data });
  const list = useQuery({
    queryKey: ['pending', dq, groupId, overdueOnly, page, size],
    queryFn: async () => (await api.get<PageResponse<Payment>>('/payments/pending', { params: { q: dq || undefined, groupId: groupId || undefined, overdueOnly, page, size } })).data,
  });
  return (
    <>
      <PageHeader title="Pending payments" subtitle="Everything not yet received in active groups, oldest first."
        actions={<Button variant="outlined" onClick={() => void download('/reports/pending', { groupId: groupId || undefined, format: 'PDF' }).catch(notify.error)}>Download PDF</Button>} />
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mb: 2 }} alignItems={{ sm: 'center' }}>
        <TextField size="small" label="Search name, phone or seat" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} sx={{ minWidth: 260 }} />
        <TextField size="small" select label="BC group" value={groupId} onChange={(e) => { setGroupId(e.target.value); setPage(0); }} sx={{ minWidth: 200 }}>
          <MenuItem value="">All groups</MenuItem>
          {(groups.data ?? []).map((g) => <MenuItem key={g.id} value={String(g.id)}>{g.name}</MenuItem>)}
        </TextField>
        <FormControlLabel control={<Switch checked={overdueOnly} onChange={(e) => { setOverdueOnly(e.target.checked); setPage(0); }} />} label="Overdue only" />
      </Stack>
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable rows={list.data?.content ?? []} rowKey={(p) => p.id} onRowClick={(p) => navigate(`/groups/${p.groupId}?collection=${p.collectionId}`)}
          page={page} size={size} total={list.data?.totalElements ?? 0} onPage={setPage} onSize={setSize} empty="Nothing is pending. Well done."
          columns={[
            { header: 'Group', render: (p) => p.groupName },
            { header: 'Month', render: (p) => monthLabel(p.month) },
            { header: 'Seat', render: (p) => p.seatNo },
            { header: 'Member', render: (p) => p.memberName },
            { header: 'Phone', hideOnMobile: true, render: (p) => p.memberPhone ?? '—' },
            { header: 'Pay by', hideOnMobile: true, render: (p) => date(p.dueDate) },
            { header: 'Amount', align: 'right', render: (p) => money(p.amountDue) },
            { header: 'Status', render: (p) => (p.overdue ? <StatusChip value="OVERDUE" /> : <StatusChip value="PENDING" />) },
          ]} />
      </QueryState>
    </>
  );
}
