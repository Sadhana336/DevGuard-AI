
import type {
  Analytics,
  ApiError,
  Monitor,
  MonitorCheck,
  MonitorInput,
  MonitorStats,
  Project,
  ProjectMember,
  ProjectRole,
  User,
} from '../types';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '');

export class ApiRequestError extends Error {
  constructor(
    public readonly status: number,
    message: string,
    public readonly fieldErrors: Record<string, string> = {},
  ) {
    super(message);
    this.name = 'ApiRequestError';
  }
}

// The CSRF endpoint returns the token used in the request header.
let csrfToken: string | null = null;

async function fetchCsrf(): Promise<void> {
  const response = await fetch(`${API_BASE_URL}/api/auth/csrf`, {
    credentials: 'include',
    cache: 'no-store',
  });

  if (!response.ok) {
    throw new ApiRequestError(
      response.status,
      'Could not prepare a secure request. Please retry.',
    );
  }

  const data = (await response.json()) as { token: string };

  csrfToken = data.token;
}

async function request<T>(
  path: string,
  init: RequestInit = {},
  retryCsrf = true,
): Promise<T> {
  const method = (init.method ?? 'GET').toUpperCase();
  const mutating = !['GET', 'HEAD', 'OPTIONS'].includes(method);

  if (mutating && !csrfToken) {
    await fetchCsrf();
  }

  const headers = new Headers(init.headers);

  if (init.body && !(init.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }

  if (mutating && csrfToken) {
    headers.set('X-XSRF-TOKEN', csrfToken);
  }

  let response: Response;

  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...init,
      method,
      headers,
      credentials: 'include',
    });
  } catch {
    throw new ApiRequestError(
      0,
      'The DevGuard API could not be reached. Check that the API is running.',
    );
  }

  if (response.status === 403 && mutating && retryCsrf) {
    csrfToken = null;
    await fetchCsrf();
    return request<T>(path, init, false);
  }

  if (!response.ok) {
    let error: Partial<ApiError> = {};

    try {
      error = (await response.json()) as ApiError;
    } catch {
      // Some infrastructure errors have no JSON body.
    }

    const fallback =
      response.status === 503
        ? 'Analytics are temporarily unavailable. Try again shortly.'
        : response.status === 401
          ? 'Your session has expired. Please sign in again.'
          : response.status === 403
            ? 'The request is forbidden or its CSRF token is missing or invalid.'
            : response.status === 404
              ? 'This resource is no longer available.'
              : `Request failed (${response.status}).`;

    if (response.status === 401 && !path.endsWith('/login')) {
      window.dispatchEvent(new Event('devguard:unauthorized'));
    }

    throw new ApiRequestError(
      response.status,
      error.message || fallback,
      error.fieldErrors ?? {},
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

const json = (value: unknown): RequestInit => ({
  method: 'POST',
  body: JSON.stringify(value),
});

const patch = (value: unknown): RequestInit => ({
  method: 'PATCH',
  body: JSON.stringify(value),
});

export const api = {
  register: (input: { name: string; email: string; password: string }) =>
    request<User>('/api/auth/register', json(input)),

  login: async (input: { email: string; password: string }) => {
    const user = await request<User>('/api/auth/login', json(input));
    csrfToken = null;
    await fetchCsrf();
    return user;
  },

  me: () => request<User>('/api/auth/me'),

  logout: async () => {
    await request<void>('/api/auth/logout', { method: 'POST' });
    csrfToken = null;
    await fetchCsrf();
  },

  projects: () => request<Project[]>('/api/projects'),

  createProject: (value: { name: string; description: string }) =>
    request<Project>('/api/projects', json(value)),

  updateProject: (id: string, value: { name: string; description: string }) =>
    request<Project>(`/api/projects/${id}`, {
      method: 'PUT',
      body: JSON.stringify(value),
    }),

  deleteProject: (id: string) =>
    request<void>(`/api/projects/${id}`, { method: 'DELETE' }),

  projectMembers: (id: string) =>
    request<ProjectMember[]>(`/api/projects/${id}/members`),

  addProjectMember: (
    id: string,
    value: { email: string; role: Exclude<ProjectRole, 'OWNER'> },
  ) => request<ProjectMember>(`/api/projects/${id}/members`, json(value)),

  removeProjectMember: (projectId: string, userId: string) =>
    request<void>(`/api/projects/${projectId}/members/${userId}`, {
      method: 'DELETE',
    }),

  monitors: (projectId: string) =>
    request<Monitor[]>(`/api/projects/${projectId}/monitors`),

  monitor: (projectId: string, monitorId: string) =>
    request<Monitor>(`/api/projects/${projectId}/monitors/${monitorId}`),

  createMonitor: (projectId: string, value: MonitorInput) =>
    request<Monitor>(`/api/projects/${projectId}/monitors`, json(value)),

  patchMonitor: (
    projectId: string,
    monitorId: string,
    value: Partial<MonitorInput>,
  ) =>
    request<Monitor>(
      `/api/projects/${projectId}/monitors/${monitorId}`,
      patch(value),
    ),

  deleteMonitor: (projectId: string, monitorId: string) =>
    request<void>(`/api/projects/${projectId}/monitors/${monitorId}`, {
      method: 'DELETE',
    }),

  runCheck: (projectId: string, monitorId: string) =>
    request<MonitorCheck>(
      `/api/projects/${projectId}/monitors/${monitorId}/checks`,
      { method: 'POST' },
    ),

  checks: (projectId: string, monitorId: string) =>
    request<MonitorCheck[]>(
      `/api/projects/${projectId}/monitors/${monitorId}/checks`,
    ),

  stats: (projectId: string, monitorId: string) =>
    request<MonitorStats>(
      `/api/projects/${projectId}/monitors/${monitorId}/stats`,
    ),

  analytics: (
    projectId: string,
    monitorId: string,
    from: string,
    to: string,
  ) => {
    const query = new URLSearchParams({ from, to });

    return request<Analytics>(
      `/api/projects/${projectId}/monitors/${monitorId}/analytics?${query}`,
    );
  },
};
