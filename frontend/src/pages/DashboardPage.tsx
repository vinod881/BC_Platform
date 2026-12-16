import { Box, Card, CardActionArea, CardContent, Chip, LinearProgress, Stack, Table, TableBody, TableCell, TableHead, TableRow, Typography, useTheme } from '@mui/material';
import Grid from '@mui/material/Grid2';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import type { Dashboard, DashboardGroup, ReceiverCard } from '../api/types';
import { dashboardReceipts } from '../api/bc';
import OfficeBalanceCard from '../components/OfficeBalanceCard';
import { Empty, PageHeader, QueryState, StatCard } from '../components/ui';
import { money, monthLabel } from '../format';

export default function DashboardPage() {
  const theme = useTheme();
  const navigate = useNavigate();
  const q = useQuery({ queryKey: ['dashboard'], queryFn: async () => (await api.get<Dashboard>('/dashboard')).data, refetchInterval: 30_000 });
  const d = q.data;
  const collectedColor = theme.palette.success.main;
  const pendingColor = theme.palette.warning.main;

  return (
    <>
      <Box sx={{
        position: 'relative', overflow: 'hidden', mb: 3, p: { xs: 2.5, sm: 4 }, borderRadius: 4, color: '#fff',
        background: 'linear-gradient(135deg, #0f2a7a 0%, #1e3a8a 45%, #0d9488 100%)', boxShadow: '0 10px 30px rgba(15,42,122,0.35)',
        '&::before': { content: '""', position: 'absolute', right: -60, top: -60, width: 220, height: 220, borderRadius: '50%', background: 'rgba(255,255,255,0.10)' },
        '&::after': { content: '""', position: 'absolute', right: 80, bottom: -90, width: 200, height: 200, borderRadius: '50%', background: 'rgba(255,255,255,0.07)' },
      }}>
        <Typography variant="overline" sx={{ opacity: 0.85, letterSpacing: 2 }}>Welcome</Typography>
        <Typography variant="h4" sx={{ fontWeight: 800, letterSpacing: 0.5, position: 'relative' }}>SRI KETAKI SANGAMESHWAR ENTERPRISES</Typography>
        <Typography variant="body1" sx={{ opacity: 0.9, position: 'relative' }}>BC management · {new Date().toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}</Typography>
      </Box>
      <PageHeader title="Dashboard" subtitle={d ? `Overview for ${monthLabel(d.month)}` : undefined} />
      <QueryState isLoading={q.isLoading} error={q.error} refetch={() => void q.refetch()}>
        {d && (
          <Grid container spacing={2}>
            <Grid size={{ xs: 6, md: 2 }}><StatCard label="Total BC" value={d.totalGroups} hint="Active groups" /></Grid>
            <Grid size={{ xs: 6, md: 2 }}><StatCard label="Members" value={d.activeMembers} color={theme.palette.secondary.main} /></Grid>
            <Grid size={{ xs: 6, md: 2 }}><StatCard label="Pending" value={money(d.pendingAmount)} hint="This month" color={pendingColor} /></Grid>
            <Grid size={{ xs: 6, md: 2 }}><StatCard label="Collected" value={money(d.monthlyCollection)} hint={`of ${money(d.expectedAmount)} expected`} color={collectedColor} /></Grid>
            <Grid size={{ xs: 6, md: 2 }}><ReceiverStat card={d.paidToAjay} fallback="Ajay" color={theme.palette.info.main} /></Grid>
            <Grid size={{ xs: 6, md: 2 }}><ReceiverStat card={d.paidToAkash} fallback="Akash" color="#9c27b0" /></Grid>
            <Grid size={{ xs: 6, md: 3 }}><StatCard label="Fine collected" value={money(d.fineCollected)} hint="This month" color={collectedColor} /></Grid>
            <Grid size={{ xs: 6, md: 3 }}><StatCard label="Fine pending" value={money(d.finePending)} hint="This month" color={pendingColor} /></Grid>
            <Grid size={{ xs: 6, md: 3 }}><StatCard label="Today's collection" value={money(d.todaysPaymentsAmount)} hint={`${d.todaysPaymentsCount} payments today`} color={theme.palette.info.main} /></Grid>
            <Grid size={{ xs: 6, md: 3 }}><StatCard label="Pending members" value={d.pendingMembers} hint="Not paid this month" color={pendingColor} /></Grid>

            <Grid size={{ xs: 12, md: 4 }}><OfficeBalanceCard /></Grid>
            <Grid size={12}><ReceiptsBlocks /></Grid>

            {d.groupBreakdown.slice(0, 3).map((g) => (
              <Grid key={g.groupId} size={{ xs: 12, md: 4 }}><BcCard group={g} onOpen={() => navigate(`/groups/${g.groupId}`)} /></Grid>
            ))}
            {d.groupBreakdown.length > 3 && (
              <Grid size={{ xs: 12, md: 4 }}>
                <Card sx={{ height: '100%' }}>
                  <CardActionArea sx={{ height: '100%', minHeight: 150 }} onClick={() => navigate('/groups')}>
                    <CardContent sx={{ textAlign: 'center' }}>
                      <Typography variant="h6">View More</Typography>
                      <Typography variant="body2" color="text.secondary">{d.groupBreakdown.length - 3} more BC {d.groupBreakdown.length - 3 === 1 ? 'group' : 'groups'}</Typography>
                    </CardContent>
                  </CardActionArea>
                </Card>
              </Grid>
            )}
          </Grid>
        )}
      </QueryState>
    </>
  );
}

