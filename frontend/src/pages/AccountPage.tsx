import { Alert, Button, Card, CardContent, Stack, TextField } from '@mui/material';
import { FormEvent, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, useNotify } from '../components/ui';

export default function AccountPage() {
  const { me, logout } = useAuth();
  const notify = useNotify();
  const navigate = useNavigate();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [again, setAgain] = useState('');
  const [busy, setBusy] = useState(false);
  const mismatch = again.length > 0 && next !== again;

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (mismatch) return;
    setBusy(true);
    try {
      await api.post('/auth/change-password', { currentPassword: current, newPassword: next });
      notify.success('Password changed. Please sign in again.');
      await logout();
      navigate('/login', { replace: true });
    } catch (err) {
      notify.error(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader title="Change password" subtitle={me?.mustChangePassword ? 'You must set a new password before you can use the system.' : 'Choose a strong password that you do not use anywhere else.'} />
      <Card sx={{ maxWidth: 480 }}>
        <CardContent>
          <form onSubmit={submit}>
            <Stack spacing={2}>
              {me?.mustChangePassword && <Alert severity="warning">This is your first sign-in or your password was reset.</Alert>}
              <TextField label="Current password" type="password" value={current} onChange={(e) => setCurrent(e.target.value)} autoComplete="current-password" required />
              <TextField label="New password" type="password" value={next} onChange={(e) => setNext(e.target.value)} autoComplete="new-password" required helperText="At least 10 characters with an upper case letter, a lower case letter and a digit." />
              <TextField label="New password again" type="password" value={again} onChange={(e) => setAgain(e.target.value)} autoComplete="new-password" required error={mismatch} helperText={mismatch ? 'The passwords do not match.' : ' '} />
              <Button type="submit" variant="contained" disabled={busy || mismatch}>Change password</Button>
            </Stack>
          </form>
        </CardContent>
      </Card>
    </>
  );
}
