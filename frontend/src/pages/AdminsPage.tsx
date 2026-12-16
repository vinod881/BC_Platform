import { Button, Dialog, DialogActions, DialogContent, DialogTitle, IconButton, MenuItem, Stack, Switch, TextField, Tooltip } from '@mui/material';
import Add from '@mui/icons-material/Add';
import Edit from '@mui/icons-material/Edit';
import LockReset from '@mui/icons-material/LockReset';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { FormEvent, useState } from 'react';
import { api } from '../api/client';
import type { Admin, AdminRole } from '../api/types';
import DataTable from '../components/DataTable';
import { PageHeader, QueryState, StatusChip, useNotify } from '../components/ui';
import { dateTime } from '../format';

export default function AdminsPage() {
  const qc = useQueryClient();
  const [form, setForm] = useState<Admin | 'new' | null>(null);
  const [reset, setReset] = useState<Admin | null>(null);
  const list = useQuery({ queryKey: ['admins'], queryFn: async () => (await api.get<Admin[]>('/admins')).data });
  const refresh = () => { void qc.invalidateQueries({ queryKey: ['admins'] }); };
  return (
    <>
      <PageHeader title="Admins" subtitle="People who can sign in. There are no member logins." actions={<Button variant="contained" startIcon={<Add />} onClick={() => setForm('new')}>New admin</Button>} />
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable rows={list.data ?? []} rowKey={(a) => a.id}
          columns={[
            { header: 'Name', render: (a) => a.fullName },
            { header: 'Username', render: (a) => a.username },
            { header: 'Role', render: (a) => (a.role === 'SUPER_ADMIN' ? 'Super admin' : 'Admin') },
            { header: 'Status', render: (a) => <StatusChip value={a.enabled ? 'ACTIVE' : 'INACTIVE'} label={a.enabled ? 'Active' : 'Disabled'} /> },
            { header: 'Last sign-in', hideOnMobile: true, render: (a) => dateTime(a.lastLoginAt) },
            { header: '', align: 'right', render: (a) => (
              <>
                <Tooltip title="Edit"><IconButton size="small" onClick={() => setForm(a)}><Edit fontSize="small" /></IconButton></Tooltip>
                <Tooltip title="Reset password"><IconButton size="small" onClick={() => setReset(a)}><LockReset fontSize="small" /></IconButton></Tooltip>
              </>
            ) },
          ]} />
      </QueryState>
      {form && <AdminDialog admin={form === 'new' ? null : form} onClose={() => setForm(null)} onSaved={() => { setForm(null); refresh(); }} />}
      {reset && <ResetDialog admin={reset} onClose={() => setReset(null)} />}
    </>
  );
}

function AdminDialog({ admin, onClose, onSaved }: { admin: Admin | null; onClose: () => void; onSaved: () => void }) {
  const notify = useNotify();
  const [f, setF] = useState({ username: admin?.username ?? '', fullName: admin?.fullName ?? '', role: (admin?.role ?? 'ADMIN') as AdminRole, enabled: admin?.enabled ?? true, password: '' });
  const save = useMutation({
    mutationFn: async () => admin
      ? (await api.put(`/admins/${admin.id}`, { fullName: f.fullName, role: f.role, enabled: f.enabled })).data
      : (await api.post('/admins', { username: f.username, fullName: f.fullName, role: f.role, temporaryPassword: f.password })).data,
    onSuccess: () => { notify.success(admin ? 'Admin updated.' : 'Admin created. They must change the password at first sign-in.'); onSaved(); }, onError: notify.error,
  });
  const submit = (e: FormEvent) => { e.preventDefault(); save.mutate(); };
  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <form onSubmit={submit}>
        <DialogTitle>{admin ? 'Edit admin' : 'New admin'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            <TextField label="Username" value={f.username} onChange={(e) => setF({ ...f, username: e.target.value })} disabled={!!admin} required autoFocus={!admin} />
            <TextField label="Full name" value={f.fullName} onChange={(e) => setF({ ...f, fullName: e.target.value })} required />
            <TextField select label="Role" value={f.role} onChange={(e) => setF({ ...f, role: e.target.value as AdminRole })}>
              <MenuItem value="ADMIN">Admin</MenuItem><MenuItem value="SUPER_ADMIN">Super admin</MenuItem>
            </TextField>
            {admin ? (
              <Stack direction="row" alignItems="center"><Switch checked={f.enabled} onChange={(e) => setF({ ...f, enabled: e.target.checked })} /> Can sign in</Stack>
            ) : (
              <TextField label="Temporary password" type="password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} required autoComplete="new-password" helperText="10+ characters with upper case, lower case and a digit. They must change it at first sign-in." />
            )}
          </Stack>
        </DialogContent>
        <DialogActions><Button onClick={onClose}>Cancel</Button><Button type="submit" variant="contained" disabled={save.isPending}>Save</Button></DialogActions>
      </form>
    </Dialog>
  );
}

function ResetDialog({ admin, onClose }: { admin: Admin; onClose: () => void }) {
  const notify = useNotify();
  const [pw, setPw] = useState('');
  const save = useMutation({
    mutationFn: async () => (await api.post(`/admins/${admin.id}/reset-password`, { temporaryPassword: pw })).data,
    onSuccess: () => { notify.success('Password reset. They are signed out everywhere and must choose a new one.'); onClose(); }, onError: notify.error,
  });
  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>Reset password — {admin.fullName}</DialogTitle>
      <DialogContent>
        <TextField sx={{ mt: 1 }} fullWidth label="Temporary password" type="password" value={pw} onChange={(e) => setPw(e.target.value)} autoComplete="new-password" />
      </DialogContent>
      <DialogActions><Button onClick={onClose}>Cancel</Button><Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending || !pw}>Reset</Button></DialogActions>
    </Dialog>
  );
}
