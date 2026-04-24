/**
 * Shared API client — fetch wrapper, token management, and auth-header injection.
 * All domain API files import `request` and `downloadFile` from here.
 */

import { API_URL } from './config';
import {
  cacheKey,
  cacheGet,
  cacheSet,
  cacheDedupe,
  cacheClear,
  cacheInvalidate,
  type CacheOptions,
} from './cache';

export interface ApiError extends Error {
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
  /**
   * Opt-in in-memory cache for GET requests only. See lib/api/cache.ts.
   * Pass `{ ttlMs, staleMs? }` to enable. Ignored for non-GET methods.
   */
  cache?: CacheOptions;
  /**
   * Extra request headers merged on top of Authorization / Content-Type.
   * Used for per-call protocol headers like Idempotency-Key (plan C.2).
   */
  headers?: Record<string, string>;
  /** @internal Used to prevent infinite retry loops on 401 */
  _retried?: boolean;
  /** @internal Skip cache lookup (used by background SWR revalidation). */
  _bypassCache?: boolean;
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
  const { body, formData, params, noAuth, cache, headers: extraHeaders, _bypassCache } = options;

  // ── Cache read path (GET + opt-in only) ──────────────────────────
  // We derive the cache key from path+params so the key is stable and callers can
  // invalidate/evict it later. Non-GET and non-cached requests skip this entirely.
  const isCacheable = method === 'GET' && !!cache;
  const key = isCacheable ? cacheKey(path, params) : null;

  if (isCacheable && key && !_bypassCache) {
    const hit = cacheGet<T>(key);
    if (hit) {
      // Stale-while-revalidate: return the cached value immediately and kick off a
      // background refresh that will update the cache for subsequent callers. Errors
      // from the background refresh are swallowed; the UI already has a value to show.
      if (hit.isStale) {
        void request<T>(method, path, { ...options, _bypassCache: true }).catch(() => {});
      }
      return hit.value;
    }
    // Miss: dedupe concurrent callers so we only issue one network request per key.
    return cacheDedupe<T>(key, () =>
      request<T>(method, path, { ...options, _bypassCache: true }),
    );
  }

  // ── Network path ─────────────────────────────────────────────────
  let url = `${API_URL}${path}`;
  if (params) {
    const searchParams = new URLSearchParams();
    Object.entries(params).forEach(([k, value]) => {
      if (value !== undefined && value !== null) {
        searchParams.append(k, String(value));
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

  // Caller-supplied headers merge last so they win over defaults but still
  // keep Authorization (callers never pass Authorization manually).
  if (extraHeaders) {
    for (const [k, v] of Object.entries(extraHeaders)) headers[k] = v;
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
    // `message` carries the actionable cause (e.g. "Tier 2 requires a confirmed email");
    // `error` is just the HTTP reason phrase ("Conflict"). Prefer the former.
    const error: ApiError = new Error(errorData.message || errorData.error || `HTTP ${res.status}`);
    error.status = res.status;
    error.data = errorData;
    throw error;
  }

  // 204 No Content
  if (res.status === 204) return undefined as T;

  const data = (await res.json()) as T;

  // Only cache successful GETs when opt-in was requested. Failures above throw, so
  // we never reach this write path for 4xx/5xx.
  if (isCacheable && key && cache) {
    cacheSet<T>(key, data, cache);
  }

  return data;
}

// ─── Cache control surface ─────────────────────────────────────────
// Re-exported so callers can invalidate by (path, params) after a mutation and
// AuthContext can flush everything on logout.

/** Invalidate a single cached GET by (path, params). No-op if not cached. */
export function invalidateCache(path: string, params?: RequestOptions['params']): void {
  cacheInvalidate(cacheKey(path, params));
}

/** Clear every cached GET. Call this on logout / user switch. */
export function clearCache(): void {
  cacheClear();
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
