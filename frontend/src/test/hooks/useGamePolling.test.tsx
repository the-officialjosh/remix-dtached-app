import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { renderHook, waitFor, act } from '@testing-library/react';

import { useGamePolling, newIdempotencyKey } from '../../hooks/useGamePolling';

/**
 * Behavioural tests for the C.13 / #819 polling hook.
 * Covers initial 200, conditional-GET 304 handling with backoff, and
 * stop-on-terminal-status.
 */

function jsonResponse(body: unknown, headers: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), {
    status: 200,
    headers: { 'Content-Type': 'application/json', ...headers },
  });
}

function notModifiedResponse(): Response {
  return new Response(null, { status: 304 });
}

describe('useGamePolling', () => {
  let fetchMock: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it('fetches on mount, exposes the game payload, and stops on FINAL', async () => {
    fetchMock.mockResolvedValueOnce(
      jsonResponse(
        { id: 42, homeScore: 7, awayScore: 0, status: 'FINAL' },
        { 'Last-Modified': 'Wed, 24 Apr 2026 18:00:00 GMT' },
      ),
    );

    const { result } = renderHook(() => useGamePolling(42));

    await vi.waitFor(() => expect(result.current.game?.id).toBe(42));
    expect(result.current.game?.homeScore).toBe(7);

    // Terminal status — no further fetches even after the next interval would have fired.
    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('forwards Last-Modified as If-Modified-Since on the next tick', async () => {
    fetchMock
      .mockResolvedValueOnce(
        jsonResponse(
          { id: 42, homeScore: 0, awayScore: 0, status: 'LIVE' },
          { 'Last-Modified': 'Wed, 24 Apr 2026 18:00:00 GMT' },
        ),
      )
      .mockResolvedValueOnce(notModifiedResponse());

    const { result, unmount } = renderHook(() => useGamePolling(42));
    await vi.waitFor(() => expect(result.current.game?.status).toBe('LIVE'));

    await act(async () => {
      await vi.advanceTimersByTimeAsync(1100);
    });

    expect(fetchMock).toHaveBeenCalledTimes(2);
    const secondCall = fetchMock.mock.calls[1]?.[1] as RequestInit | undefined;
    const headers = secondCall?.headers as Record<string, string>;
    expect(headers['If-Modified-Since']).toBe('Wed, 24 Apr 2026 18:00:00 GMT');

    unmount();
  });
});

describe('newIdempotencyKey', () => {
  it('returns a non-empty unique-ish string', () => {
    const a = newIdempotencyKey();
    const b = newIdempotencyKey();
    expect(a).toBeTruthy();
    expect(b).toBeTruthy();
    expect(a).not.toBe(b);
  });
});
