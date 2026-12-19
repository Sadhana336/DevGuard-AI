
import { useEffect, useState } from 'react';
import {
  Activity, Bell, ChevronDown, CircleHelp, Command, FolderKanban,
  LayoutDashboard, LogOut, Menu, Moon, Plus, ShieldCheck, Sun, X
} from 'lucide-react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { useWorkspace } from '../workspace/WorkspaceContext';

const navigation = [
  { label: 'Overview', path: '/', icon: LayoutDashboard, end: true },
  { label: 'Projects', path: '/projects', icon: FolderKanban },
  { label: 'Monitors', path: '/monitors', icon: Activity },
];

function currentTitle(path: string) {
  if (path === '/help') return 'Help & Quick Guide';
  if (path.startsWith('/analytics')) return 'Analytics';
  if (path.startsWith('/monitors/')) return 'Monitor details';
  return navigation.find((item) => item.path === path)?.label ?? 'Workspace';
}

export function AppShell() {
  const { user, signOut } = useAuth();
  const { projects, selectedProject, selectProject, loading } = useWorkspace();

  const [mobileOpen, setMobileOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);
  const [theme, setTheme] = useState<'light' | 'dark'>(() => {
    return localStorage.getItem('devguard-theme') === 'dark' ? 'dark' : 'light';
  });

  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    localStorage.setItem('devguard-theme', theme);
  }, [theme]);

  const toggleTheme = () => {
    setTheme((current) => current === 'light' ? 'dark' : 'light');
  };

  const logout = async () => {
    setLoggingOut(true);
    try {
      await signOut();
      navigate('/login', { replace: true });
    } catch {
      setLoggingOut(false);
    }
  };

  const sidebar = <>
    <Link to="/" className="brand" onClick={() => setMobileOpen(false)}>
      <span className="brand-mark"><ShieldCheck size={21} strokeWidth={2.3} /></span>
      <span><strong>devguard</strong><small>API OBSERVABILITY</small></span>
    </Link>

    <div className="workspace-label">WORKSPACE</div>

    <label className="project-switcher">
      <span className="project-avatar">{selectedProject?.name.slice(0, 1).toUpperCase() ?? 'D'}</span>
      <select
        aria-label="Select project"
        value={selectedProject?.id ?? ''}
        onChange={(event) => selectProject(event.target.value)}
        disabled={!projects.length}
      >
        {!projects.length && <option value="">{loading ? 'Loading projects…' : 'No projects yet'}</option>}
        {projects.map((project) => (
          <option value={project.id} key={project.id}>{project.name}</option>
        ))}
      </select>
      <ChevronDown size={15} />
    </label>

    {!projects.length && (
      <Link to="/projects" className="sidebar-create" onClick={() => setMobileOpen(false)}>
        <Plus size={15} /> Create a project
      </Link>
    )}

    <div className="workspace-label nav-label">MONITORING</div>

    <nav className="main-nav" aria-label="Primary navigation">
      {navigation.map(({ label, path, icon: Icon, end }) => (
        <NavLink
          key={path}
          to={path}
          end={end}
          className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          onClick={() => setMobileOpen(false)}
        >
          <Icon size={18} strokeWidth={1.8} />
          <span>{label}</span>
          {label === 'Monitors' && <span className="nav-dot" />}
        </NavLink>
      ))}

      {selectedProject && (
        <NavLink to="/monitors" className="nav-link nav-sub" onClick={() => setMobileOpen(false)}>
          <span className="nav-line" />Monitor list
        </NavLink>
      )}
    </nav>

    <div className="sidebar-bottom">
      <Link
        to="/help"
        className="sidebar-tip"
        onClick={() => setMobileOpen(false)}
        style={{ textDecoration: 'none', color: 'inherit', cursor: 'pointer' }}
      >
        <div className="tip-icon"><CircleHelp size={17} /></div>
        <div>
          <strong>Need a hand?</strong>
          <span>Learn how to monitor your APIs.</span>
        </div>
      </Link>

      <div className="sidebar-footer">
        <span className="version-pill"><Command size={12} /> DevGuard AI</span>
        <span>v0.6</span>
      </div>
    </div>
  </>;

  return (
    <div className="app-frame">
      <aside className="sidebar">{sidebar}</aside>

      {mobileOpen && (
        <div className="mobile-overlay" onClick={() => setMobileOpen(false)}>
          <aside className="sidebar mobile-sidebar" onClick={(event) => event.stopPropagation()}>
            {sidebar}
          </aside>
        </div>
      )}

      <div className="main-column">
        <header className="topbar">
          <button
            className="mobile-menu icon-button"
            aria-label={mobileOpen ? 'Close menu' : 'Open menu'}
            onClick={() => setMobileOpen(!mobileOpen)}
          >
            {mobileOpen ? <X size={20} /> : <Menu size={20} />}
          </button>

          <div className="breadcrumbs">
            <span>Workspace</span>
            <span className="crumb-slash">/</span>
            <strong>{currentTitle(location.pathname)}</strong>
          </div>

          <div className="topbar-right">
            <span className="system-pill"><span /> Systems operational</span>

            <button
              className="icon-button theme-button"
              onClick={toggleTheme}
              aria-label={`Switch to ${theme === 'light' ? 'dark' : 'light'} theme`}
              title={`Switch to ${theme === 'light' ? 'dark' : 'light'} theme`}
            >
              {theme === 'light' ? <Moon size={18} /> : <Sun size={18} />}
            </button>

            <button className="icon-button notification-button" aria-label="Notifications">
              <Bell size={18} /><i />
            </button>

            <div className="user-menu">
              <span className="user-avatar">{user?.name.slice(0, 1).toUpperCase()}</span>
              <div className="user-meta">
                <strong>{user?.name}</strong>
                <span>{user?.email}</span>
              </div>
              <button
                className="logout-button"
                onClick={() => void logout()}
                disabled={loggingOut}
                aria-label="Sign out"
              >
                <LogOut size={16} />
              </button>
            </div>
          </div>
        </header>

        <main className="page-content"><Outlet /></main>

        <footer className="app-footer">
          <span>DevGuard AI</span>
          <span>API health, at a glance.</span>
        </footer>
      </div>
    </div>
  );
}
