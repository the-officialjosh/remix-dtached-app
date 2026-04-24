import { useEffect, useRef, useState } from 'react';
import { API_URL } from '../lib/api/config';
import type { PublicGameDetail } from '../lib/api/game';

/**
 * Plan C.13 / #819 — public live game polling with conditional-GET backoff.
 *
 * Polls {@code GET /api/public/games/{id}} on a 1s tick and forwards the
 * {@code Last-Modified} header back as {@code If-Modified-Since} on each
 * subsequent request. The backend returns 304 when the game has not been
 * written to since that timestamp; we double the interval on each consecutive
 * 304 (1s → 2s → 4s → 8s, capped) and reset to 1s on a 200. Polling stops
 * automatically once the game reaches a terminal status (FINAL/COMPLETED).
 *
 * The hook owns its AbortController so an unmount or a new {@code gameId}
 * cancels the in-flight request and the next scheduled tick.
 */
export interface UseGamePollingResult {
  game: PublicGameDetail | null;
  loading: boolean;
  error: string;
}

const MIN_INTERVAL_MS = 1000;
const MAX_INTERVAL_MS = 8000;
const TERMINAL_STATUSES = new Set(['FINAL', 'COMPLETED']);

export function useGamePolling(gameId: number | null | undefined): UseGamePollingResult {
  const [game, setGame] = useState<PublicGameDetail | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string>('');

  const lastModifiedRef = useRef<string | null>(null);
  const intervalRef = useRef<number>(MIN_INTERVAL_MS);
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const stoppedRef = useRef<boolean>(false);

  useEffect(() => {
    if (typeof gameId !== 'number') {
      setGame(null);
      setLoading(false);
      return;
    }

    stoppedRef.current = false;
    lastModifiedRef.current = null;
    intervalRef.current = MIN_INTERVAL_MS;
    setLoading(true);
    setError('');

    const tick = async () => {
      if (stoppedRef.current) return;
      const controller = new AbortController();
      abortRef.current = controller;

      const headers: Record<string, string> = {};
      if (lastModifiedRef.current) {
        headers['If-Modified-Since'] = lastModifiedRef.current;
      }

      try {
        const res = await fetch(`${API_URL}/public/games/${gameId}`, {
          method: 'GET',
          headers,
          signal: controller.signal,
        });

        if (res.status === 304) {
          intervalRef.current = Math.min(intervalRef.current * 2, MAX_INTERVAL_MS);
        } else if (res.ok) {
          const lm = res.headers.get('Last-Modified');
          if (lm) lastModifiedRef.current = lm;
          const data = (await res.json()) as PublicGameDetail;
          setGame(data);
          setError('');
          intervalRef.current = MIN_INTERVAL_MS;
          if (data.status && TERMINAL_STATUSES.has(data.status)) {
            stoppedRef.current = true;
          }
        } else {
          throw new Error(`HTTP ${res.status}`);
        }
      } catch (e) {
        if ((e as { name?: string }).name === 'AbortError') return;
        setError(e instanceof Error ? e.message : 'Failed to load game');
      } finally {
        setLoading(false);
      }

      if (!stoppedRef.current) {
        timerRef.current = setTimeout(tick, intervalRef.current);
      }
    };

    void tick();

    return () => {
      stoppedRef.current = true;
      if (timerRef.current) clearTimeout(timerRef.current);
      if (abortRef.current) abortRef.current.abort();
    };
  }, [gameId]);

  return { game, loading, error };
}

/**
 * Generates an opaque key for an idempotent mutation (e.g. score correction
 * retries). Prefers {@code crypto.randomUUID} when available; falls back to a
 * timestamp+random composite for older browsers.
 */
export function newIdempotencyKey(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;
}
