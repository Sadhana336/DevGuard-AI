
import { useCallback, useEffect, useState } from 'react';
import { Activity, Plus, Play, Trash2, ExternalLink } from 'lucide-react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { useWorkspace } from '../workspace/WorkspaceContext';
import type {
  Monitor,
  MonitorInput,
  MonitorMethod,
  MonitorAuthType,
  MonitorStats,
} from '../types';
import { InlineError, Loading, PageHeading, EmptyState } from '../components/Feedback';
import { Modal } from '../components/Modal';

const methods: MonitorMethod[] = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'];

const initialForm: MonitorInput = {
  name: '',
  url: '',
  method: 'GET',
  intervalSeconds: 60,
  timeoutMillis: 10000,
  headers: {},
  queryParameters: {},
  authType: 'NONE',
  jsonBody: null,
  enabled: true,
};

export function MonitorsPage() {
  const { selectedProject, loading: projectsLoading } = useWorkspace();

  const [monitors, setMonitors] = useState<Monitor[]>([]);
  const [stats, setStats] = useState<Record<string, MonitorStats | null>>({});
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [showModal, setShowModal] = useState(false);
  const [saving, setSaving] = useState(false);
  const [checkingId, setCheckingId] = useState('');
  const [togglingId, setTogglingId] = useState('');
  const [checkMessage, setCheckMessage] = useState('');
  const [form, setForm] = useState<MonitorInput>(initialForm);
  const [headersText, setHeadersText] = useState('{}');
  const [paramsText, setParamsText] = useState('{}');
  const [bodyText, setBodyText] = useState('');

  const loadMonitors = useCallback(async () => {
    if (!selectedProject) {
      setMonitors([]);
      setStats({});
      return;
    }

    setLoading(true);
    setError('');

    try {
      const result = await api.monitors(selectedProject.id);
      setMonitors(result);

      const entries = await Promise.all(
        result.map(async (monitor) => {
          try {
            const value = await api.stats(selectedProject.id, monitor.id);
            return [monitor.id, value] as const;
          } catch {
            return [monitor.id, null] as const;
          }
        }),
      );

      setStats(Object.fromEntries(entries));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load monitors.');
    } finally {
      setLoading(false);
    }
  }, [selectedProject]);

  useEffect(() => {
    void loadMonitors();
  }, [loadMonitors]);

  function updateField<K extends keyof MonitorInput>(
    key: K,
    value: MonitorInput[K],
  ) {
    setForm((previous) => ({ ...previous, [key]: value }));
  }

  function openCreate() {
    setForm({ ...initialForm });
    setHeadersText('{}');
    setParamsText('{}');
    setBodyText('');
    setError('');
    setShowModal(true);
  }

  async function handleCreate(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedProject) return;

    setSaving(true);
    setError('');

    try {
      const headers = JSON.parse(headersText);
      const queryParameters = JSON.parse(paramsText);
      const jsonBody = bodyText.trim() ? JSON.parse(bodyText) : null;

      if (!headers || Array.isArray(headers) || typeof headers !== 'object') {
        throw new Error('Headers must be a JSON object.');
      }

      if (!queryParameters || Array.isArray(queryParameters) || typeof queryParameters !== 'object') {
        throw new Error('Query parameters must be a JSON object.');
      }

      if (jsonBody !== null && (!jsonBody || Array.isArray(jsonBody) || typeof jsonBody !== 'object')) {
        throw new Error('Request body must be a JSON object.');
      }

      const input: MonitorInput = {
        ...form,
        name: form.name.trim(),
        url: form.url.trim(),
        headers: headers as Record<string, string>,
        queryParameters: queryParameters as Record<string, string>,
        jsonBody: jsonBody as Record<string, unknown> | null,
      };

      await api.createMonitor(selectedProject.id, input);
      setShowModal(false);
      await loadMonitors();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to create monitor. Check your JSON fields.');
    } finally {
      setSaving(false);
    }
  }

  async function handleToggle(monitor: Monitor, enabled: boolean) {
    if (!selectedProject) return;

    setTogglingId(monitor.id);
    setError('');

    try {
      const updated = await api.patchMonitor(
        selectedProject.id,
        monitor.id,
        { enabled },
      );

      setMonitors((previous) =>
        previous.map((item) =>
          item.id === monitor.id ? updated : item,
        ),
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to update monitor status.');
    } finally {
      setTogglingId('');
    }
  }

  async function handleCheck(monitor: Monitor) {
    if (!selectedProject || !monitor.enabled) return;

    setCheckingId(monitor.id);
    setCheckMessage('');
    setError('');

    try {
      const result = await api.runCheck(selectedProject.id, monitor.id);

      setCheckMessage(
        `${monitor.name}: ${result.successful ? 'Successful' : 'Failed'} — HTTP ${result.httpStatus ?? 'N/A'}, ${result.responseTimeMillis} ms`,
      );

      await loadMonitors();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to run health check.');
    } finally {
      setCheckingId('');
    }
  }

  async function handleDelete(monitor: Monitor) {
    if (!selectedProject) return;

    if (!window.confirm(`Delete monitor "${monitor.name}"? This cannot be undone.`)) return;

    setError('');

    try {
      await api.deleteMonitor(selectedProject.id, monitor.id);
      await loadMonitors();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to delete monitor.');
    }
  }

  if (projectsLoading) return <Loading label="Loading workspace..." />;

  if (!selectedProject) {
    return (
      <div className="page-content">
        <PageHeading title="Monitors" detail="Manage your API endpoints." />
        <EmptyState
          title="No project selected"
          detail="Create a project before adding monitors."
        />
        <Link to="/projects" className="btn btn-primary">
          Go to projects
        </Link>
      </div>
    );
  }

  return (
    <div className="page-content monitors-page">
      <PageHeading
        title="API Monitors"
        detail={`Track availability and performance for ${selectedProject.name}.`}
      />

      <div className="monitor-toolbar">
        <div className="monitor-count">
          <Activity size={19} />
          <strong>{monitors.length}</strong>
          <span>configured monitors</span>
        </div>

        <button className="btn btn-primary" onClick={openCreate}>
          <Plus size={16} /> Add monitor
        </button>
      </div>

      {error && <InlineError message={error} />}
      {checkMessage && <div className="monitor-result">{checkMessage}</div>}

      {loading ? (
        <Loading label="Loading API monitors..." />
      ) : monitors.length === 0 ? (
        <EmptyState
          title="No API monitors yet"
          detail="Add your first endpoint to start tracking uptime and latency."
        />
      ) : (
        <div className="monitor-grid">
          {monitors.map((monitor) => {
            const monitorStats = stats[monitor.id];

            return (
              <article className="card monitor-card" key={monitor.id}>
                <div className="monitor-card-heading">
                  <div className="monitor-title-group">
                    <span className="method-label">{monitor.method}</span>
                    <h3>{monitor.name}</h3>
                  </div>

                  <div className="monitor-status-control">
                    <span className={`status ${monitor.enabled ? 'status-success' : 'status-warning'}`}>
                      {monitor.enabled ? 'Enabled' : 'Disabled'}
                    </span>

                    <label className="monitor-toggle" title={monitor.enabled ? 'Disable monitor' : 'Enable monitor'}>
                      <input
                        type="checkbox"
                        checked={monitor.enabled}
                        disabled={togglingId === monitor.id}
                        onChange={(event) => void handleToggle(monitor, event.target.checked)}
                        aria-label={`${monitor.enabled ? 'Disable' : 'Enable'} ${monitor.name}`}
                      />
                      <span className="monitor-toggle-slider" />
                    </label>
                  </div>
                </div>

                <a
                  className="monitor-url"
                  href={monitor.url}
                  target="_blank"
                  rel="noreferrer"
                >
                  {monitor.url}
                  <ExternalLink size={13} />
                </a>

                <div className="monitor-metrics">
                  <div className="monitor-metric">
                    <span>Uptime</span>
                    <strong>
                      {monitorStats && monitorStats.checks > 0
                        ? `${monitorStats.uptimePercent.toFixed(2)}%`
                        : '—'}
                    </strong>
                  </div>

                  <div className="monitor-metric">
                    <span>Avg. latency</span>
                    <strong>
                      {monitorStats && monitorStats.checks > 0
                        ? `${monitorStats.averageLatencyMillis.toFixed(0)} ms`
                        : '—'}
                    </strong>
                  </div>

                  <div className="monitor-metric">
                    <span>Total checks</span>
                    <strong>{monitorStats?.checks ?? 0}</strong>
                  </div>
                </div>

                <div className="monitor-card-footer">
                  <button
                    className="btn btn-secondary"
                    disabled={checkingId === monitor.id || !monitor.enabled}
                    onClick={() => void handleCheck(monitor)}
                  >
                    <Play size={14} />
                    {checkingId === monitor.id ? 'Checking...' : 'Run check'}
                  </button>

                  <Link className="btn btn-secondary" to={`/monitors/${monitor.id}`}>
                    Details <ExternalLink size={14} />
                  </Link>

                  <button
                    className="btn btn-secondary monitor-delete"
                    aria-label={`Delete ${monitor.name}`}
                    onClick={() => void handleDelete(monitor)}
                  >
                    <Trash2 size={14} />
                  </button>
                </div>
              </article>
            );
          })}
        </div>
      )}

      {showModal && (
        <Modal title="Create API monitor" onClose={() => setShowModal(false)}>
          <form onSubmit={(event) => void handleCreate(event)} className="monitor-form">
            <div className="form-field">
              <label>Monitor name</label>
              <input
                value={form.name}
                onChange={(e) => updateField('name', e.target.value)}
                placeholder="Production API"
                required
                maxLength={100}
              />
            </div>

            <div className="form-field">
              <label>API URL</label>
              <input
                type="url"
                value={form.url}
                onChange={(e) => updateField('url', e.target.value)}
                placeholder="https://api.example.com/health"
                required
              />
            </div>

            <div className="form-grid">
              <div className="form-field">
                <label>HTTP method</label>
                <select
                  value={form.method}
                  onChange={(e) => updateField('method', e.target.value as MonitorMethod)}
                >
                  {methods.map((method) => <option key={method}>{method}</option>)}
                </select>
              </div>

              <div className="form-field">
                <label>Interval (seconds)</label>
                <input
                  type="number"
                  min="30"
                  max="86400"
                  value={form.intervalSeconds}
                  onChange={(e) => updateField('intervalSeconds', Number(e.target.value))}
                  required
                />
              </div>

              <div className="form-field">
                <label>Timeout (milliseconds)</label>
                <input
                  type="number"
                  min="1000"
                  max="60000"
                  value={form.timeoutMillis}
                  onChange={(e) => updateField('timeoutMillis', Number(e.target.value))}
                  required
                />
              </div>

              <div className="form-field">
                <label>Authentication</label>
                <select
                  value={form.authType}
                  onChange={(e) => updateField('authType', e.target.value as MonitorAuthType)}
                >
                  <option value="NONE">None</option>
                  <option value="BASIC">Basic authentication</option>
                  <option value="BEARER">Bearer token</option>
                </select>
              </div>
            </div>

            {form.authType === 'BASIC' && (
              <>
                <div className="form-field">
                  <label>Username</label>
                  <input
                    value={form.authUsername ?? ''}
                    onChange={(e) => updateField('authUsername', e.target.value)}
                    autoComplete="off"
                  />
                </div>
                <div className="form-field">
                  <label>Password</label>
                  <input
                    type="password"
                    value={form.authSecret ?? ''}
                    onChange={(e) => updateField('authSecret', e.target.value)}
                    autoComplete="new-password"
                  />
                </div>
              </>
            )}

            {form.authType === 'BEARER' && (
              <div className="form-field">
                <label>Bearer token</label>
                <input
                  type="password"
                  value={form.authSecret ?? ''}
                  onChange={(e) => updateField('authSecret', e.target.value)}
                  autoComplete="new-password"
                />
              </div>
            )}

            <div className="form-field">
              <label>Headers (JSON object)</label>
              <textarea rows={3} value={headersText} onChange={(e) => setHeadersText(e.target.value)} />
            </div>

            <div className="form-field">
              <label>Query parameters (JSON object)</label>
              <textarea rows={3} value={paramsText} onChange={(e) => setParamsText(e.target.value)} />
            </div>

            {['POST', 'PUT', 'PATCH'].includes(form.method) && (
              <div className="form-field">
                <label>JSON request body</label>
                <textarea
                  rows={5}
                  value={bodyText}
                  onChange={(e) => setBodyText(e.target.value)}
                  placeholder={'{\n  "example": "value"\n}'}
                />
              </div>
            )}

            <label className="monitor-enabled">
              <input
                type="checkbox"
                checked={form.enabled}
                onChange={(e) => updateField('enabled', e.target.checked)}
              />
              Enable this monitor
            </label>

            {error && <InlineError message={error} />}

            <div className="monitor-form-actions">
              <button type="button" className="btn btn-secondary" onClick={() => setShowModal(false)}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? 'Creating...' : 'Create monitor'}
              </button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
}
