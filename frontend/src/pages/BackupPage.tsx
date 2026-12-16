import { Alert, Button, Dialog, DialogActions, DialogContent, DialogContentText, DialogTitle, IconButton, Stack, TextField, Tooltip } from '@mui/material';
import Delete from '@mui/icons-material/Delete';
import Download from '@mui/icons-material/Download';
import Restore from '@mui/icons-material/Restore';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { api, download } from '../api/client';
import type { BackupInfo } from '../api/types';
import DataTable from '../components/DataTable';
import { ConfirmDialog, PageHeader, QueryState, useNotify } from '../components/ui';
import { bytes, dateTime } from '../format';

export default function BackupPage() {
  const qc = useQueryClient();
  const notify = useNotify();
  const [restoring, setRestoring] = useState<BackupInfo | null>(null);
  const [deleting, setDeleting] = useState<BackupInfo | null>(null);
  const [confirm, setConfirm] = useState('');
  const list = useQuery({ queryKey: ['backups'], queryFn: async () => (await api.get<BackupInfo[]>('/backups')).data });
  const refresh = () => void qc.invalidateQueries({ queryKey: ['backups'] });
  const create = useMutation({ mutationFn: async () => (await api.post<BackupInfo>('/backups')).data, onSuccess: () => { notify.success('Backup created.'); refresh(); }, onError: notify.error });
  const remove = useMutation({
    mutationFn: async (b: BackupInfo) => (await api.delete(`/backups/${b.filename}`)).data,
    onSuccess: () => { notify.success('Backup deleted.'); setDeleting(null); refresh(); }, onError: (e) => { setDeleting(null); notify.error(e); },
  });
  const restore = useMutation({
    mutationFn: async (b: BackupInfo) => (await api.post('/backups/restore', { filename: b.filename, confirm })).data,
    onSuccess: () => { notify.success('Data restored. Reloading…'); setRestoring(null); setTimeout(() => window.location.reload(), 1500); },
    onError: notify.error,
  });
  return (
    <>
      <PageHeader title="Backup and restore" subtitle="Backups are stored on the server and taken automatically every night."
        actions={<Button variant="contained" onClick={() => create.mutate()} disabled={create.isPending}>{create.isPending ? 'Creating…' : 'Create backup now'}</Button>} />
      <Alert severity="info" sx={{ mb: 2 }}>Download a backup regularly and keep a copy on another computer or drive. A backup that lives only on this server is lost if the server is lost.</Alert>
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable rows={list.data ?? []} rowKey={(b) => b.filename} empty="No backups yet."
          columns={[
            { header: 'Created', render: (b) => dateTime(b.createdAt) },
            { header: 'Type', render: (b) => ({ auto: 'Automatic', manual: 'Manual', prerestore: 'Before a restore' }[b.kind]) },
            { header: 'Size', align: 'right', render: (b) => bytes(b.sizeBytes) },
            { header: 'File', hideOnMobile: true, render: (b) => b.filename },
            { header: '', align: 'right', render: (b) => (
              <Stack direction="row" justifyContent="flex-end">
                <Tooltip title="Download"><IconButton onClick={() => void download(`/backups/${b.filename}/download`).catch(notify.error)}><Download /></IconButton></Tooltip>
                <Tooltip title="Restore"><IconButton color="warning" onClick={() => { setConfirm(''); setRestoring(b); }}><Restore /></IconButton></Tooltip>
                <Tooltip title="Delete"><IconButton onClick={() => setDeleting(b)}><Delete /></IconButton></Tooltip>
              </Stack>
            ) },
          ]} />
      </QueryState>
      <Dialog open={!!restoring} onClose={() => setRestoring(null)} maxWidth="xs" fullWidth>
        <DialogTitle>Restore this backup?</DialogTitle>
        <DialogContent>
          <DialogContentText sx={{ mb: 2 }}>All current data will be replaced with the data from {restoring ? dateTime(restoring.createdAt) : ''}. A backup of today&apos;s data is taken first. Type <b>RESTORE</b> to continue.</DialogContentText>
          <TextField fullWidth autoFocus value={confirm} onChange={(e) => setConfirm(e.target.value)} />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setRestoring(null)} disabled={restore.isPending}>Cancel</Button>
          <Button color="warning" variant="contained" disabled={confirm !== 'RESTORE' || restore.isPending} onClick={() => restoring && restore.mutate(restoring)}>{restore.isPending ? 'Restoring…' : 'Restore'}</Button>
        </DialogActions>
      </Dialog>
      <ConfirmDialog open={!!deleting} danger title="Delete backup" confirmLabel="Delete" busy={remove.isPending} onClose={() => setDeleting(null)} onConfirm={() => deleting && remove.mutate(deleting)} message="This backup file will be removed from the server." />
    </>
  );
}
