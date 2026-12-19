import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import { Loading } from './components/Feedback';
import { WorkspaceProvider } from './workspace/WorkspaceContext';
import { AppShell } from './components/AppShell';
import { AnalyticsPage } from './pages/AnalyticsPage';
import { AuthPage } from './pages/AuthPage';
import { DashboardPage } from './pages/DashboardPage';
import { MonitorDetailPage } from './pages/MonitorDetailPage';
import { MonitorsPage } from './pages/MonitorsPage';
import { ProjectsPage } from './pages/ProjectsPage';
import { HelpPage } from './pages/HelpPage';
export function App() {
  const { user, loading } = useAuth();
  if (loading) return <div className="auth-loading"><Loading label="Restoring your session" /></div>;
  if (!user) return <Routes>
    <Route path="/register" element={<AuthPage mode="register" />} />
    <Route path="*" element={<AuthPage mode="login" />} />
  </Routes>;

  return <WorkspaceProvider><Routes>
    <Route element={<AppShell />}>
      <Route path="/" element={<DashboardPage />} />
      <Route path="/projects" element={<ProjectsPage />} />
      <Route path="/monitors" element={<MonitorsPage />} />
      <Route path="/monitors/:monitorId" element={<MonitorDetailPage />} />
      <Route path="/analytics/:monitorId" element={<AnalyticsPage />} />
      <Route path="*" element={<Navigate to="/" replace />} />
      <Route path="/help" element={<HelpPage />} />
    </Route>
  </Routes></WorkspaceProvider>;
}