function ReceiverStat({ card, fallback, color }: { card: ReceiverCard; fallback: string; color: string }) {
  if (!card.configured) {
    return <StatCard label={`Paid to ${fallback}`} value={money(0)} hint={`No admin named ${fallback} yet`} color={color} />;
  }
  return <StatCard label={`Paid to ${card.name.split(' ')[0]}`} value={money(card.monthAmount)} hint={`${card.monthCount} payments this month · ${money(card.totalAmount)} all time`} color={color} />;
}

function BcCard({ group: g, onOpen }: { group: DashboardGroup; onOpen: () => void }) {
  const total = g.paidCount + g.pendingCount;
  const pct = total === 0 ? 0 : Math.round((g.paidCount / total) * 100);
  return (
    <Card sx={{ height: '100%' }}>
      <CardActionArea sx={{ height: '100%' }} onClick={onOpen}>
        <CardContent>
          <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
            <Typography variant="h6" noWrap sx={{ pr: 1 }}>{g.groupName}</Typography>
            <Chip size="small" label={g.monthNumber > 0 ? `Month ${g.monthNumber}/${g.durationMonths}` : 'Not started'} />
          </Stack>
          <Typography variant="body2" color="text.secondary">{money(g.monthlyAmount)} per month · {g.seats} seats</Typography>
          <LinearProgress variant="determinate" value={pct} color="success" sx={{ my: 1.5, height: 8, borderRadius: 4 }} />
          <Stack direction="row" justifyContent="space-between">
            <Box><Typography variant="caption" color="text.secondary">Collected</Typography><Typography sx={{ fontWeight: 600 }}>{money(g.collected)}</Typography></Box>
            <Box sx={{ textAlign: 'right' }}><Typography variant="caption" color="text.secondary">Pending</Typography><Typography sx={{ fontWeight: 600 }}>{money(g.pending)}</Typography></Box>
          </Stack>
          <Typography variant="caption" color="text.secondary">{g.paidCount} of {total} paid</Typography>
        </CardContent>
      </CardActionArea>
    </Card>
  );
}

/** Ajay and Akash, each with how many members paid them and how much, split by BC. Loads on its own so it never blocks the rest of the page. */
function ReceiptsBlocks() {
  const navigate = useNavigate();
  const q = useQuery({ queryKey: ['dashboard', 'receipts'], queryFn: dashboardReceipts, refetchInterval: 30_000 });
  const r = q.data;
  return (
    <QueryState isLoading={q.isLoading} error={q.error} refetch={() => void q.refetch()}>
      {r && (
        <>
          <Grid container spacing={2}>
            {r.receivers.filter((x) => /^(ajay|akash)/i.test(x.name.trim())).map((x) => (
              <Grid key={x.adminId} size={{ xs: 12, md: 6 }}>
                <Card sx={{ height: '100%' }}><CardContent>
                  <Stack direction="row" justifyContent="space-between" alignItems="baseline" flexWrap="wrap">
                    <Typography variant="h6">Paid to {x.name}</Typography>
                    <Typography variant="body2" color="text.secondary">{monthLabel(r.month)}: {x.monthCount} members · {money(x.monthAmount)}</Typography>
                  </Stack>
                  <Typography variant="caption" color="text.secondary">All BCs, all months: {x.totalCount} payments · {money(x.totalAmount)}</Typography>
                  {x.groups.length === 0 ? <Empty text="No active BC yet." /> : (
                    <Box sx={{ overflowX: 'auto', mt: 1 }}>
                      <Table size="small">
                        <TableHead><TableRow><TableCell>BC</TableCell><TableCell align="right">This month</TableCell><TableCell align="right">All months</TableCell></TableRow></TableHead>
                        <TableBody>
                          {x.groups.map((g) => (
                            <TableRow key={g.groupId} hover sx={{ cursor: 'pointer' }} onClick={() => navigate(`/groups/${g.groupId}`)}>
                              <TableCell>{g.groupName}</TableCell>
                              <TableCell align="right">{g.monthCount} · {money(g.monthAmount)}</TableCell>
                              <TableCell align="right">{g.totalCount} · {money(g.totalAmount)}</TableCell>
                            </TableRow>
                          ))}
                        </TableBody>
                      </Table>
                    </Box>
                  )}
                </CardContent></Card>
              </Grid>
            ))}
          </Grid>
          {r.unassignedCount > 0 && (
            <Typography variant="caption" color="warning.main" sx={{ display: 'block', mt: 1 }}>
              {r.unassignedCount} paid {r.unassignedCount === 1 ? 'payment' : 'payments'} ({money(r.unassignedAmount)}) have no receiver chosen. Open the BC and pick Ajay or Akash in the Paid to column.
            </Typography>
          )}
        </>
      )}
    </QueryState>
  );
}
