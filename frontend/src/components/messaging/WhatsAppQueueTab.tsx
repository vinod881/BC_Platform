import OpenInNew from '@mui/icons-material/OpenInNew';
import { Alert, Box, Button, Card, CardContent, Stack, Table, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { getWhatsAppQueue, markWhatsAppSent, skipWhatsApp } from '../../api/messaging';
import type { ManualWhatsAppItem } from '../../api/messaging';
import { dateTime } from '../../format';
import { Empty, QueryState, useNotify } from '../ui';

const TYPES: Record<string, string> = {
  BC_REMINDER: 'BC tomorrow', BC_DAY: 'BC day', WINNER: 'Winner', DUE_REMINDER: 'Payment due', FINAL_REMINDER: 'Final reminder',
  GREETING: 'Greeting', BROADCAST: 'Broadcast', TEST: 'Test',
};

/** Messages the system prepared for WhatsApp. The admin opens each one in their own WhatsApp, presses Send, then marks it done. */
export default function WhatsAppQueueTab() {
  const notify = useNotify();
  const qc = useQueryClient();
  const [opened, setOpened] = useState<number[]>([]);
  const list = useQuery({ queryKey: ['messaging', 'whatsapp-queue'], queryFn: getWhatsAppQueue, refetchInterval: 20_000 });
  const done = () => void qc.invalidateQueries({ queryKey: ['messaging'] });
  const sent = useMutation({ mutationFn: markWhatsAppSent, onSuccess: done, onError: notify.error });
  const skip = useMutation({ mutationFn: skipWhatsApp, onSuccess: done, onError: notify.error });
  const items = list.data ?? [];

  const open = (m: ManualWhatsAppItem) => {
    window.open(`https://wa.me/91${m.phone}?text=${encodeURIComponent(m.message)}`, '_blank', 'noopener');
    setOpened((o) => (o.includes(m.id) ? o : [...o, m.id]));
  };

  return (
    <QueryState isLoading={list.isLoading} error={list.error} refetch={() => void list.refetch()}>
      <Alert severity="info" sx={{ mb: 2 }}>
        For each member: press <b>Open WhatsApp</b>, press Send in WhatsApp, come back and press <b>Done</b>. Messages are sent from your own number.
        This list is used when the WhatsApp provider in Settings is set to <b>Manual</b>.
      </Alert>
      <Card><CardContent>
        <Typography variant="h6" gutterBottom>{items.length} {items.length === 1 ? 'message' : 'messages'} waiting</Typography>
        {items.length === 0 ? <Empty text="Nothing to send on WhatsApp right now." /> : (
          <Box sx={{ overflowX: 'auto' }}>
            <Table size="small">
              <TableHead><TableRow><TableCell>Member</TableCell><TableCell>BC</TableCell><TableCell>Message type</TableCell><TableCell>Message</TableCell><TableCell align="right">Action</TableCell></TableRow></TableHead>
              <TableBody>
                {items.map((m) => (
                  <TableRow key={m.id} hover>
                    <TableCell><Typography variant="body2" sx={{ fontWeight: 600 }}>{m.memberName}</Typography><Typography variant="caption" color="text.secondary">{m.phone}</Typography></TableCell>
                    <TableCell>{m.groupName ?? '—'}</TableCell>
                    <TableCell>{TYPES[m.type] ?? m.type}<Typography variant="caption" color="text.secondary" display="block">{dateTime(m.createdAt)}</Typography></TableCell>
                    <TableCell sx={{ maxWidth: 360 }}><Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }} noWrap title={m.message}>{m.message}</Typography></TableCell>
                    <TableCell align="right">
                      <Stack direction="row" spacing={1} justifyContent="flex-end">
                        <Button size="small" variant={opened.includes(m.id) ? 'outlined' : 'contained'} color="success" startIcon={<OpenInNew />} onClick={() => open(m)}>Open WhatsApp</Button>
                        <Button size="small" variant={opened.includes(m.id) ? 'contained' : 'outlined'} disabled={sent.isPending} onClick={() => sent.mutate(m.id)}>Done</Button>
                        <Button size="small" color="inherit" disabled={skip.isPending} onClick={() => skip.mutate(m.id)}>Skip</Button>
                      </Stack>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </Box>
        )}
      </CardContent></Card>
    </QueryState>
  );
}
