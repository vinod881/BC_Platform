import { alpha } from '@mui/material/styles';
import { useEffect, useRef } from 'react';
import { AppBar, Avatar, Badge, Box, Divider, Drawer, IconButton, List, ListItemButton, ListItemIcon, ListItemText, ListSubheader, Menu, MenuItem, Toolbar, Tooltip, Typography, useMediaQuery, useTheme } from '@mui/material';
import AdminPanelSettings from '@mui/icons-material/AdminPanelSettings';
import Dashboard from '@mui/icons-material/Dashboard';
import DarkMode from '@mui/icons-material/DarkMode';
import Groups from '@mui/icons-material/Groups';
import History from '@mui/icons-material/History';
import LightMode from '@mui/icons-material/LightMode';
import MenuIcon from '@mui/icons-material/Menu';
import Forum from '@mui/icons-material/Forum';
import AccountBalance from '@mui/icons-material/AccountBalance';
import Notifications from '@mui/icons-material/Notifications';
import PendingActions from '@mui/icons-material/PendingActions';
import Assessment from '@mui/icons-material/Assessment';
import Settings from '@mui/icons-material/Settings';
import Backup from '@mui/icons-material/Backup';
import { useQuery } from '@tanstack/react-query';
import { ReactNode, useState } from 'react';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { useColorMode } from '../theme';

const WIDTH = 252;

interface NavItem {
  to: string;
  label: string;
  icon: ReactNode;
  superOnly?: boolean;
}

const main: NavItem[] = [
  { to: '/', label: 'Dashboard', icon: <Dashboard /> },
  { to: '/groups', label: 'BC Groups', icon: <Groups /> },
  { to: '/pending', label: 'Pending payments', icon: <PendingActions /> },
  { to: '/notifications', label: 'Reminders', icon: <Notifications /> },
  { to: '/messages', label: 'Messages', icon: <Forum /> },
  { to: '/office', label: 'Office Account', icon: <AccountBalance /> },
  { to: '/reports', label: 'Reports', icon: <Assessment /> },
];
const admin: NavItem[] = [
  { to: '/admins', label: 'Admins', icon: <AdminPanelSettings />, superOnly: true },
  { to: '/settings', label: 'Settings', icon: <Settings /> },
  { to: '/backup', label: 'Backup', icon: <Backup />, superOnly: true },
  { to: '/audit', label: 'Audit logs', icon: <History />, superOnly: true },
];

