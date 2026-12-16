import { Button, Chip, IconButton, MenuItem, Stack, TextField, Tooltip, Typography } from '@mui/material';
import Close from '@mui/icons-material/Close';
import WhatsApp from '@mui/icons-material/WhatsApp';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { api } from '../api/client';
import type { NotificationItem, NotificationKind, NotificationStatus, PageResponse } from '../api/types';
import DataTable from '../components/DataTable';
import { PageHeader, QueryState, StatusChip, useNotify } from '../components/ui';
import { date } from '../format';

const kindLabel: Record<NotificationKind, string> = { BEFORE_BC: 'Before BC', ON_BC: 'BC day', AFTER_BC: 'After BC', OVERDUE: 'Overdue' };

export default function NotificationsPage() {
  const qc = useQueryClient();
  const notify = useNotify();
  const [status, setStatus] = useState<NotificationStatus | ''>('PENDING');
  const [kind, setKind] = useState<NotificationKind | ''>('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(25);
  const list = useQuery({
    queryKey: ['notifications', status, kind, page, size],
    queryFn: async () => (await api.get<PageResponse<NotificationItem>>('/notifications', { params: { status: status || undefined, kind: kind || undefined, page, size } })).data,
  });
  const refresh = () => void qc.invalidateQueries({ queryKey: ['notifications'] });
  const generate = useMutation({
    mutationFn: async () => (await api.post<{ created: number }>('/notifications/generate')).data,
    onSuccess: (r) => { notify.success(`${r.created} new reminders created.`); refresh(); }, onError: notify.error,
  });
  const sent = useMutation({ mutationFn: async (id: number) => (await api.post(`/notifications/${id}/sent`)).data, onSuccess: refresh, onError: notify.error });
  const dismiss = useMutation({ mutationFn: async (id: number) => (await api.post(`/notifications/${id}/dismiss`)).data, onSuccess: refresh, onError: notify.error });

  const open = (n: NotificationItem) => {
    if (n.whatsappUrl) {
      window.open(n.whatsappUrl, '_blank', 'noopener,noreferrer');
      sent.mutate(n.id);
    }
  };
  return (
    <>
      <PageHeader title="Reminders" subtitle="Payment reminders are prepared daily. Press the WhatsApp button to open a ready message; the system never sends anything by itself."
        actions={<Button variant="outlined" onClick={() => generate.mutate()} disabled={generate.isPending}>Check for new reminders</Button>} />
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mb: 2 }}>
        <TextField size="small" select label="Status" value={status} onChange={(e) => { setStatus(e.target.value as NotificationStatus | ''); setPage(0); }} sx={{ minWidth: 160 }}>
          <MenuItem value="">All</MenuItem><MenuItem value="PENDING">To send</MenuItem><MenuItem value="SENT">Sent</MenuItem><MenuItem value="DISMISSED">Dismissed</MenuItem>
        </TextField>
        <TextField size="small" select label="Type" value={kind} onChange={(e) => { setKind(e.target.value as NotificationKind | ''); setPage(0); }} sx={{ minWidth: 160 }}>
          <MenuItem value="">All</MenuItem>
          {(Object.keys(kindLabel) as NotificationKind[]).map((k) => <MenuItem key={k} value={k}>{kindLabel[k]}</MenuItem>)}
        </TextField>
      </Stack>
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable rows={list.data?.content ?? []} rowKey={(n) => n.id}
          page={page} size={size} total={list.data?.totalElements ?? 0} onPage={setPage} onSize={setSize} empty="No reminders to show."
          columns={[
            { header: 'Date', render: (n) => date(n.notificationDate) },
            { header: 'Type', render: (n) => <Chip size="small" color={n.kind === 'OVERDUE' ? 'error' : 'default'} label={kindLabel[n.kind]} /> },
            { header: 'Group', hideOnMobile: true, render: (n) => n.groupName },
            { header: 'Member', render: (n) => <><b>#{n.seatNo}</b> {n.memberName}<Typography variant="caption" display="block" color="text.secondary">{n.memberPhone ?? 'No phone number'}</Typography></> },
            { header: 'Status', render: (n) => <StatusChip value={n.status} label={n.status === 'PENDING' ? 'To send' : undefined} /> },
            { header: '', align: 'right', render: (n) => (
              <Stack direction="row" justifyContent="flex-end">
                <Tooltip title={n.whatsappUrl ? 'Open WhatsApp message' : 'No phone number'}>
                  <span><IconButton color="success" disabled={!n.whatsappUrl} onClick={() => open(n)}><WhatsApp /></IconButton></span>
                </Tooltip>
                {n.status === 'PENDING' && <Tooltip title="Dismiss"><IconButton onClick={() => dismiss.mutate(n.id)}><Close /></IconButton></Tooltip>}
              </Stack>
            ) },
          ]} />
      </QueryState>
    </>
  );
}
