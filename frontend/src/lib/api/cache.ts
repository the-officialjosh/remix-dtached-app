/**
 * In-memory API response cache with stale-while-revalidate (SWR) + request deduplication.
 *
 * Design:
 * - Opt-in via `request({ cache: { ttlMs, staleMs? } })`. Default: no cache.
 * - Only GET requests are cacheable (guarded by the caller).
 * - Cache key = `path + JSON.stringify(sortedParams)`. See `cacheKey`.
 * - On a fresh hit (age < ttl - staleMs): return cached value.
 * - On a stale hit (age >= ttl - staleMs, age < ttl): return cached value AND kick off a
 *   background revalidation. Subsequent awaiters for the same key join the in-flight promise.
 * - On expiry (age >= ttl): treat as miss; fetch fresh and cache.
 * - 4xx/5xx responses are NOT cached (the caller is responsible for not calling `cacheSet`
 *   on failures — `request()` wires this correctly).
 * - Memory cap: soft limit of MAX_CACHE_ENTRIES. When exceeded, the oldest entry by
 *   insertion order is evicted (Map preserves insertion order → FIFO eviction).
 * - No persistence. In-memory only; cleared on page reload.
 */

export interface CacheOptions {
  /** Hard expiry: entries older than this are treated as misses. */
  ttlMs: number;
  /**
   * SWR window. Entries older than `ttlMs - staleMs` but younger than `ttlMs` are returned
   * immediately AND trigger a background revalidation. Default: 0 (no SWR; simple TTL cache).
   */
  staleMs?: number;
}

export interface CacheEntry<T = unknown> {
  value: T;
  /** Absolute ms timestamp when the entry was written. */
  insertedAt: number;
  /** Absolute ms timestamp when the entry expires. */
  expiresAt: number;
  /** Absolute ms timestamp when the entry enters the SWR window (<= expiresAt). */
  staleAt: number;
}

export interface CacheHit<T = unknown> {
  value: T;
  /** True iff age is within the SWR window — caller should kick off revalidation. */
  isStale: boolean;
}

/** Soft cap on cache entries. Prevents unbounded growth in long-lived tabs. */
export const MAX_CACHE_ENTRIES = 200;

// Map preserves insertion order — we rely on this for FIFO eviction.
const store = new Map<string, CacheEntry>();

// Per-key in-flight promise; used for deduplication.
const inflight = new Map<string, Promise<unknown>>();

// ─── Key derivation ────────────────────────────────────────────────

type ParamsRecord = Record<string, string | number | boolean | undefined | null>;

/**
 * Build a stable cache key from path + params.
 * - Undefined values are dropped so callers can pass `{ id, filter: undefined }` consistently.
 * - Keys are sorted so `{a,b}` and `{b,a}` produce the same cache key.
 */
export function cacheKey(path: string, params?: ParamsRecord): string {
  if (!params) return path;
  const entries = Object.entries(params)
    .filter(([, v]) => v !== undefined)
    .sort(([a], [b]) => (a < b ? -1 : a > b ? 1 : 0));
  if (entries.length === 0) return path;
  return `${path}?${JSON.stringify(entries)}`;
}

// ─── Core read / write ─────────────────────────────────────────────

export function cacheGet<T = unknown>(key: string): CacheHit<T> | null {
  const entry = store.get(key) as CacheEntry<T> | undefined;
  if (!entry) return null;
  const now = Date.now();
  if (now >= entry.expiresAt) {
    store.delete(key);
    return null;
  }
  return { value: entry.value, isStale: now >= entry.staleAt };
}

export function cacheSet<T = unknown>(key: string, value: T, opts: CacheOptions): void {
  const now = Date.now();
  const staleMs = Math.max(0, opts.staleMs ?? 0);
  const expiresAt = now + opts.ttlMs;
  const staleAt = expiresAt - staleMs;
  // Re-insert to move to tail of the Map's iteration order (refresh LRU position).
  if (store.has(key)) store.delete(key);
  store.set(key, { value, insertedAt: now, expiresAt, staleAt });

  // Evict oldest until under the cap.
  while (store.size > MAX_CACHE_ENTRIES) {
    const oldestKey = store.keys().next().value;
    if (oldestKey === undefined) break;
    store.delete(oldestKey);
  }
}

export function cacheInvalidate(key: string): void {
  store.delete(key);
}

export function cacheClear(): void {
  store.clear();
  inflight.clear();
}

export function cacheSize(): number {
  return store.size;
}

// ─── Deduplication ─────────────────────────────────────────────────

/**
 * Run `loader()` under `key`, deduplicating concurrent callers.
 * If an in-flight promise for `key` already exists, return it; otherwise start one.
 * On success or failure, the slot is cleared so the next call re-runs the loader.
 */
export function cacheDedupe<T>(key: string, loader: () => Promise<T>): Promise<T> {
  const existing = inflight.get(key) as Promise<T> | undefined;
  if (existing) return existing;
  const promise = (async () => {
    try {
      return await loader();
    } finally {
      inflight.delete(key);
    }
  })();
  inflight.set(key, promise);
  return promise;
}
