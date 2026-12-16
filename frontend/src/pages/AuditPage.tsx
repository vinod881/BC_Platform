import { Stack, TextField } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { api } from '../api/client';
import type { AuditLog, PageResponse } from '../api/types';
import DataTable from '../components/DataTable';
import { PageHeader, QueryState, useDebounced } from '../components/ui';
import { dateTime } from '../format';

export default function AuditPage() {
  const [q, setQ] = useState('');
  const [username, setUsername] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(25);
  const dq = useDebounced(q);
  const du = useDebounced(username);
  const list = useQuery({
    queryKey: ['audit', dq, du, from, to, page, size],
    queryFn: async () => (await api.get<PageResponse<AuditLog>>('/audit-logs', { params: { q: dq || undefined, username: du || undefined, from: from || undefined, to: to || undefined, page, size } })).data,
  });
  const reset = <T,>(set: (v: T) => void) => (v: T) => { set(v); setPage(0); };
  return (
    <>
      <PageHeader title="Audit logs" subtitle="Who did what, and when. These records cannot be edited." />
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2 }}>
        <TextField size="small" label="Search action or details" value={q} onChange={(e) => reset(setQ)(e.target.value)} sx={{ minWidth: 240 }} />
        <TextField size="small" label="Username" value={username} onChange={(e) => reset(setUsername)(e.target.value)} />
        <TextField size="small" type="date" label="From" value={from} onChange={(e) => reset(setFrom)(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
        <TextField size="small" type="date" label="To" value={to} onChange={(e) => reset(setTo)(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
      </Stack>
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable rows={list.data?.content ?? []} rowKey={(a) => a.id}
          page={page} size={size} total={list.data?.totalElements ?? 0} onPage={setPage} onSize={setSize} empty="No records match."
          columns={[
            { header: 'When', render: (a) => dateTime(a.createdAt) },
            { header: 'User', render: (a) => a.adminUsername ?? 'system' },
            { header: 'Action', render: (a) => a.action.replace(/_/g, ' ').toLowerCase() },
            { header: 'Item', hideOnMobile: true, render: (a) => `${a.entityType ?? ''} ${a.entityId ?? ''}`.trim() || '—' },
            { header: 'Details', hideOnMobile: true, render: (a) => a.details ?? '' },
            { header: 'IP', hideOnMobile: true, render: (a) => a.ipAddress ?? '' },
          ]} />
      </QueryState>
    </>
  );
}
