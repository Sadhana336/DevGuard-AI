
import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  Activity,
  ArrowLeft,
  AlertTriangle,
  Clock3,
  RefreshCw,
  ShieldCheck,
} from 'lucide-react';
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
  BarChart,
  Bar,
} from 'recharts';
import { api } from '../api/client';
import { InlineError, Loading } from '../components/Feedback';
import { useWorkspace } from '../workspace/WorkspaceContext';
import type { Analytics, Monitor } from '../types';

type RangeOption = '24h' | '7d' | '30d';

function getDateRange(range: RangeOption) {
  const to = new Date();
  const from = new Date(to);

  if (range === '24h') from.setHours(from.getHours() - 24);
  if (range === '7d') from.setDate(from.getDate() - 7);
  if (range === '30d') from.setDate(from.getDate() - 30);

  return {
    from: from.toISOString(),
    to: to.toISOString(),
  };
}

function formatDate(value: string) {
  return new Date(value).toLocaleString([], {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function MetricCard({
  label,
  value,
  suffix,
  icon,
}: {
  label: string;
  value: string | number;
  suffix?: string;
  icon: React.ReactNode;
}) {
  return (
    <div className="analytics-metric">
      <div className="analytics-metric-top">
        <span>{label}</span>
        <span className="analytics-metric-icon">{icon}</span>
      </div>
      <div className="analytics-metric-value">
        {value}
        {suffix && <small>{suffix}</small>}
      </div>
    </div>
  );
}

export function AnalyticsPage() {
  const { monitorId } = useParams<{ monitorId: string }>();
  const { selectedProject } = useWorkspace();

  const [monitor, setMonitor] = useState<Monitor | null>(null);
  const [analytics, setAnalytics] = useState<Analytics | null>(null);
  const [range, setRange] = useState<RangeOption>('24h');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadAnalytics = useCallback(async () => {
    if (!selectedProject || !monitorId) return;

    setLoading(true);
    setError('');

    try {
      const { from, to } = getDateRange(range);

      const [monitorData, analyticsData] = await Promise.all([
        api.monitor(selectedProject.id, monitorId),
        api.analytics(selectedProject.id, monitorId, from, to),
      ]);

      setMonitor(monitorData);
      setAnalytics(analyticsData);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Unable to load analytics.',
      );
    } finally {
      setLoading(false);
    }
  }, [selectedProject, monitorId, range]);

  useEffect(() => {
    void loadAnalytics();
  }, [loadAnalytics]);

  if (!selectedProject) {
    return <InlineError message="Select a project to view analytics." />;
  }

  if (loading) return <Loading label="Loading analytics" />;

  if (error) {
    return (
      <div className="page-content">
        <InlineError message={error} />
        <button className="button button-secondary" onClick={() => void loadAnalytics()}>
          <RefreshCw size={16} /> Try again
        </button>
      </div>
    );
  }

  if (!analytics || !monitor) {
    return <InlineError message="Analytics data could not be found." />;
  }

  const latencyData = analytics.buckets.map((bucket) => ({
    time: formatDate(bucket.start),
    latency: bucket.averageLatencyMillis,
    availability: bucket.availabilityPercent,
  }));

  const statusData = Object.entries(analytics.statusCodeDistribution).map(
    ([status, count]) => ({
      status,
      count,
    }),
  );

  const hasLatencyData = latencyData.some((item) => item.latency !== null);
  const hasStatusData = statusData.length > 0;

  return (
    <div className="page-content analytics-page">
      <Link to={`/monitors/${monitorId}`} className="back-link">
        <ArrowLeft size={16} /> Back to monitor
      </Link>

      <div className="analytics-heading">
        <div>
          <h1>Analytics</h1>
          <p>{monitor.name} · {monitor.method} · {monitor.url}</p>
        </div>

        <button
          className="button button-secondary"
          onClick={() => void loadAnalytics()}
        >
          <RefreshCw size={16} /> Refresh
        </button>
      </div>

      <div className="analytics-toolbar">
        <span>Time range</span>
        <div className="analytics-range">
          {(['24h', '7d', '30d'] as RangeOption[]).map((option) => (
            <button
              key={option}
              className={range === option ? 'active' : ''}
              onClick={() => setRange(option)}
            >
              {option === '24h' ? 'Last 24 hours' : option === '7d' ? 'Last 7 days' : 'Last 30 days'}
            </button>
          ))}
        </div>
      </div>

      {analytics.dataStatus === 'insufficient_history' && (
        <div className="analytics-notice">
          <AlertTriangle size={18} />
          Not enough monitoring history is available for reliable analytics yet.
          Run more checks and revisit this page.
        </div>
      )}

      <div className="analytics-metric-grid">
        <MetricCard
          label="Availability"
          value={analytics.availabilityPercent?.toFixed(2) ?? '—'}
          suffix="%"
          icon={<ShieldCheck size={18} />}
        />
        <MetricCard
          label="Failure rate"
          value={analytics.failureRatePercent?.toFixed(2) ?? '—'}
          suffix="%"
          icon={<AlertTriangle size={18} />}
        />
        <MetricCard
          label="Average latency"
          value={analytics.averageLatencyMillis?.toFixed(0) ?? '—'}
          suffix="ms"
          icon={<Clock3 size={18} />}
        />
        <MetricCard
          label="Total checks"
          value={analytics.checks}
          icon={<Activity size={18} />}
        />
      </div>

      <section className="analytics-section">
        <div className="analytics-section-heading">
          <div>
            <h2>Latency overview</h2>
            <p>Average response time across monitoring intervals.</p>
          </div>
        </div>

        {hasLatencyData ? (
          <div className="analytics-chart">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={latencyData}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} />
                <XAxis dataKey="time" tick={{ fontSize: 11 }} />
                <YAxis
                  tick={{ fontSize: 11 }}
                  label={{
                    value: 'Milliseconds',
                    angle: -90,
                    position: 'insideLeft',
                  }}
                />
                <Tooltip />
                <Line
                  type="monotone"
                  dataKey="latency"
                  name="Average latency"
                  stroke="#D9364F"
                  strokeWidth={2}
                  dot={false}
                  connectNulls={false}
                />
              </LineChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <p className="analytics-empty">No latency data available for this period.</p>
        )}

        <div className="analytics-percentiles">
          <div><span>Minimum</span><strong>{analytics.minimumLatencyMillis ?? '—'} ms</strong></div>
          <div><span>P50</span><strong>{analytics.p50LatencyMillis ?? '—'} ms</strong></div>
          <div><span>P95</span><strong>{analytics.p95LatencyMillis ?? '—'} ms</strong></div>
          <div><span>P99</span><strong>{analytics.p99LatencyMillis ?? '—'} ms</strong></div>
          <div><span>Maximum</span><strong>{analytics.maximumLatencyMillis ?? '—'} ms</strong></div>
        </div>
      </section>

      <section className="analytics-section">
        <div className="analytics-section-heading">
          <div>
            <h2>HTTP status distribution</h2>
            <p>Response status codes recorded during this period.</p>
          </div>
        </div>

        {hasStatusData ? (
          <div className="analytics-chart analytics-status-chart">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={statusData}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} />
                <XAxis dataKey="status" />
                <YAxis allowDecimals={false} />
                <Tooltip />
                <Bar dataKey="count" name="Requests" fill="#526174" radius={[5, 5, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <p className="analytics-empty">No HTTP status data available.</p>
        )}
      </section>

      <section className="analytics-section">
        <div className="analytics-section-heading">
          <div>
            <h2>Detected anomalies</h2>
            <p>Unusual availability or latency patterns identified by the analytics service.</p>
          </div>
        </div>

        {analytics.anomalyDataStatus === 'insufficient_history' ? (
          <p className="analytics-empty">More historical data is needed to detect anomalies.</p>
        ) : analytics.anomalies.length === 0 ? (
          <p className="analytics-empty">No anomalies detected in this period.</p>
        ) : (
          <div className="anomaly-list">
            {analytics.anomalies.map((anomaly, index) => (
              <div className="anomaly-item" key={`${anomaly.detectedAt}-${index}`}>
                <div className="anomaly-item-top">
                  <span className={`severity-badge ${anomaly.severity.toLowerCase()}`}>
                    {anomaly.severity}
                  </span>
                  <span>{anomaly.metric}</span>
                  <time>{formatDate(anomaly.detectedAt)}</time>
                </div>
                <p>{anomaly.explanation}</p>
                <div className="anomaly-values">
                  Observed: {anomaly.observedValue} · Baseline: {anomaly.baselineValue}
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      <section className="analytics-section">
        <div className="analytics-section-heading">
          <div>
            <h2>Incident explanations</h2>
            <p>Readable summaries generated from monitoring data.</p>
          </div>
        </div>

        {analytics.incidentExplanations.length === 0 ? (
          <p className="analytics-empty">No incident explanations for this period.</p>
        ) : (
          <ul className="incident-list">
            {analytics.incidentExplanations.map((explanation, index) => (
              <li key={index}>{explanation}</li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
