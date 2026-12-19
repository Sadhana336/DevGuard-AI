
import { useCallback, useEffect, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Activity, ArrowLeft, Play, RefreshCw, ShieldCheck, Clock3 } from 'lucide-react';
import { api } from '../api/client';
import { useWorkspace } from '../workspace/WorkspaceContext';
import type { Monitor, MonitorCheck, MonitorStats } from '../types';
import { InlineError, Loading, PageHeading, EmptyState } from '../components/Feedback';

export function MonitorDetailPage() {
  const { monitorId } = useParams<{ monitorId: string }>();
  const { selectedProject } = useWorkspace();

  const [monitor, setMonitor] = useState<Monitor | null>(null);
  const [checks, setChecks] = useState<MonitorCheck[]>([]);
  const [stats, setStats] = useState<MonitorStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [checking, setChecking] = useState(false);
  const [error, setError] = useState('');

  const loadDetails = useCallback(async () => {
    if (!selectedProject || !monitorId) {
      setLoading(false);
      return;
    }

    setLoading(true);
    setError('');

    try {
      const [monitorData, checkData, statsData] = await Promise.all([
        api.monitor(selectedProject.id, monitorId),
        api.checks(selectedProject.id, monitorId),
        api.stats(selectedProject.id, monitorId),
      ]);

      setMonitor(monitorData);
      setChecks(checkData);
      setStats(statsData);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load monitor details.');
    } finally {
      setLoading(false);
    }
  }, [selectedProject, monitorId]);

  useEffect(() => {
    void loadDetails();
  }, [loadDetails]);

  async function handleRunCheck() {
    if (!selectedProject || !monitorId) return;

    setChecking(true);
    setError('');

    try {
      await api.runCheck(selectedProject.id, monitorId);
      await loadDetails();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Health check failed.');
    } finally {
      setChecking(false);
    }
  }

  if (loading) {
    return <div className="page-content"><Loading label="Loading monitor details..." /></div>;
  }

  if (error && !monitor) {
    return (
      <div className="page-content">
        <InlineError message={error} />
        <Link to="/monitors" className="btn btn-secondary">Back to monitors</Link>
      </div>
    );
  }

  if (!monitor) {
    return (
      <div className="page-content">
        <EmptyState title="Monitor not found" detail="This monitor may have been deleted or is unavailable." />
        <Link to="/monitors" className="btn btn-secondary">Back to monitors</Link>
      </div>
    );
  }

  return (
    <div className="page-content">
      <Link to="/monitors" className="back-link">
        <ArrowLeft size={16} /> Back to monitors
      </Link>

      <PageHeading title={monitor.name} detail={monitor.url} />

      {error && <InlineError message={error} />}

      <div className="detail-toolbar">
        <span className={`status ${monitor.enabled ? 'status-success' : 'status-warning'}`}>
          {monitor.enabled ? 'Monitoring enabled' : 'Monitoring disabled'}
        </span>

        <button
          className="btn btn-primary"
          onClick={() => void handleRunCheck()}
          disabled={checking || !monitor.enabled}
        >
          {checking ? <RefreshCw size={16} /> : <Play size={16} />}
          {checking ? 'Checking...' : 'Run health check'}
        </button>
      </div>

      <div className="stat-grid">
        <div className="stat-card">
          <ShieldCheck size={20} color="#16845B" />
          <div className="stat-value">
            {stats && stats.checks > 0 ? `${stats.uptimePercent.toFixed(2)}%` : '—'}
          </div>
          <div className="stat-label">Recorded uptime</div>
        </div>

        <div className="stat-card">
          <Activity size={20} color="#D9364F" />
          <div className="stat-value">
            {stats && stats.checks > 0 ? `${stats.averageLatencyMillis.toFixed(0)} ms` : '—'}
          </div>
          <div className="stat-label">Average latency</div>
        </div>

        <div className="stat-card">
          <Clock3 size={20} color="#C17B22" />
          <div className="stat-value">
            {stats && stats.checks > 0 ? `${stats.p95LatencyMillis.toFixed(0)} ms` : '—'}
          </div>
          <div className="stat-label">P95 latency</div>
        </div>

        <div className="stat-card">
          <Activity size={20} color="#526174" />
          <div className="stat-value">{stats?.checks ?? 0}</div>
          <div className="stat-label">Total checks</div>
        </div>
      </div>

      <div className="detail-grid">
        <section className="card">
          <h2>Monitor configuration</h2>

          <div className="detail-list">
            <div><span>HTTP method</span><strong>{monitor.method}</strong></div>
            <div><span>Check interval</span><strong>{monitor.intervalSeconds} seconds</strong></div>
            <div><span>Timeout</span><strong>{monitor.timeoutMillis} ms</strong></div>
            <div>
              <span>SSL certificate expiry</span>
              <strong>
                {monitor.sslExpiresAt
                  ? new Date(monitor.sslExpiresAt).toLocaleString()
                  : 'Not available'}
              </strong>
            </div>
            <div>
              <span>Created</span>
              <strong>{new Date(monitor.createdAt).toLocaleString()}</strong>
            </div>
            <div>
              <span>Last check</span>
              <strong>
                {stats?.latestCheckAt
                  ? new Date(stats.latestCheckAt).toLocaleString()
                  : 'No checks yet'}
              </strong>
            </div>
          </div>

          <Link to={`/analytics/${monitor.id}`} className="btn btn-primary analytics-link">
            View analytics
          </Link>
        </section>

        <section className="card">
          <h2>Check history</h2>
          <p className="detail-description">
            Recent health-check results for this API endpoint.
          </p>

          {checks.length === 0 ? (
            <EmptyState
              title="No check history"
              detail="Run a health check to create your first result."
            />
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Result</th>
                    <th>HTTP status</th>
                    <th>Latency</th>
                    <th>Time</th>
                  </tr>
                </thead>
                <tbody>
                  {checks.map((check) => (
                    <tr key={check.id}>
                      <td>
                        <span className={`status ${check.successful ? 'status-success' : 'status-danger'}`}>
                          {check.successful ? 'Success' : 'Failed'}
                        </span>
                      </td>
                      <td>{check.httpStatus ?? '—'}</td>
                      <td>{check.responseTimeMillis} ms</td>
                      <td>{new Date(check.checkedAt).toLocaleString()}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>

      {checks.some((check) => check.errorDetails) && (
        <section className="card detail-errors">
          <h2>Recent error details</h2>
          {checks.filter((check) => check.errorDetails).slice(0, 5).map((check) => (
            <div className="error-entry" key={check.id}>
              <strong>{new Date(check.checkedAt).toLocaleString()}</strong>
              <p>{check.errorDetails}</p>
            </div>
          ))}
        </section>
      )}
    </div>
  );
}
