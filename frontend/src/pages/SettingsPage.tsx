import { Alert, Autocomplete, Button, Card, CardContent, Divider, FormControlLabel, MenuItem, Stack, Switch, TextField, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, QueryState, useNotify } from '../components/ui';

const ZONES = ['Asia/Kolkata', 'UTC', 'Asia/Dubai', 'Asia/Singapore', 'Europe/London', 'America/New_York'];
const PROVIDERS: Record<string, string> = { manual: 'Manual: send from my own WhatsApp', meta: 'Meta WhatsApp Cloud API', twilio: 'Twilio', interakt: 'Interakt', gupshup: 'Gupshup' };

export default function SettingsPage() {
  const { isSuper } = useAuth();
  const qc = useQueryClient();
  const notify = useNotify();
  const q = useQuery({ queryKey: ['settings'], queryFn: async () => (await api.get<Record<string, string>>('/settings')).data });
  const [v, setV] = useState<Record<string, string>>({});
  useEffect(() => { if (q.data) setV(q.data); }, [q.data]);
  const save = useMutation({
    mutationFn: async () => (await api.put<Record<string, string>>('/settings', { values: v })).data,
    onSuccess: () => {
      notify.success('Settings saved.');
      void qc.invalidateQueries({ queryKey: ['settings'] });
      void qc.invalidateQueries({ queryKey: ['messaging'] });
    },
    onError: notify.error,
  });
  const bool = (k: string) => v[k] === 'true';
  const toggle = (k: string) => setV({ ...v, [k]: String(!bool(k)) });
  const text = (k: string) => (e: { target: { value: string } }) => setV({ ...v, [k]: e.target.value });
  const num = (k: string, label: string, min: number, max: number, helper?: string) => (
    <TextField label={label} type="number" value={v[k] ?? ''} onChange={text(k)} disabled={!isSuper} helperText={helper} slotProps={{ htmlInput: { min, max } }} />
  );
  return (
    <>
      <PageHeader title="Settings" subtitle="Office-wide options. Changes apply from the next run; nothing needs a restart." />
      <QueryState isLoading={q.isLoading} error={q.error} refetch={() => void q.refetch()}>
        <Stack spacing={2} sx={{ maxWidth: 680 }}>
          {!isSuper && <Alert severity="info">Only a super admin can change settings.</Alert>}
          <Card><CardContent>
            <Stack spacing={2}>
              <Typography variant="h6">Office</Typography>
              <TextField label="Office name (shown on reports and messages)" value={v['organization.name'] ?? ''} onChange={text('organization.name')} disabled={!isSuper} />
              <FormControlLabel control={<Switch checked={bool('reminders.enabled')} onChange={() => toggle('reminders.enabled')} disabled={!isSuper} />} label="Prepare payment reminders every day" />
              <FormControlLabel control={<Switch checked={bool('locks.auto.past.months')} onChange={() => toggle('locks.auto.past.months')} disabled={!isSuper} />} label="Lock finished months automatically" />
              <FormControlLabel control={<Switch checked={bool('backup.auto.enabled')} onChange={() => toggle('backup.auto.enabled')} disabled={!isSuper} />} label="Take an automatic backup every night" />
              {num('backup.retention.count', 'Automatic backups to keep', 1, 365)}
            </Stack>
          </CardContent></Card>

          <Card><CardContent>
            <Stack spacing={2}>
              <Typography variant="h6">Automatic reminders</Typography>
              <Typography variant="body2" color="text.secondary">The BC reminder, BC day reminder, payment due reminder and final reminder are sent automatically at the time below. The winner message is sent the moment a winner is saved.</Typography>
              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
                <TextField label="Reminder time" type="time" value={v['reminder.time'] ?? ''} onChange={text('reminder.time')} disabled={!isSuper} slotProps={{ inputLabel: { shrink: true } }} fullWidth />
                <Autocomplete freeSolo options={ZONES} value={v['messaging.timezone'] ?? ''} disabled={!isSuper} fullWidth
                  onInputChange={(_, val) => setV((cur) => ({ ...cur, 'messaging.timezone': val }))}
                  renderInput={(params) => <TextField {...params} label="Notification time zone" helperText="For example Asia/Kolkata" />} />
              </Stack>
              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
                <TextField fullWidth label="BC reminder: days before the BC date" type="number" value={v['reminder.bc.days.before'] ?? ''} onChange={text('reminder.bc.days.before')} disabled={!isSuper} slotProps={{ htmlInput: { min: 0, max: 30 } }} helperText="1 = the day before. 0 = no separate reminder" />
                <TextField fullWidth label="Due reminder: days before the due date" type="number" value={v['reminder.due.days.before'] ?? ''} onChange={text('reminder.due.days.before')} disabled={!isSuper} slotProps={{ htmlInput: { min: 0, max: 30 } }} helperText="0 = on the due date" />
              </Stack>
              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
                <TextField fullWidth label="Final reminder: days after the due date" type="number" value={v['reminder.final.days.after'] ?? ''} onChange={text('reminder.final.days.after')} disabled={!isSuper} slotProps={{ htmlInput: { min: 1, max: 30 } }} helperText="1 = the day after" />
                <TextField select fullWidth label="Default message language" value={v['messaging.default.language'] ?? 'EN'} onChange={text('messaging.default.language')} disabled={!isSuper} helperText="Used when a member has no language set">
                  <MenuItem value="EN">English</MenuItem><MenuItem value="KN">Kannada</MenuItem><MenuItem value="MR">Marathi</MenuItem>
                </TextField>
              </Stack>
              <Divider />
              <Typography variant="subtitle1">Late fine</Typography>
              <FormControlLabel control={<Switch checked={bool('fine.enabled')} onChange={() => toggle('fine.enabled')} disabled={!isSuper} />} label="Add a fine automatically to payments that are unpaid after the due date" />
              {num('fine.amount', 'Fine amount (₹)', 0, 1000000, 'Added once to each late payment, and included in every total and report.')}
            </Stack>
          </CardContent></Card>

          <Card><CardContent>
            <Stack spacing={2}>
              <Typography variant="h6">Channels</Typography>
              <FormControlLabel control={<Switch checked={bool('messaging.whatsapp.enabled')} onChange={() => toggle('messaging.whatsapp.enabled')} disabled={!isSuper} />} label="Send WhatsApp messages" />
              <TextField select label="WhatsApp provider" value={v['messaging.whatsapp.provider'] ?? 'meta'} onChange={text('messaging.whatsapp.provider')} disabled={!isSuper}
                helperText="The provider’s keys are set on the server (see the .env file). They are never shown here.">
                {Object.entries(PROVIDERS).map(([k, label]) => <MenuItem key={k} value={k}>{label}</MenuItem>)}
              </TextField>
              <FormControlLabel control={<Switch checked={bool('messaging.email.enabled')} onChange={() => toggle('messaging.email.enabled')} disabled={!isSuper} />} label="Send e-mails" />
              {num('retry.count', 'Retries when sending fails', 0, 10, 'After the last retry the message is marked as failed.')}
              <Divider />
              <Typography variant="subtitle1">Monthly report</Typography>
              <FormControlLabel control={<Switch checked={bool('report.monthly.enabled')} onChange={() => toggle('report.monthly.enabled')} disabled={!isSuper} />} label="E-mail a summary on the last day of every month" />
              <TextField label="Report e-mail addresses (Ajay, Akash)" value={v['report.monthly.emails'] ?? ''} onChange={text('report.monthly.emails')} disabled={!isSuper} helperText="Separate several addresses with commas." />
            </Stack>
          </CardContent></Card>
          {isSuper && <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending} sx={{ alignSelf: 'flex-start' }}>Save settings</Button>}
        </Stack>
      </QueryState>
    </>
  );
}
