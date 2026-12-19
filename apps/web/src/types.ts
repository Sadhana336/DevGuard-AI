export interface User {
  id: string;
  name: string;
  email: string;
  createdAt: string;
}

export interface Project {
  id: string;
  name: string;
  description: string | null;
  ownerId: string;
  createdAt: string;
  updatedAt: string;
}

export type ProjectRole = 'OWNER' | 'EDITOR' | 'VIEWER';

export interface ProjectMember {
  id: string;
  userId: string;
  name: string;
  email: string;
  role: ProjectRole;
  createdAt: string;
}

export type MonitorMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
export type MonitorAuthType = 'NONE' | 'BASIC' | 'BEARER';

export interface Monitor {
  id: string;
  projectId: string;
  name: string;
  url: string;
  method: MonitorMethod;
  intervalSeconds: number;
  timeoutMillis: number;
  enabled: boolean;
  sslExpiresAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface MonitorInput {
  name: string;
  url: string;
  method: MonitorMethod;
  intervalSeconds: number;
  timeoutMillis: number;
  headers: Record<string, string>;
  queryParameters: Record<string, string>;
  authType?: MonitorAuthType;
  authUsername?: string;
  authSecret?: string;
  jsonBody: Record<string, unknown> | null;
  enabled: boolean;
}

export interface MonitorCheck {
  id: string;
  httpStatus: number | null;
  successful: boolean;
  responseTimeMillis: number;
  errorDetails: string | null;
  checkedAt: string;
}

export interface MonitorStats {
  monitorId: string;
  checks: number;
  uptimePercent: number;
  averageLatencyMillis: number;
  p95LatencyMillis: number;
  latestCheckAt: string | null;
}

export interface AnalyticsBucket {
  start: string;
  checks: number;
  successfulChecks: number | null;
  availabilityPercent: number | null;
  averageLatencyMillis: number | null;
}

export interface AnalyticsAnomaly {
  detectedAt: string;
  metric: 'availability' | 'latency';
  severity: 'warning' | 'critical';
  observedValue: number;
  baselineValue: number;
  explanation: string;
}

export interface Analytics {
  monitorId: string;
  from: string;
  to: string;
  dataStatus: 'insufficient_history' | 'available';
  anomalyDataStatus: 'insufficient_history' | 'available';
  checks: number;
  successfulChecks: number | null;
  availabilityPercent: number | null;
  failureRatePercent: number | null;
  latencySampleCount: number | null;
  averageLatencyMillis: number | null;
  minimumLatencyMillis: number | null;
  maximumLatencyMillis: number | null;
  p50LatencyMillis: number | null;
  p95LatencyMillis: number | null;
  p99LatencyMillis: number | null;
  statusCodeDistribution: Record<string, number>;
  buckets: AnalyticsBucket[];
  anomalies: AnalyticsAnomaly[];
  incidentExplanations: string[];
}

export interface ApiError {
  timestamp?: string;
  status?: number;
  error?: string;
  message: string;
  path?: string;
  fieldErrors?: Record<string, string>;
}
