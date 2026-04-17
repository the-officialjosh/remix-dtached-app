/**
 * Shared API client — fetch wrapper, token management, and auth-header injection.
 * All domain API files import `request` and `downloadFile` from here.
 */

import { API_URL } from './config';

interface ApiError extends Error {
  status?: number;
  data?: Record<string, unknown>;
}

// ─── Types ─────────────────────────────────────────────────────────
export type HttpMethod = 'GET' | 'POST' | 'PUT' | 'DELETE' | 'PATCH';

export interface RequestOptions {
  body?: Record<string, unknown>;
  formData?: FormData;
  params?: Record<string, string | number | boolean | undefined>;
  noAuth?: boolean;
  /** @internal Used to prevent infinite retry loops on 401 */
  _retried?: boolean;
}

// ─── Token Provider ────────────────────────────────────────────────

function getToken(): string | null {
  // Web: localStorage. Expo: AsyncStorage (override via setTokenProvider)
  return tokenProvider();
}

let tokenProvider: () => string | null = () => {
  try { return localStorage.getItem('dtached_token'); } catch { return null; }
};

/**
 * Override the token provider (e.g. for React Native AsyncStorage).
 * Call this once in your Expo app's initialization.
 */
export function setTokenProvider(provider: () => string | null) {
  tokenProvider = provider;
}

// ─── Refresh Handler ───────────────────────────────────────────────

/**
 * Shared refresh handler — set by AuthContext to prevent dual refresh race condition.
 * Only ONE refresh can run at a time (mutex via in-flight promise).
 */
let refreshHandler: (() => Promise<string | null>) | null = null;
let refreshPromise: Promise<string | null> | null = null;

export function setRefreshHandler(handler: () => Promise<string | null>) {
  refreshHandler = handler;
}

async function doRefresh(): Promise<string | null> {
  if (!refreshHandler) return null;
  // Mutex: if a refresh is already in-flight, wait for it instead of starting a new one
  if (refreshPromise) return refreshPromise;
  refreshPromise = refreshHandler().finally(() => { refreshPromise = null; });
  return refreshPromise;
}

// ─── Core Request ──────────────────────────────────────────────────

export async function request<T = any>(method: HttpMethod, path: string, options: RequestOptions = {}): Promise<T> {
  const { body, formData, params, noAuth } = options;

  // Build URL with query params
  let url = `${API_URL}${path}`;
  if (params) {
    const searchParams = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== null) {
        searchParams.append(key, String(value));
      }
    });
    const qs = searchParams.toString();
    if (qs) url += `?${qs}`;
  }

  const headers: Record<string, string> = {};
  const token = getToken();
  if (token && !noAuth) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  let fetchBody: BodyInit | undefined = undefined;
  if (formData) {
    fetchBody = formData; // let browser set Content-Type with boundary
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    fetchBody = JSON.stringify(body);
  }

  const res = await fetch(url, { method, headers, body: fetchBody });

  if (!res.ok) {
    // Auto-refresh on 401: use shared mutex-protected refresh handler
    if (res.status === 401 && !noAuth && !options._retried) {
      const newToken = await doRefresh();
      if (newToken) {
        return request(method, path, { ...options, _retried: true });
      }
    }

    const errorData = await res.json().catch(() => ({}));
    const error: ApiError = new Error(errorData.error || errorData.message || `HTTP ${res.status}`);
    error.status = res.status;
    error.data = errorData;
    throw error;
  }

  // 204 No Content
  if (res.status === 204) return undefined as T;

  return res.json();
}

// ─── File Download Helper ──────────────────────────────────────────

export async function downloadFile(path: string, filename: string): Promise<void> {
  const url = `${API_URL}${path}`;
  const headers: Record<string, string> = {};
  const token = getToken();
  if (token) headers['Authorization'] = `Bearer ${token}`;

  const res = await fetch(url, { headers });
  if (!res.ok) throw new Error(`Export failed: HTTP ${res.status}`);

  const blob = await res.blob();
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(link.href);
}
