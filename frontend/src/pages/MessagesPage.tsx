import FileDownload from '@mui/icons-material/FileDownload';
import Replay from '@mui/icons-material/Replay';
import { Alert, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, Grid2 as Grid, MenuItem, Stack, Tab, Tabs, TextField, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { api } from '../api/client';
import { exportHistory, getHistory, getStats, getStatus, HistoryFilter, retryMessage, sendTest } from '../api/messaging';
import type { Group, MessageLog, PageResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import DataTable from '../components/DataTable';
import CampaignsTab from '../components/messaging/CampaignsTab';
import WhatsAppQueueTab from '../components/messaging/WhatsAppQueueTab';
import TemplatesTab from '../components/messaging/TemplatesTab';
import { PageHeader, QueryState, StatCard, StatusChip, useDebounced, useNotify } from '../components/ui';
import { dateTime } from '../format';

const TYPES: Record<string, string> = {
  BC_REMINDER: 'BC reminder', BC_DAY: 'BC day', WINNER: 'Winner', DUE_REMINDER: 'Payment due', FINAL_REMINDER: 'Final reminder',
  MONTHLY_REPORT: 'Monthly report', GREETING: 'Greeting', BROADCAST: 'Broadcast', TEST: 'Test',
};

const today = () => new Date().toISOString().slice(0, 10);

export default function MessagesPage() {
  const [tab, setTab] = useState(0);
  return (
    <>
      <PageHeader title="Messages" subtitle="Automatic WhatsApp and e-mail reminders, greetings and the history of everything that was sent." />
      <Tabs value={tab} onChange={(_, v: number) => setTab(v)} sx={{ mb: 2 }} variant="scrollable">
        <Tab label="Dashboard and history" /><Tab label="Templates" /><Tab label="Greetings and broadcasts" /><Tab label="WhatsApp to send" />
      </Tabs>
      {tab === 0 && <HistoryTab />}
      {tab === 1 && <TemplatesTab />}
      {tab === 2 && <CampaignsTab />}
      {tab === 3 && <WhatsAppQueueTab />}
    </>
  );
}

function HistoryTab() {
  const notify = useNotify();
  const qc = useQueryClient();
  const { isSuper } = useAuth();
  const [filter, setFilter] = useState<HistoryFilter>({ from: today(), to: today() });
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(25);
  const [open, setOpen] = useState<MessageLog | null>(null);
  const [testing, setTesting] = useState(false);
  const debounced = useDebounced(filter.q ?? '');
  const effective: HistoryFilter = { ...filter, q: debounced };
  const set = (patch: Partial<HistoryFilter>) => { setFilter({ ...filter, ...patch }); setPage(0); };

  const status = useQuery({ queryKey: ['messaging', 'status'], queryFn: getStatus, refetchInterval: 60_000 });
  const stats = useQuery({ queryKey: ['messaging', 'stats', effective], queryFn: () => getStats(effective), refetchInterval: 15_000 });
  const history = useQuery({ queryKey: ['messaging', 'history', effective, page, size], queryFn: () => getHistory(effective, page, size), refetchInterval: 15_000 });
  const groups = useQuery({ queryKey: ['groups', 'all-names'], queryFn: async () => (await api.get<PageResponse<Group>>('/groups', { params: { page: 0, size: 200 } })).data.content });
  const retry = useMutation({
    mutationFn: (id: number) => retryMessage(id),
    onSuccess: () => { notify.success('Queued again.'); void qc.invalidateQueries({ queryKey: ['messaging'] }); },
    onError: notify.error,
  });

  const s = stats.data;
  return (
    <Stack spacing={2}>
      <QueryState isLoading={status.isLoading} error={status.error}>
        <Stack spacing={1}>
          {(status.data?.channels ?? []).map((c) => (
            !c.enabled ? <Alert key={c.channel} severity="info">{c.channel === 'WHATSAPP' ? 'WhatsApp' : 'E-mail'} sending is switched off in Settings.</Alert>
              : !c.configured ? <Alert key={c.channel} severity="warning">{c.channel === 'WHATSAPP' ? 'WhatsApp' : 'E-mail'} is on but not set up, so nothing is sent on it. {c.hint}</Alert>
              : <Alert key={c.channel} severity="success">{c.channel === 'WHATSAPP' ? 'WhatsApp' : 'E-mail'} is ready (provider: {c.provider}).</Alert>
          ))}
          {status.data && (
            <Typography variant="caption" color="text.secondary">
              Daily reminders run at {status.data.reminderTime} ({status.data.timezone}).{' '}
              {status.data.lastRunStatus ? `Today’s run: ${status.data.lastRunStatus.toLowerCase()}. ${status.data.lastRunDetails ?? ''}` : 'Today’s run has not happened yet.'}
            </Typography>
          )}
          {isSuper && <Box><Button size="small" onClick={() => setTesting(true)}>Send a test message</Button></Box>}
        </Stack>
      </QueryState>

      <Grid container spacing={2}>
        <Grid size={{ xs: 6, md: 2 }}><StatCard label="Sent" value={s?.sent ?? '—'} color="#2e7d32" /></Grid>
        <Grid size={{ xs: 6, md: 2 }}><StatCard label="Delivered" value={s?.delivered ?? '—'} hint="Confirmed by provider" color="#1565c0" /></Grid>
        <Grid size={{ xs: 6, md: 2 }}><StatCard label="Failed" value={s?.failed ?? '—'} color="#d32f2f" /></Grid>
        <Grid size={{ xs: 6, md: 2 }}><StatCard label="Pending" value={s?.pending ?? '—'} hint="Waiting or retrying" color="#ed6c02" /></Grid>
        <Grid size={{ xs: 6, md: 2 }}><StatCard label="Scheduled" value={s?.scheduled ?? '—'} hint="Greetings and broadcasts" /></Grid>
        <Grid size={{ xs: 6, md: 2 }}><StatCard label="Retries" value={s?.retries ?? '—'} hint="Extra attempts" /></Grid>
      </Grid>

      <Stack direction="row" spacing={1.5} flexWrap="wrap" useFlexGap alignItems="center">
        <TextField size="small" type="date" label="From" value={filter.from ?? ''} onChange={(e) => set({ from: e.target.value })} slotProps={{ inputLabel: { shrink: true } }} />
        <TextField size="small" type="date" label="To" value={filter.to ?? ''} onChange={(e) => set({ to: e.target.value })} slotProps={{ inputLabel: { shrink: true } }} />
        <Button size="small" onClick={() => set({ from: '', to: '' })}>All dates</Button>
        <TextField size="small" select label="BC" value={filter.groupId ?? ''} onChange={(e) => set({ groupId: e.target.value === '' ? '' : Number(e.target.value) })} sx={{ minWidth: 170 }}>
          <MenuItem value="">All BCs</MenuItem>
          {(groups.data ?? []).map((g) => <MenuItem key={g.id} value={g.id}>{g.name}</MenuItem>)}
        </TextField>
        <TextField size="small" select label="Type" value={filter.type ?? ''} onChange={(e) => set({ type: e.target.value })} sx={{ minWidth: 160 }}>
          <MenuItem value="">All types</MenuItem>
          {Object.entries(TYPES).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}
        </TextField>
        <TextField size="small" select label="Status" value={filter.status ?? ''} onChange={(e) => set({ status: e.target.value })} sx={{ minWidth: 130 }}>
          <MenuItem value="">All</MenuItem>
          {['QUEUED', 'SENDING', 'SENT', 'DELIVERED', 'FAILED'].map((x) => <MenuItem key={x} value={x}>{x.toLowerCase()}</MenuItem>)}
        </TextField>
        <TextField size="small" select label="Channel" value={filter.channel ?? ''} onChange={(e) => set({ channel: e.target.value })} sx={{ minWidth: 130 }}>
          <MenuItem value="">Both</MenuItem><MenuItem value="WHATSAPP">WhatsApp</MenuItem><MenuItem value="EMAIL">E-mail</MenuItem>
        </TextField>
        <TextField size="small" label="Member name, phone or e-mail" value={filter.q ?? ''} onChange={(e) => set({ q: e.target.value })} sx={{ minWidth: 240 }} />
        <Button startIcon={<FileDownload />} onClick={() => void exportHistory(effective).catch(notify.error)}>Export Excel</Button>
      </Stack>

      <QueryState isLoading={history.isLoading} error={history.error} refetch={() => void history.refetch()}>
        <DataTable rows={history.data?.content ?? []} rowKey={(m) => m.id} page={page} size={size} total={history.data?.totalElements ?? 0} onPage={setPage} onSize={setSize}
          empty="No messages for these filters." onRowClick={setOpen}
          columns={[
            { header: 'Time', render: (m) => dateTime(m.sentAt ?? m.createdAt) },
            { header: 'Type', render: (m) => TYPES[m.type] ?? m.type },
            { header: 'Member', render: (m) => <>{m.memberName}<Typography variant="caption" display="block" color="text.secondary">{m.channel === 'WHATSAPP' ? m.phone : m.email}</Typography></> },
            { header: 'BC', hideOnMobile: true, render: (m) => m.groupName ?? '—' },
            { header: 'Channel', hideOnMobile: true, render: (m) => <Chip size="small" label={m.channel === 'WHATSAPP' ? 'WhatsApp' : 'E-mail'} /> },
            { header: 'Status', render: (m) => <StatusChip value={m.status} /> },
            { header: 'Retries', align: 'right', hideOnMobile: true, render: (m) => m.retries },
            { header: '', align: 'right', render: (m) => (m.status === 'FAILED' ? <Button size="small" startIcon={<Replay />} onClick={(e) => { e.stopPropagation(); retry.mutate(m.id); }}>Retry</Button> : null) },
          ]} />
      </QueryState>

      {open && (
        <Dialog open onClose={() => setOpen(null)} maxWidth="sm" fullWidth>
          <DialogTitle>{TYPES[open.type] ?? open.type} to {open.memberName}</DialogTitle>
          <DialogContent>
            <Stack spacing={1.5} sx={{ pt: 1 }}>
              <Typography variant="body2" color="text.secondary">
                {open.channel === 'WHATSAPP' ? `WhatsApp ${open.phone ?? ''}` : `E-mail ${open.email ?? ''}`} · {open.groupName ?? 'No BC'} · language {open.language} · provider {open.provider ?? '—'} · by {open.createdBy}
              </Typography>
              <Box sx={{ display: 'flex', gap: 1, alignItems: 'center' }}><StatusChip value={open.status} /><Typography variant="body2">Retries {open.retries} of {open.maxRetries} · {dateTime(open.sentAt ?? open.createdAt)}</Typography></Box>
              {open.error && <Alert severity="error">{open.error}</Alert>}
              {open.subject && open.channel === 'EMAIL' && <Typography variant="subtitle2">{open.subject}</Typography>}
              <Alert severity="info" icon={false} sx={{ whiteSpace: 'pre-wrap' }}>{open.message}</Alert>
            </Stack>
          </DialogContent>
          <DialogActions>
            {open.status === 'FAILED' && <Button startIcon={<Replay />} onClick={() => { retry.mutate(open.id); setOpen(null); }}>Retry</Button>}
            <Button onClick={() => setOpen(null)}>Close</Button>
          </DialogActions>
        </Dialog>
      )}
      {testing && <TestDialog onClose={() => setTesting(false)} />}
    </Stack>
  );
}

function TestDialog({ onClose }: { onClose: () => void }) {
  const notify = useNotify();
  const qc = useQueryClient();
  const [channel, setChannel] = useState('WHATSAPP');
  const [to, setTo] = useState('');
  const send = useMutation({
    mutationFn: () => sendTest(channel, to.trim()),
    onSuccess: (r) => {
      if (r.queued > 0) notify.success('Test message queued. See the history in a few seconds.'); else notify.error(new Error(`Not queued: ${r.detail}`));
      void qc.invalidateQueries({ queryKey: ['messaging'] });
      onClose();
    },
    onError: notify.error,
  });
  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>Send a test message</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          <TextField select label="Channel" value={channel} onChange={(e) => { setChannel(e.target.value); setTo(''); }}>
            <MenuItem value="WHATSAPP">WhatsApp</MenuItem><MenuItem value="EMAIL">E-mail</MenuItem>
          </TextField>
          <TextField label={channel === 'WHATSAPP' ? 'Mobile number (10 digits)' : 'E-mail address'} value={to} onChange={(e) => setTo(e.target.value)} />
        </Stack>
      </DialogContent>
      <DialogActions><Button onClick={onClose}>Cancel</Button><Button variant="contained" onClick={() => send.mutate()} disabled={send.isPending || !to.trim()}>Send test</Button></DialogActions>
    </Dialog>
  );
}
