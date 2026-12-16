import { Box, CircularProgress } from '@mui/material';
import { ReactNode } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import AppLayout from './components/AppLayout';
import AccountPage from './pages/AccountPage';
import AdminsPage from './pages/AdminsPage';
import AuditPage from './pages/AuditPage';
import BackupPage from './pages/BackupPage';
import CollectionPage from './pages/CollectionPage';
import DashboardPage from './pages/DashboardPage';
import GroupDetailPage from './pages/GroupDetailPage';
import GroupsPage from './pages/GroupsPage';
import LoginPage from './pages/LoginPage';
import MessagesPage from './pages/MessagesPage';
import OfficeAccountPage from './pages/OfficeAccountPage';
import NotificationsPage from './pages/NotificationsPage';
import PendingPage from './pages/PendingPage';
import ReportsPage from './pages/ReportsPage';
import SettingsPage from './pages/SettingsPage';

function Protected({ children, superOnly }: { children: ReactNode; superOnly?: boolean }) {
  const { me, loading, isSuper } = useAuth();
  if (loading) {
    return <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}><CircularProgress /></Box>;
  }
  if (!me) return <Navigate to="/login" replace />;
  if (me.mustChangePassword) {
    return <Navigate to="/account" replace />;
  }
  if (superOnly && !isSuper) return <Navigate to="/" replace />;
  return <>{children}</>;
}

function Shell() {
  const { me, loading } = useAuth();
  if (loading) {
    return <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}><CircularProgress /></Box>;
  }
  if (!me) return <Navigate to="/login" replace />;
  return <AppLayout />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<Shell />}>
        <Route path="/account" element={<AccountPage />} />
        <Route path="/" element={<Protected><DashboardPage /></Protected>} />
        <Route path="/groups" element={<Protected><GroupsPage /></Protected>} />
        <Route path="/groups/:id" element={<Protected><GroupDetailPage /></Protected>} />
        <Route path="/collections/:id" element={<Protected><CollectionPage /></Protected>} />
        <Route path="/pending" element={<Protected><PendingPage /></Protected>} />
        <Route path="/messages" element={<Protected><MessagesPage /></Protected>} />
        <Route path="/office" element={<Protected><OfficeAccountPage /></Protected>} />
        <Route path="/notifications" element={<Protected><NotificationsPage /></Protected>} />
        <Route path="/reports" element={<Protected><ReportsPage /></Protected>} />
        <Route path="/settings" element={<Protected><SettingsPage /></Protected>} />
        <Route path="/admins" element={<Protected superOnly><AdminsPage /></Protected>} />
        <Route path="/backup" element={<Protected superOnly><BackupPage /></Protected>} />
        <Route path="/audit" element={<Protected superOnly><AuditPage /></Protected>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
