import { Button, Card, CardContent, Grid2 as Grid, MenuItem, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { api, download } from '../api/client';
import type { GroupOption, PageResponse, Member } from '../api/types';
import { PageHeader, useNotify } from '../components/ui';
import { currentMonth } from '../format';

export default function ReportsPage() {
  const notify = useNotify();
  const [groupId, setGroupId] = useState('');
  const [month, setMonth] = useState(currentMonth());
  const [year, setYear] = useState(String(new Date().getFullYear()));
  const [memberId, setMemberId] = useState('');
  const groups = useQuery({ queryKey: ['groups', 'options'], queryFn: async () => (await api.get<GroupOption[]>('/groups/options')).data });
  const members = useQuery({
    queryKey: ['members', 'all', groupId], enabled: !!groupId,
    queryFn: async () => (await api.get<PageResponse<Member> | Member[]>(`/groups/${groupId}/members/all`)).data,
  });
  const memberList: Member[] = Array.isArray(members.data) ? members.data : members.data?.content ?? [];
  const run = (url: string, params: Record<string, unknown>) => void download(url, params).catch(notify.error);
  const need = !groupId;

  const Buttons = ({ url, params, disabled, formats = ['PDF', 'XLSX'] }: { url: string; params: Record<string, unknown>; disabled?: boolean; formats?: string[] }) => (
    <Stack direction="row" spacing={1}>
      {formats.map((f) => <Button key={f} size="small" variant="outlined" disabled={disabled} onClick={() => run(url, { ...params, format: f })}>{f === 'XLSX' ? 'Excel' : 'PDF'}</Button>)}
    </Stack>
  );
  const Block = ({ title, text, children }: { title: string; text: string; children: React.ReactNode }) => (
    <Grid size={{ xs: 12, md: 6 }}>
      <Card sx={{ height: '100%' }}><CardContent>
        <Typography variant="h6">{title}</Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>{text}</Typography>
        {children}
      </CardContent></Card>
    </Grid>
  );

  return (
    <>
      <PageHeader title="Reports" subtitle="Download as PDF to print or Excel to work with." />
      <Card sx={{ mb: 3 }}><CardContent>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
          <TextField select size="small" label="BC group" value={groupId} onChange={(e) => { setGroupId(e.target.value); setMemberId(''); }} sx={{ minWidth: 240 }}>
            {(groups.data ?? []).map((g) => <MenuItem key={g.id} value={String(g.id)}>{g.name}</MenuItem>)}
          </TextField>
          <TextField size="small" type="month" label="Month" value={month} onChange={(e) => setMonth(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
          <TextField size="small" type="number" label="Year" value={year} onChange={(e) => setYear(e.target.value)} sx={{ width: 120 }} />
        </Stack>
      </CardContent></Card>
      <Grid container spacing={2}>
        <Block title="Monthly report" text="Every member for the chosen month: paid, pending, who received the money.">
          <Buttons url="/reports/monthly" params={{ groupId, month }} disabled={need} />
        </Block>
        <Block title="Yearly report" text="Month-by-month totals and winners for the chosen year.">
          <Buttons url="/reports/yearly" params={{ groupId, year }} disabled={need} />
        </Block>
        <Block title="Complete register" text="Summary, members and one sheet per month for the whole BC.">
          <Buttons url={`/reports/groups/${groupId}/register`} params={{}} disabled={need} />
        </Block>
        <Block title="Winners" text="Who won each month and the payout.">
          <Buttons url={`/reports/groups/${groupId}/winners`} params={{}} disabled={need} />
        </Block>
        <Block title="Pending payments" text="Unpaid amounts. Choose a group, or leave empty in the Pending page for all.">
          <Buttons url="/reports/pending" params={{ groupId: groupId || undefined }} />
        </Block>
        <Block title="Member statement" text="Every month for one member, with receipts.">
          <Stack direction="row" spacing={1} alignItems="center">
            <TextField select size="small" label="Member" value={memberId} onChange={(e) => setMemberId(e.target.value)} sx={{ minWidth: 220 }} disabled={need}>
              {memberList.map((m) => <MenuItem key={m.id} value={String(m.id)}>#{m.seatNo} {m.name}</MenuItem>)}
            </TextField>
            <Buttons url={`/reports/members/${memberId}/statement`} params={{}} disabled={!memberId} />
          </Stack>
        </Block>
      </Grid>
    </>
  );
}
