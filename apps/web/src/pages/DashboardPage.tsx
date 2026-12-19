
import { useEffect, useState } from 'react';
import { Activity, AlertTriangle, ArrowUpRight, Clock3, Plus, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { useWorkspace } from '../workspace/WorkspaceContext';
import type { Monitor, MonitorStats } from '../types';
import { InlineError, Loading, PageHeading, EmptyState } from '../components/Feedback';

interface MonitorSummary {
  monitor: Monitor;
  stats: MonitorStats | null;
}

export function DashboardPage() {
  const { selectedProject, loading: projectsLoading } = useWorkspace();
  const [items, setItems] = useState<MonitorSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;

    async function loadDashboard() {
      if (!selectedProject) {
        setItems([]);
        return;
      }

      setLoading(true);
      setError('');

      try {
        const monitors = await api.monitors(selectedProject.id);

        const summaries = await Promise.all(
          monitors.map(async (monitor) => {
            try {
              const stats = await api.stats(selectedProject.id, monitor.id);
              return { monitor, stats };
            } catch {
              return { monitor, stats: null };
            }
          }),
        );

        if (active) setItems(summaries);
      } catch (err) {
        if (active) {
          setError(err instanceof Error ? err.message : 'Unable to load dashboard.');
        }
      } finally {
        if (active) setLoading(false);
      }
    }

    void loadDashboard();

    return () => {
      active = false;
    };
  }, [selectedProject]);

  const total = items.length;
  const activeMonitors = items.filter((item) => item.monitor.enabled).length;
  const failedMonitors = items.filter(
    (item) => item.monitor.enabled && item.stats && item.stats.uptimePercent < 100,
  ).length;

  const averageUptime = items.filter((item) => item.stats && item.stats.checks > 0);
  const uptime = averageUptime.length
    ? averageUptime.reduce(
        (sum, item) => sum + (item.stats?.uptimePercent ?? 0),
        0,
      ) / averageUptime.length
    : null;

  if (projectsLoading) return <Loading label="Loading workspace..." />;

  if (!selectedProject) {
    return (
      <div className="page-content">
        <PageHeading title="Dashboard" detail="Your API monitoring overview." />
        <EmptyState
          title="No project yet"
          detail="Create your first project to start monitoring APIs."
        />
        <Link to="/projects" className="btn btn-primary">
          Create project
        </Link>
      </div>
    );
  }

  return (
    <div className="page-content">
      <PageHeading
        title="System overview"
        detail={`Monitoring overview for ${selectedProject.name}.`}
      />

      <div className="stat-grid">
        <div className="stat-card">
          <Activity size={20} color="#526174" />
          <div className="stat-value">{total}</div>
          <div className="stat-label">Total monitors</div>
        </div>

        <div className="stat-card">
          <ShieldCheck size={20} color="#16845B" />
          <div className="stat-value">{activeMonitors}</div>
          <div className="stat-label">Enabled monitors</div>
        </div>

        <div className="stat-card">
          <AlertTriangle size={20} color="#D9364F" />
          <div className="stat-value">{failedMonitors}</div>
          <div className="stat-label">Monitors with failures</div>
        </div>

        <div className="stat-card">
          <Clock3 size={20} color="#C17B22" />
          <div className="stat-value">
            {uptime === null ? '—' : `${uptime.toFixed(2)}%`}
          </div>
          <div className="stat-label">Average recorded uptime</div>
        </div>
      </div>

      {error && <InlineError message={error} />}

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
          <div>
            <h2>Monitored APIs</h2>
            <p style={{ color: '#697586', fontSize: 13 }}>
              Current monitoring status for this project.
            </p>
          </div>

          <Link to="/monitors" className="btn btn-primary">
            <Plus size={16} style={{ verticalAlign: 'middle', marginRight: 5 }} />
            Add monitor
          </Link>
        </div>

        {loading ? (
          <Loading label="Loading monitors..." />
        ) : items.length === 0 ? (
          <EmptyState
            title="No monitors configured"
            detail="Add an API endpoint to begin tracking availability and performance."
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Monitor</th>
                  <th>Method</th>
                  <th>Status</th>
                  <th>Uptime</th>
                  <th>Avg. latency</th>
                  <th></th>
                </tr>
              </thead>

              <tbody>
                {items.map(({ monitor, stats }) => (
                  <tr key={monitor.id}>
                    <td>
                      <strong>{monitor.name}</strong>
                      <div style={{ color: '#98A2B3', fontSize: 11, marginTop: 4 }}>
                        {monitor.url}
                      </div>
                    </td>

                    <td>{monitor.method}</td>

                    <td>
                      <span
                        className={`status ${
                          !monitor.enabled
                            ? 'status-warning'
                            : stats && stats.checks > 0 && stats.uptimePercent < 100
                              ? 'status-danger'
                              : 'status-success'
                        }`}
                      >
                        {!monitor.enabled
                          ? 'Disabled'
                          : stats && stats.checks > 0 && stats.uptimePercent < 100
                            ? 'Issues detected'
                            : 'Enabled'}
                      </span>
                    </td>

                    <td>
                      {stats && stats.checks > 0
                        ? `${stats.uptimePercent.toFixed(2)}%`
                        : 'No data'}
                    </td>

                    <td>
                      {stats && stats.checks > 0
                        ? `${stats.averageLatencyMillis.toFixed(0)} ms`
                        : '—'}
                    </td>

                    <td>
                      <Link
                        to={`/monitors/${monitor.id}`}
                        aria-label={`View ${monitor.name}`}
                      >
                        <ArrowUpRight size={18} />
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
