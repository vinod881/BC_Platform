import { alpha, Theme, useTheme } from '@mui/material/styles';
import { Alert, Box, Button, Card, CardContent, Chip, CircularProgress, Dialog, DialogActions, DialogContent, DialogContentText, DialogTitle, Skeleton, Snackbar, Stack, Typography } from '@mui/material';
import { createContext, ReactNode, useCallback, useContext, useEffect, useState } from 'react';
import { errorMessage } from '../api/client';

export function useDebounced<T>(value: T, ms = 350): T {
  const [v, setV] = useState(value);
  useEffect(() => {
    const t = setTimeout(() => setV(value), ms);
    return () => clearTimeout(t);
  }, [value, ms]);
  return v;
}

interface Notify {
  success: (m: string) => void;
  error: (e: unknown) => void;
}
const NotifyCtx = createContext<Notify>({ success: () => undefined, error: () => undefined });
export const useNotify = () => useContext(NotifyCtx);

export function NotifyProvider({ children }: { children: ReactNode }) {
  const [msg, setMsg] = useState<{ text: string; severity: 'success' | 'error' } | null>(null);
  const success = useCallback((text: string) => setMsg({ text, severity: 'success' }), []);
  const error = useCallback((e: unknown) => setMsg({ text: errorMessage(e), severity: 'error' }), []);
  return (
    <NotifyCtx.Provider value={{ success, error }}>
      {children}
      <Snackbar open={!!msg} autoHideDuration={5000} onClose={() => setMsg(null)} anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>
        {msg ? (
          <Alert severity={msg.severity} variant="filled" onClose={() => setMsg(null)}>
            {msg.text}
          </Alert>
        ) : undefined}
      </Snackbar>
    </NotifyCtx.Provider>
  );
}

export function PageHeader({ title, subtitle, actions }: { title: string; subtitle?: string; actions?: ReactNode }) {
  return (
    <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="space-between" alignItems={{ sm: 'center' }} spacing={2} sx={{ mb: 3 }}>
      <Box>
        <Typography variant="h5">{title}</Typography>
        {subtitle && (
          <Typography variant="body2" color="text.secondary">
            {subtitle}
          </Typography>
        )}
      </Box>
      {actions && <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>{actions}</Stack>}
    </Stack>
  );
}

function tint(theme: Theme, color?: string): string | undefined {
  try {
    const [group, shade] = (color ?? 'primary.main').split('.');
    const palette = theme.palette as unknown as Record<string, Record<string, string>>;
    const resolved = shade && palette[group] ? palette[group][shade] : color;
    return resolved ? alpha(resolved, theme.palette.mode === 'light' ? 0.09 : 0.16) : undefined;
  } catch {
    return undefined;
  }
}

export function StatCard({ label, value, hint, color }: { label: string; value: ReactNode; hint?: string; color?: string }) {
  const theme = useTheme();
  const bg = tint(theme, color);
  return (
    <Card sx={{ height: '100%', borderLeft: 5, borderLeftColor: color ?? 'primary.main', ...(bg ? { backgroundImage: `linear-gradient(${bg}, ${bg})` } : {}) }}>
      <CardContent>
        <Typography variant="overline" color="text.primary" sx={{ fontWeight: 700 }}>
          {label}
        </Typography>
        <Typography variant="h5" sx={{ mt: 0.5, fontWeight: 800, color: color ?? 'primary.main' }}>
          {value}
        </Typography>
        {hint && (
          <Typography variant="caption" color="text.secondary">
            {hint}
          </Typography>
        )}
      </CardContent>
    </Card>
  );
}

/** Shows a loading skeleton, an error with retry, or the content. */
export function QueryState({ isLoading, error, refetch, children }: { isLoading: boolean; error: unknown; refetch?: () => void; children: ReactNode }) {
  if (isLoading) {
    return (
      <Stack spacing={1} aria-busy="true">
        <Skeleton variant="rounded" height={48} />
        <Skeleton variant="rounded" height={48} />
        <Skeleton variant="rounded" height={48} />
      </Stack>
    );
  }
  if (error) {
    return (
      <Alert severity="error" action={refetch && <Button color="inherit" size="small" onClick={refetch}>Retry</Button>}>
        {errorMessage(error)}
      </Alert>
    );
  }
  return <>{children}</>;
}

export function ConfirmDialog({ open, title, message, confirmLabel = 'Confirm', danger, busy, onClose, onConfirm }: {
  open: boolean;
  title: string;
  message: ReactNode;
  confirmLabel?: string;
  danger?: boolean;
  busy?: boolean;
  onClose: () => void;
  onConfirm: () => void;
}) {
  return (
    <Dialog open={open} onClose={busy ? undefined : onClose} maxWidth="xs" fullWidth>
      <DialogTitle>{title}</DialogTitle>
      <DialogContent>
        <DialogContentText component="div">{message}</DialogContentText>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={busy}>Cancel</Button>
        <Button variant="contained" color={danger ? 'error' : 'primary'} onClick={onConfirm} disabled={busy} startIcon={busy ? <CircularProgress size={16} /> : undefined}>
          {confirmLabel}
        </Button>
      </DialogActions>
    </Dialog>
  );
}

const colors: Record<string, 'success' | 'warning' | 'error' | 'default' | 'info'> = {
  ACTIVE: 'success', PAID: 'success', SENT: 'success', OPEN: 'info',
  PENDING: 'warning', CLOSED: 'default', ARCHIVED: 'default', INACTIVE: 'default', DISMISSED: 'default',
  LOCKED: 'default', OVERDUE: 'error',
  QUEUED: 'warning', SENDING: 'info', DELIVERED: 'success', FAILED: 'error',
  SCHEDULED: 'info', PROCESSING: 'info', DONE: 'success', CANCELLED: 'default',
};

export function StatusChip({ value, label }: { value: string; label?: string }) {
  return <Chip size="small" color={colors[value] ?? 'default'} variant={colors[value] === 'default' || !colors[value] ? 'outlined' : 'filled'} label={label ?? value.charAt(0) + value.slice(1).toLowerCase()} />;
}

export function Empty({ text }: { text: string }) {
  return (
    <Box sx={{ py: 6, textAlign: 'center' }}>
      <Typography color="text.secondary">{text}</Typography>
    </Box>
  );
}
