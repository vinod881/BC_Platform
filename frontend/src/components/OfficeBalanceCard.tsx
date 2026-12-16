import { Card, CardActionArea, CardContent, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { officeSummary } from '../api/office';
import { money } from '../format';

/** Dashboard card: money in hand in the office account. Loads on its own. */
export default function OfficeBalanceCard() {
  const navigate = useNavigate();
  const q = useQuery({ queryKey: ['office', 'summary', 'all'], queryFn: () => officeSummary(), refetchInterval: 60_000 });
  const s = q.data;
  return (
    <Card sx={{ height: '100%', borderLeft: 4, borderLeftColor: 'success.main' }}>
      <CardActionArea onClick={() => navigate('/office')} sx={{ height: '100%' }}>
        <CardContent>
          <Typography variant="overline" color="text.primary" sx={{ fontWeight: 700 }}>Office Account · Money in hand</Typography>
          <Typography variant="h5" sx={{ mt: 0.5, fontWeight: 800, color: 'success.main' }}>{s ? money(s.officeBalance) : q.isError ? 'Unavailable' : '…'}</Typography>
          <Typography variant="caption" color="text.secondary">
            {s ? `Collected ${money(s.totalCollected + s.totalFines)} − paid to winners ${money(s.totalPaidToWinners)}` : 'Open to see details'}
          </Typography>
        </CardContent>
      </CardActionArea>
    </Card>
  );
}
