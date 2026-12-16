import Add from '@mui/icons-material/Add';
import { Autocomplete, Button, Checkbox, Chip, Dialog, DialogActions, DialogContent, DialogTitle, FormControlLabel, MenuItem, Stack, TextField, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { cancelCampaign, createCampaign, getCampaignOptions, getCampaigns } from '../../api/messaging';
import { api } from '../../api/client';
import type { Campaign, CampaignAudience, CampaignKind, Group, Member, PageResponse } from '../../api/types';
import DataTable from '../DataTable';
import { ConfirmDialog, PageHeader, QueryState, StatusChip, useNotify } from '../ui';

const AUDIENCE: Record<CampaignAudience, string> = { ALL: 'All members', GROUP: 'One BC', MEMBERS: 'Selected members' };

export default function CampaignsTab() {
  const qc = useQueryClient();
  const notify = useNotify();
  const [open, setOpen] = useState(false);
  const [cancelling, setCancelling] = useState<Campaign | null>(null);
  const list = useQuery({ queryKey: ['messaging', 'campaigns'], queryFn: getCampaigns, refetchInterval: 20_000 });
  const cancel = useMutation({
    mutationFn: (c: Campaign) => cancelCampaign(c.id),
    onSuccess: () => { notify.success('Cancelled.'); setCancelling(null); void qc.invalidateQueries({ queryKey: ['messaging'] }); },
    onError: (e) => { setCancelling(null); notify.error(e); },
  });
  return (
    <>
      <PageHeader title="Greetings and broadcasts" subtitle="Schedule festival greetings, birthday wishes and notices. They are sent automatically at the chosen time."
        actions={<Button variant="contained" startIcon={<Add />} onClick={() => setOpen(true)}>New message</Button>} />
      <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
        <DataTable rows={list.data ?? []} rowKey={(c) => c.id} empty="Nothing scheduled yet."
          columns={[
            { header: 'When', render: (c) => c.scheduledAt.replace('T', ' ').slice(0, 16) },
            { header: 'Message', render: (c) => <><b>{c.title}</b><Typography variant="caption" display="block" color="text.secondary">{c.kind === 'GREETING' ? 'Greeting' : 'Broadcast'} · {c.occasion.replace('_', ' ').toLowerCase()}</Typography></> },
            { header: 'To', hideOnMobile: true, render: (c) => (c.audience === 'GROUP' ? c.groupName ?? 'One BC' : c.audience === 'MEMBERS' ? `${c.selectedMembers} selected` : AUDIENCE[c.audience]) },
            { header: 'Via', hideOnMobile: true, render: (c) => [c.whatsapp && 'WhatsApp', c.email && 'E-mail'].filter(Boolean).join(' + ') },
            { header: 'Status', render: (c) => <><StatusChip value={c.state} />{c.state === 'DONE' && <Typography variant="caption" display="block">{c.recipients} queued</Typography>}{c.errorMessage && <Typography variant="caption" color="error" display="block">{c.errorMessage}</Typography>}</> },
            { header: '', align: 'right', render: (c) => (c.state === 'SCHEDULED' ? <Button size="small" color="error" onClick={() => setCancelling(c)}>Cancel</Button> : null) },
          ]} />
      </QueryState>
      {open && <CampaignDialog onClose={() => setOpen(false)} onSaved={() => { setOpen(false); void qc.invalidateQueries({ queryKey: ['messaging'] }); }} />}
      <ConfirmDialog open={!!cancelling} danger title="Cancel scheduled message" confirmLabel="Cancel message" busy={cancel.isPending} onClose={() => setCancelling(null)} onConfirm={() => cancelling && cancel.mutate(cancelling)}
        message={<>“{cancelling?.title}” will not be sent.</>} />
    </>
  );
}

function CampaignDialog({ onClose, onSaved }: { onClose: () => void; onSaved: () => void }) {
  const notify = useNotify();
  const options = useQuery({ queryKey: ['messaging', 'campaign-options'], queryFn: getCampaignOptions });
  const groups = useQuery({ queryKey: ['groups', 'all-names'], queryFn: async () => (await api.get<PageResponse<Group>>('/groups', { params: { page: 0, size: 200 } })).data.content });
  const [kind, setKind] = useState<CampaignKind>('GREETING');
  const [occasion, setOccasion] = useState('DIWALI');
  const [title, setTitle] = useState('');
  const [subject, setSubject] = useState('');
  const [body, setBody] = useState('');
  const [audience, setAudience] = useState<CampaignAudience>('ALL');
  const [groupId, setGroupId] = useState('');
  const [picked, setPicked] = useState<Member[]>([]);
  const [whatsapp, setWhatsapp] = useState(true);
  const [email, setEmail] = useState(true);
  const [when, setWhen] = useState('');
  const groupMembers = useQuery({
    queryKey: ['group-members-all', groupId],
    enabled: audience === 'MEMBERS' && groupId !== '',
    queryFn: async () => (await api.get<Member[]>(`/groups/${groupId}/members/all`)).data,
  });
  const choices = kind === 'GREETING' ? options.data?.occasions ?? {} : options.data?.topics ?? {};

  const save = useMutation({
    mutationFn: () => createCampaign({
      kind, occasion, title: title.trim() || (choices[occasion] ?? occasion), subject: subject.trim() || null, body: body.trim() || null,
      audience, groupId: audience === 'GROUP' ? Number(groupId) : null, memberIds: audience === 'MEMBERS' ? picked.map((m) => m.id) : [],
      whatsapp, email, scheduledAt: when || null,
    }),
    onSuccess: () => { notify.success(when ? 'Scheduled.' : 'Sending now.'); onSaved(); },
    onError: notify.error,
  });
  const valid = (whatsapp || email) && (kind === 'GREETING' || body.trim() !== '')
    && (audience !== 'GROUP' || groupId !== '') && (audience !== 'MEMBERS' || picked.length > 0);

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>New greeting or broadcast</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          <Stack direction="row" spacing={2}>
            <TextField select label="Type" value={kind} onChange={(e) => { const k = e.target.value as CampaignKind; setKind(k); setOccasion(k === 'GREETING' ? 'DIWALI' : 'OFFICE_CLOSED'); }} fullWidth>
              <MenuItem value="GREETING">Greeting</MenuItem><MenuItem value="BROADCAST">Broadcast message</MenuItem>
            </TextField>
            <TextField select label={kind === 'GREETING' ? 'Occasion' : 'Topic'} value={occasion} onChange={(e) => setOccasion(e.target.value)} fullWidth>
              {Object.entries(choices).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}
            </TextField>
          </Stack>
          <TextField label="Title (for your list)" value={title} onChange={(e) => setTitle(e.target.value)} placeholder={choices[occasion]} />
          {kind === 'GREETING' ? (
            <Typography variant="body2" color="text.secondary">Leave the message empty to use the saved greeting template in each member’s language, or write your own below.</Typography>
          ) : null}
          <TextField label="Subject (for e-mail)" value={subject} onChange={(e) => setSubject(e.target.value)} />
          <TextField label={kind === 'GREETING' ? 'Message (optional)' : 'Message'} value={body} onChange={(e) => setBody(e.target.value)} multiline minRows={4} required={kind === 'BROADCAST'}
            helperText="You can use {MemberName}, {BCName} and {Organization}." slotProps={{ htmlInput: { maxLength: 4000 } }} />
          <TextField select label="Send to" value={audience} onChange={(e) => setAudience(e.target.value as CampaignAudience)}>
            {(Object.keys(AUDIENCE) as CampaignAudience[]).map((a) => <MenuItem key={a} value={a}>{AUDIENCE[a]}</MenuItem>)}
          </TextField>
          {audience !== 'ALL' && (
            <TextField select label="BC" value={groupId} onChange={(e) => { setGroupId(e.target.value); setPicked([]); }}>
              {(groups.data ?? []).map((g) => <MenuItem key={g.id} value={String(g.id)}>{g.name}</MenuItem>)}
            </TextField>
          )}
          {audience === 'MEMBERS' && (
            <Autocomplete multiple options={groupMembers.data ?? []} value={picked} onChange={(_, v) => setPicked(v)} loading={groupMembers.isLoading}
              getOptionLabel={(m) => `#${m.seatNo} ${m.name}`} isOptionEqualToValue={(a, b) => a.id === b.id} disabled={groupId === ''}
              renderTags={(v, getProps) => v.map((m, i) => <Chip size="small" label={m.name} {...getProps({ index: i })} key={m.id} />)}
              renderInput={(params) => <TextField {...params} label="Members" placeholder={groupId === '' ? 'Choose a BC first' : 'Search'} />} />
          )}
          <Stack direction="row" spacing={2}>
            <FormControlLabel control={<Checkbox checked={whatsapp} onChange={(e) => setWhatsapp(e.target.checked)} />} label="WhatsApp" />
            <FormControlLabel control={<Checkbox checked={email} onChange={(e) => setEmail(e.target.checked)} />} label="E-mail" />
          </Stack>
          <TextField label="Send at (empty = send now)" type="datetime-local" value={when} onChange={(e) => setWhen(e.target.value)} slotProps={{ inputLabel: { shrink: true } }}
            helperText="Time is in the notification time zone set in Settings." />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
        <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending || !valid}>{when ? 'Schedule' : 'Send now'}</Button>
      </DialogActions>
    </Dialog>
  );
}
