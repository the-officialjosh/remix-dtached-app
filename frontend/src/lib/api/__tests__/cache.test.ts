import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import {
  cacheKey,
  cacheGet,
  cacheSet,
  cacheInvalidate,
  cacheClear,
  cacheSize,
  cacheDedupe,
  MAX_CACHE_ENTRIES,
  type CacheOptions,
} from '../cache';

const TTL_OPTS: CacheOptions = { ttlMs: 1000 };

beforeEach(() => {
  cacheClear();
  vi.useRealTimers();
});

afterEach(() => {
  vi.useRealTimers();
});

describe('cacheKey', () => {
  it('returns path when no params', () => {
    expect(cacheKey('/players/me')).toBe('/players/me');
  });

  it('sorts params so key order is stable', () => {
    const a = cacheKey('/p', { b: 2, a: 1 });
    const b = cacheKey('/p', { a: 1, b: 2 });
    expect(a).toBe(b);
  });

  it('includes stringified params in the key', () => {
    expect(cacheKey('/p', { id: 3 })).toContain('id');
    expect(cacheKey('/p', { id: 3 })).toContain('3');
  });

  it('ignores undefined param values', () => {
    const a = cacheKey('/p', { id: 3, missing: undefined });
    const b = cacheKey('/p', { id: 3 });
    expect(a).toBe(b);
  });
});

describe('cacheGet / cacheSet', () => {
  it('returns cached value within TTL', () => {
    cacheSet('/k', { data: 1 }, TTL_OPTS);
    const hit = cacheGet('/k');
    expect(hit).not.toBeNull();
    expect(hit!.value).toEqual({ data: 1 });
    expect(hit!.isStale).toBe(false);
  });

  it('returns null after TTL expires', () => {
    vi.useFakeTimers();
    cacheSet('/k', { data: 1 }, TTL_OPTS);
    vi.advanceTimersByTime(1500);
    expect(cacheGet('/k')).toBeNull();
  });

  it('marks value as stale within staleMs window', () => {
    vi.useFakeTimers();
    cacheSet('/k', { data: 1 }, { ttlMs: 1000, staleMs: 300 });
    // 800ms in — inside the stale window (last 300ms before expiry)
    vi.advanceTimersByTime(800);
    const hit = cacheGet('/k');
    expect(hit).not.toBeNull();
    expect(hit!.isStale).toBe(true);
  });

  it('non-stale when outside stale window', () => {
    vi.useFakeTimers();
    cacheSet('/k', { data: 1 }, { ttlMs: 1000, staleMs: 300 });
    // 500ms in — not yet inside the last 300ms
    vi.advanceTimersByTime(500);
    const hit = cacheGet('/k');
    expect(hit).not.toBeNull();
    expect(hit!.isStale).toBe(false);
  });

  it('missing key returns null', () => {
    expect(cacheGet('/nope')).toBeNull();
  });
});

describe('cacheInvalidate', () => {
  it('removes a specific key', () => {
    cacheSet('/a', { a: 1 }, TTL_OPTS);
    cacheSet('/b', { b: 2 }, TTL_OPTS);
    cacheInvalidate('/a');
    expect(cacheGet('/a')).toBeNull();
    expect(cacheGet('/b')).not.toBeNull();
  });

  it('no-op when key is missing', () => {
    expect(() => cacheInvalidate('/missing')).not.toThrow();
  });
});

describe('cacheClear', () => {
  it('removes every entry', () => {
    cacheSet('/a', { a: 1 }, TTL_OPTS);
    cacheSet('/b', { b: 2 }, TTL_OPTS);
    cacheClear();
    expect(cacheGet('/a')).toBeNull();
    expect(cacheGet('/b')).toBeNull();
    expect(cacheSize()).toBe(0);
  });
});

describe('eviction cap', () => {
  it('evicts oldest entry when exceeding MAX_CACHE_ENTRIES', () => {
    // Fill past the cap — the first inserted keys should be evicted first (FIFO).
    for (let i = 0; i < MAX_CACHE_ENTRIES + 5; i++) {
      cacheSet(`/key-${i}`, { i }, TTL_OPTS);
    }
    expect(cacheSize()).toBeLessThanOrEqual(MAX_CACHE_ENTRIES);
    // Oldest 5 should be gone
    expect(cacheGet('/key-0')).toBeNull();
    expect(cacheGet('/key-1')).toBeNull();
    // Most recent should still be present
    expect(cacheGet(`/key-${MAX_CACHE_ENTRIES + 4}`)).not.toBeNull();
  });
});

describe('cacheDedupe', () => {
  it('runs the loader once for concurrent calls under the same key', async () => {
    let calls = 0;
    const loader = () => {
      calls++;
      return new Promise((resolve) => setTimeout(() => resolve({ v: 1 }), 50));
    };
    const [a, b, c] = await Promise.all([
      cacheDedupe('/dup', loader),
      cacheDedupe('/dup', loader),
      cacheDedupe('/dup', loader),
    ]);
    expect(calls).toBe(1);
    expect(a).toEqual({ v: 1 });
    expect(b).toEqual({ v: 1 });
    expect(c).toEqual({ v: 1 });
  });

  it('lets a new caller start after the in-flight promise resolves', async () => {
    let calls = 0;
    const loader = async () => {
      calls++;
      return { v: calls };
    };
    await cacheDedupe('/seq', loader);
    await cacheDedupe('/seq', loader);
    expect(calls).toBe(2);
  });

  it('clears the in-flight slot on rejection so a retry re-runs the loader', async () => {
    let calls = 0;
    const loader = async () => {
      calls++;
      if (calls === 1) throw new Error('boom');
      return { v: 'ok' };
    };
    await expect(cacheDedupe('/err', loader)).rejects.toThrow('boom');
    const second = await cacheDedupe('/err', loader);
    expect(second).toEqual({ v: 'ok' });
    expect(calls).toBe(2);
  });
});
