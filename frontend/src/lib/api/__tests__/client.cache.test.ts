import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { request, clearCache, invalidateCache } from '../client';

type FetchMock = ReturnType<typeof vi.fn>;

function jsonResponse(body: unknown, init?: { status?: number; ok?: boolean }) {
  const status = init?.status ?? 200;
  return {
    ok: init?.ok ?? status < 400,
    status,
    json: async () => body,
  } as Response;
}

describe('request() cache integration', () => {
  let fetchMock: FetchMock;

  beforeEach(() => {
    clearCache();
    fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.useRealTimers();
    clearCache();
  });

  it('returns the cached value on the second GET within TTL (no second fetch)', async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse({ id: 1, name: 'Alice' }));

    const first = await request('GET', '/players/me', { cache: { ttlMs: 10_000 } });
    const second = await request('GET', '/players/me', { cache: { ttlMs: 10_000 } });

    expect(first).toEqual({ id: 1, name: 'Alice' });
    expect(second).toEqual({ id: 1, name: 'Alice' });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('does not cache non-GET methods', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse({ id: 1 }))
      .mockResolvedValueOnce(jsonResponse({ id: 2 }));

    await request('POST', '/players/me', {
      body: { a: 1 },
      cache: { ttlMs: 10_000 },
    });
    await request('POST', '/players/me', {
      body: { a: 1 },
      cache: { ttlMs: 10_000 },
    });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('does not cache 4xx/5xx responses', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse({ message: 'not found' }, { status: 404 }))
      .mockResolvedValueOnce(jsonResponse({ id: 1 }));

    await expect(
      request('GET', '/players/me', { cache: { ttlMs: 10_000 } }),
    ).rejects.toThrow();

    // Second call must re-fetch because the first response was NOT cached.
    const second = await request('GET', '/players/me', { cache: { ttlMs: 10_000 } });
    expect(second).toEqual({ id: 1 });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('deduplicates concurrent GETs for the same key', async () => {
    let resolveFetch: (r: Response) => void = () => {};
    fetchMock.mockImplementationOnce(
      () =>
        new Promise<Response>((resolve) => {
          resolveFetch = resolve;
        }),
    );

    const p1 = request('GET', '/players/me', { cache: { ttlMs: 10_000 } });
    const p2 = request('GET', '/players/me', { cache: { ttlMs: 10_000 } });

    resolveFetch(jsonResponse({ id: 1 }));

    const [a, b] = await Promise.all([p1, p2]);
    expect(a).toEqual({ id: 1 });
    expect(b).toEqual({ id: 1 });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('triggers a background revalidation inside the staleMs window', async () => {
    vi.useFakeTimers();

    fetchMock
      .mockResolvedValueOnce(jsonResponse({ v: 1 }))
      .mockResolvedValueOnce(jsonResponse({ v: 2 }));

    await request('GET', '/players/me', { cache: { ttlMs: 1000, staleMs: 400 } });
    expect(fetchMock).toHaveBeenCalledTimes(1);

    // Advance into the SWR window (last 400ms of TTL) — 700ms in.
    await vi.advanceTimersByTimeAsync(700);

    const stale = await request('GET', '/players/me', {
      cache: { ttlMs: 1000, staleMs: 400 },
    });
    // Still returns the cached v=1 (SWR pattern)...
    expect(stale).toEqual({ v: 1 });
    // ...and a background fetch was fired.
    // Flush microtasks so the void-call background chain runs.
    await vi.advanceTimersByTimeAsync(0);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('cacheKey factors in params so different params are cached separately', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse([{ a: 1 }]))
      .mockResolvedValueOnce(jsonResponse([{ b: 2 }]));

    const a = await request('GET', '/free-agents', {
      cache: { ttlMs: 10_000 },
      params: { position: 'QB' },
    });
    const b = await request('GET', '/free-agents', {
      cache: { ttlMs: 10_000 },
      params: { position: 'RB' },
    });

    expect(a).toEqual([{ a: 1 }]);
    expect(b).toEqual([{ b: 2 }]);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('invalidateCache() forces a re-fetch on the next GET', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse({ id: 1 }))
      .mockResolvedValueOnce(jsonResponse({ id: 2 }));

    await request('GET', '/players/me', { cache: { ttlMs: 10_000 } });
    invalidateCache('/players/me');
    const second = await request('GET', '/players/me', { cache: { ttlMs: 10_000 } });
    expect(second).toEqual({ id: 2 });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('clearCache() wipes every entry', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse({ id: 1 }))
      .mockResolvedValueOnce(jsonResponse({ id: 2 }))
      .mockResolvedValueOnce(jsonResponse({ id: 3 }));

    await request('GET', '/a', { cache: { ttlMs: 10_000 } });
    await request('GET', '/b', { cache: { ttlMs: 10_000 } });
    clearCache();
    const fresh = await request('GET', '/a', { cache: { ttlMs: 10_000 } });
    expect(fresh).toEqual({ id: 3 });
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

  it('GETs without the cache option always hit the network', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse({ n: 1 }))
      .mockResolvedValueOnce(jsonResponse({ n: 2 }));

    await request('GET', '/live/score');
    await request('GET', '/live/score');
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
});
