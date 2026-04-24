import { useEffect, useState } from 'react';
import { useReducedMotion } from '../../lib/useReducedMotion';

/**
 * Returns the currently visible window of `windowSize` items from `items`,
 * sliding the window forward by one position every `intervalMs` milliseconds.
 *
 * Degenerate cases — the hook returns `items.slice(0, windowSize)` unchanged
 * (no rotation) when:
 *   - `items.length <= windowSize` (nothing to rotate)
 *   - the user has requested reduced motion (accessibility)
 *   - `intervalMs <= 0` (explicitly disabled)
 *
 * Otherwise, on each tick the window advances by one index and wraps around
 * modulo `items.length`. The result is a deterministic, gentle carousel.
 *
 * SSR-safe: the first render returns a static window (index 0). The timer is
 * only installed inside `useEffect`, which never runs on the server.
 */
export function useRotatingWindow<T>(
  items: T[],
  windowSize: number,
  intervalMs: number,
): T[] {
  const reduceMotion = useReducedMotion();
  const [offset, setOffset] = useState(0);

  const total = items.length;
  const shouldRotate =
    !reduceMotion && intervalMs > 0 && windowSize > 0 && total > windowSize;

  useEffect(() => {
    if (!shouldRotate) {
      // Reset to a stable starting offset whenever rotation is disabled so
      // toggling reduced-motion mid-session doesn't leave us on a random frame.
      setOffset(0);
      return;
    }

    const timer = window.setInterval(() => {
      setOffset((prev) => (prev + 1) % total);
    }, intervalMs);

    return () => {
      window.clearInterval(timer);
    };
  }, [shouldRotate, intervalMs, total]);

  if (windowSize <= 0 || total === 0) return [];
  if (!shouldRotate) return items.slice(0, windowSize);

  const window_ = new Array<T>(windowSize);
  for (let i = 0; i < windowSize; i += 1) {
    window_[i] = items[(offset + i) % total];
  }
  return window_;
}

export default useRotatingWindow;