export default function AppLayout() {
  const theme = useTheme();
  const desktop = useMediaQuery(theme.breakpoints.up('md'));
  const [open, setOpen] = useState(false);
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  const { me, logout, isSuper } = useAuth();
  const { mode, toggle } = useColorMode();
  const navigate = useNavigate();
  const location = useLocation();

  const pending = useQuery({
    queryKey: ['notifications', 'pending-count'],
    queryFn: async () => (await api.get<{ count: number }>('/notifications/pending-count')).data.count,
    refetchInterval: 60_000,
  });

  const active = (to: string) => (to === '/' ? location.pathname === '/' : location.pathname.startsWith(to));
  const item = (n: NavItem) =>
    n.superOnly && !isSuper ? null : (
      <ListItemButton key={n.to} selected={active(n.to)} onClick={() => { navigate(n.to); setOpen(false); }} sx={{ borderRadius: 2, mx: 1, mb: 0.5 }}>
        <ListItemIcon sx={{ minWidth: 40 }}>{n.icon}</ListItemIcon>
        <ListItemText primary={n.label} />
      </ListItemButton>
    );

  const drawer = (
    <Box sx={{ pt: 1 }}>
      <Toolbar>
        <Typography variant="subtitle1" color="primary" sx={{ fontWeight: 800, lineHeight: 1.2 }}>SRI KETAKI SANGAMESHWAR ENTERPRISES</Typography>
      </Toolbar>
      <List subheader={<ListSubheader sx={{ bgcolor: 'transparent' }}>Work</ListSubheader>}>{main.map(item)}</List>
      <Divider sx={{ my: 1 }} />
      <List subheader={<ListSubheader sx={{ bgcolor: 'transparent' }}>Administration</ListSubheader>}>{admin.map(item)}</List>
    </Box>
  );

  // Top bar: see-through, slides out of the way when scrolling down and comes back when scrolling up.
  const [barHidden, setBarHidden] = useState(false);
  const [atTop, setAtTop] = useState(true);
  const lastY = useRef(0);
  useEffect(() => {
    const onScroll = () => {
      const y = window.scrollY;
      setAtTop(y < 8);
      if (y > lastY.current + 6 && y > 80) setBarHidden(true);
      else if (y < lastY.current - 6) setBarHidden(false);
      lastY.current = y;
    };
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh' }}>
      <AppBar position="fixed" color="inherit" elevation={0} sx={{
        zIndex: (t) => t.zIndex.drawer + 1,
        bgcolor: atTop ? 'transparent' : (t) => alpha(t.palette.background.paper, 0.6),
        backdropFilter: atTop ? 'none' : 'blur(12px)',
        borderBottom: atTop ? 0 : 1, borderColor: 'divider',
        transform: barHidden ? 'translateY(-110%)' : 'translateY(0)',
        transition: 'transform 0.3s ease, background-color 0.3s ease',
      }}>
        <Toolbar>
          {!desktop && (
            <IconButton edge="start" onClick={() => setOpen(true)} aria-label="Open menu" sx={{ mr: 1 }}>
              <MenuIcon />
            </IconButton>
          )}
          {!desktop && <Typography variant="subtitle2" color="primary" sx={{ fontWeight: 800, lineHeight: 1.2 }}>SRI KETAKI SANGAMESHWAR ENTERPRISES</Typography>}
          <Box sx={{ flex: 1 }} />
          <Tooltip title={mode === 'light' ? 'Dark mode' : 'Light mode'}>
            <IconButton onClick={toggle} aria-label="Toggle dark mode">{mode === 'light' ? <DarkMode /> : <LightMode />}</IconButton>
          </Tooltip>
          <Tooltip title="Reminders to send">
            <IconButton onClick={() => navigate('/notifications')} aria-label="Reminders">
              <Badge badgeContent={pending.data ?? 0} color="error" max={99}><Notifications /></Badge>
            </IconButton>
          </Tooltip>
          <IconButton onClick={(e) => setAnchor(e.currentTarget)} aria-label="Account menu" sx={{ ml: 1 }}>
            <Avatar sx={{ width: 34, height: 34, bgcolor: 'primary.main' }}>{(me?.fullName ?? '?').charAt(0).toUpperCase()}</Avatar>
          </IconButton>
          <Menu anchorEl={anchor} open={!!anchor} onClose={() => setAnchor(null)}>
            <MenuItem disabled>{me?.fullName} ({me?.role === 'SUPER_ADMIN' ? 'Super admin' : 'Admin'})</MenuItem>
            <MenuItem onClick={() => { setAnchor(null); navigate('/account'); }}>Change password</MenuItem>
            <MenuItem onClick={() => { setAnchor(null); void logout(); }}>Sign out</MenuItem>
          </Menu>
        </Toolbar>
      </AppBar>
      <Drawer
        variant={desktop ? 'permanent' : 'temporary'}
        open={desktop || open}
        onClose={() => setOpen(false)}
        ModalProps={{ keepMounted: true }}
        sx={{ width: WIDTH, flexShrink: 0, '& .MuiDrawer-paper': { width: WIDTH, boxSizing: 'border-box', borderRight: 1, borderColor: 'divider' } }}
      >
        {drawer}
      </Drawer>
      <Box component="main" sx={{ flex: 1, minWidth: 0, p: { xs: 2, md: 3 } }}>
        <Toolbar />
        <Outlet />
      </Box>
    </Box>
  );
}
