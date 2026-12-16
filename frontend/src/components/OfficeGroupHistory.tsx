import { Box, Card, CardContent, Chip, Table, TableBody, TableCell, TableFooter, TableHead, TableRow, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { officeWinners } from '../api/office';
import { Empty, QueryState } from './ui';
import { date, money, monthLabel } from '../format';

/** Month-by-month office history of one BC: what was collected, what the winner was paid, and the saving. */
export default function OfficeGroupHistory({ groupId }: { groupId: number }) {
  const q = useQuery({ queryKey: ['office', 'winners', { groupId }], queryFn: () => officeWinners({ groupId }) });
  const rows = q.data ? [...q.data].sort((a, b) => a.monthStart.localeCompare(b.monthStart)) : [];
  const collected = rows.reduce((t, r) => t + r.collected, 0);
  const paid = rows.reduce((t, r) => t + (r.amountPaid ?? 0), 0);
  const saving = rows.reduce((t, r) => t + (r.saving ?? 0), 0);
  return (
    <Card sx={{ mt: 2 }}><CardContent>
      <Typography variant="h6" sx={{ mb: 1 }}>Office account — month by month</Typography>
      <QueryState isLoading={q.isLoading} error={q.error} refetch={() => void q.refetch()}>
        {rows.length === 0 ? <Empty text="No winner chosen yet." /> : (
          <Box sx={{ overflowX: 'auto' }}>
            <Table size="small">
              <TableHead><TableRow>
                <TableCell>Month</TableCell><TableCell>Winner</TableCell><TableCell align="right">Collected</TableCell>
                <TableCell align="right">Paid to winner</TableCell><TableCell align="right">Saving</TableCell><TableCell>Paid by</TableCell>
              </TableRow></TableHead>
              <TableBody>
                {rows.map((r) => (
                  <TableRow key={r.winnerId} hover>
                    <TableCell>{monthLabel(r.monthStart.slice(0, 7))}</TableCell>
                    <TableCell>#{r.seatNo} {r.memberName}</TableCell>
                    <TableCell align="right">{money(r.collected)}</TableCell>
                    <TableCell align="right">{r.amountPaid === null ? <Chip size="small" color="warning" label="Payout pending" /> : money(r.amountPaid)}</TableCell>
                    <TableCell align="right">{r.saving === null ? '—' : money(r.saving)}</TableCell>
                    <TableCell>{r.paidByName ?? '—'}{r.paidOn ? ` · ${date(r.paidOn)}` : ''}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
              <TableFooter><TableRow>
                <TableCell colSpan={2}><b>Total</b></TableCell>
                <TableCell align="right"><b>{money(collected)}</b></TableCell>
                <TableCell align="right"><b>{money(paid)}</b></TableCell>
                <TableCell align="right"><b>{money(saving)}</b></TableCell>
                <TableCell />
              </TableRow></TableFooter>
            </Table>
          </Box>
        )}
      </QueryState>
    </CardContent></Card>
  );
}
