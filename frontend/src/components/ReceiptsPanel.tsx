import { Card, CardContent, Grid2 as Grid, Table, TableBody, TableCell, TableHead, TableRow, Typography, Box } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { groupReceipts } from '../api/bc';
import type { Group } from '../api/types';
import { money, monthLabel } from '../format';
import { QueryState, StatCard } from './ui';

/** On a BC page: how many members paid Ajay and Akash this month, and the same for every month of the BC. */
export default function ReceiptsPanel({ group, collectionId }: { group: Group; collectionId: number }) {
  const q = useQuery({ queryKey: ['receipts', group.id], queryFn: () => groupReceipts(group.id) });
  const r = q.data;
  const current = r?.months.find((m) => m.collectionId === collectionId);
  const isCollector = (name: string) => /^(ajay|akash)/i.test(name.trim());
  const others = (current?.receivers ?? []).filter((x) => !isCollector(x.name) && x.count > 0);
  const colors = ['#0288d1', '#9c27b0', '#2e7d32', '#ed6c02'];

  return (
    <QueryState isLoading={q.isLoading} error={q.error} refetch={() => void q.refetch()}>
      {r && (
        <Box sx={{ mb: 2 }}>
          <Grid container spacing={2} sx={{ mb: 2 }}>
            {(current?.receivers ?? r.totals).filter((x) => isCollector(x.name)).map((x, i) => {
              const total = r.totals.find((t) => t.adminId === x.adminId);
              return (
                <Grid key={x.adminId} size={{ xs: 12, sm: 6, md: 3 }}>
                  <StatCard label={`Paid to ${x.name.split(' ')[0]}`} value={`${x.count} ${x.count === 1 ? 'member' : 'members'}`} color={colors[i % colors.length]}
                    hint={`${money(x.amount)} this month · ${total?.count ?? 0} payments, ${money(total?.amount ?? 0)} in all months`} />
                </Grid>
              );
            })}
            {others.length > 0 && (
              <Grid size={{ xs: 12, sm: 6, md: 3 }}>
                <StatCard label="Not Ajay or Akash" value={`${others.reduce((n, x) => n + x.count, 0)} members`} color="#ed6c02" hint="Paid before Ajay and Akash were added. Pick Ajay or Akash in the Paid to column." />
              </Grid>
            )}
            {current && current.unassignedCount > 0 && (
              <Grid size={{ xs: 12, sm: 6, md: 3 }}>
                <StatCard label="No receiver chosen" value={`${current.unassignedCount} members`} color="#ed6c02" hint={`${money(current.unassignedAmount)} · pick Ajay or Akash in the Paid to column`} />
              </Grid>
            )}
          </Grid>
          <Card><CardContent>
            <Typography variant="h6" gutterBottom>Money received, month by month</Typography>
            <Box sx={{ overflowX: 'auto' }}>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Month</TableCell>
                    {r.totals.filter((t) => isCollector(t.name)).map((t) => <TableCell key={t.adminId} align="right">Paid to {t.name.split(' ')[0]}</TableCell>)}
                    <TableCell align="right">No receiver</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {r.months.map((m) => (
                    <TableRow key={m.collectionId} selected={m.collectionId === collectionId}>
                      <TableCell>{monthLabel(m.month.slice(0, 7))}</TableCell>
                      {m.receivers.filter((x) => isCollector(x.name)).map((x) => <TableCell key={x.adminId} align="right">{x.count} · {money(x.amount)}</TableCell>)}
                      <TableCell align="right">{m.unassignedCount > 0 ? `${m.unassignedCount} · ${money(m.unassignedAmount)}` : '—'}</TableCell>
                    </TableRow>
                  ))}
                  <TableRow>
                    <TableCell sx={{ fontWeight: 700 }}>All months</TableCell>
                    {r.totals.filter((t) => isCollector(t.name)).map((t) => <TableCell key={t.adminId} align="right" sx={{ fontWeight: 700 }}>{t.count} · {money(t.amount)}</TableCell>)}
                    <TableCell />
                  </TableRow>
                </TableBody>
              </Table>
            </Box>
          </CardContent></Card>
        </Box>
      )}
    </QueryState>
  );
}
