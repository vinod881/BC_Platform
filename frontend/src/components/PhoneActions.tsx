import Call from '@mui/icons-material/Call';
import WhatsApp from '@mui/icons-material/WhatsApp';
import { IconButton, ListItemText, Menu, MenuItem, Stack, Tooltip, Typography } from '@mui/material';
import { useState } from 'react';
import { composeWhatsApp } from '../api/messaging';
import type { WhatsAppKind } from '../api/messaging';
import { useNotify } from './ui';

function digits(phone: string): string {
  const d = phone.replace(/\D/g, '');
  return d.length > 10 ? d.slice(-10) : d;
}

const MESSAGES: { kind: WhatsAppKind; title: string; hint: string }[] = [
  { kind: 'BC_REMINDER', title: 'BC reminder', hint: 'Your BC is tomorrow' },
  { kind: 'BC_DAY', title: 'BC day', hint: 'Today is the BC date' },
  { kind: 'WINNER', title: 'Winner announcement', hint: 'Uses the winner chosen for this month' },
  { kind: 'PENDING_PAYMENT', title: 'Pending payment', hint: 'Pay your pending amount, with BC name and month' },
];

/**
 * Phone number with Call and WhatsApp buttons. When the row belongs to a payment (paymentId), the WhatsApp button opens a
 * menu of ready-made messages; the chosen message is written into WhatsApp, ready to send from the admin's own number.
 */
export default function PhoneActions({ phone, paymentId, paid }: { phone: string | null | undefined; paymentId?: number; paid?: boolean }) {
  const notify = useNotify();
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  const [busy, setBusy] = useState(false);

  if (!phone || digits(phone).length < 10) {
    return <Typography variant="body2" color="text.secondary">{phone || '—'}</Typography>;
  }
  const d = digits(phone);

  const send = async (kind: WhatsAppKind) => {
    setAnchor(null);
    // Open the tab right now (a click is required for pop-ups); the address is filled in once the text is ready.
    const tab = window.open('', '_blank');
    setBusy(true);
    try {
      const { text } = await composeWhatsApp(paymentId as number, kind);
      const url = `https://wa.me/91${d}?text=${encodeURIComponent(text)}`;
      if (tab) tab.location.href = url; else window.open(url, '_blank');
      try {
        await navigator.clipboard.writeText(text);
        notify.success('WhatsApp opened. The message is also copied, in case you need to paste it.');
      } catch {
        // copying is only a backup
      }
    } catch (e) {
      tab?.close();
      notify.error(e);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Stack direction="row" alignItems="center" spacing={0.5} sx={{ whiteSpace: 'nowrap' }}>
      <Typography variant="body2">{d}</Typography>
      <Tooltip title="Call">
        <IconButton size="small" color="primary" component="a" href={`tel:+91${d}`} aria-label={`Call ${d}`} onClick={(e) => e.stopPropagation()}>
          <Call fontSize="small" />
        </IconButton>
      </Tooltip>
      {paymentId == null ? (
        <Tooltip title="WhatsApp">
          <IconButton size="small" color="success" component="a" href={`https://wa.me/91${d}`} target="_blank" rel="noopener noreferrer" aria-label={`WhatsApp ${d}`} onClick={(e) => e.stopPropagation()}>
            <WhatsApp fontSize="small" />
          </IconButton>
        </Tooltip>
      ) : (
        <>
          <Tooltip title="WhatsApp: choose a message">
            <span>
              <IconButton size="small" color="success" disabled={busy} aria-label={`WhatsApp ${d}`} onClick={(e) => { e.stopPropagation(); setAnchor(e.currentTarget); }}>
                <WhatsApp fontSize="small" />
              </IconButton>
            </span>
          </Tooltip>
          <Menu anchorEl={anchor} open={!!anchor} onClose={() => setAnchor(null)} onClick={(e) => e.stopPropagation()}>
            {MESSAGES.map((m) => (
              <MenuItem key={m.kind} disabled={m.kind === 'PENDING_PAYMENT' && paid} onClick={() => void send(m.kind)}>
                <ListItemText primary={m.title} secondary={m.kind === 'PENDING_PAYMENT' && paid ? 'Already paid' : m.hint} />
              </MenuItem>
            ))}
            <MenuItem onClick={() => { setAnchor(null); window.open(`https://wa.me/91${d}`, '_blank', 'noopener'); }}>
              <ListItemText primary="Open chat only" secondary="No message" />
            </MenuItem>
          </Menu>
        </>
      )}
    </Stack>
  );
}
