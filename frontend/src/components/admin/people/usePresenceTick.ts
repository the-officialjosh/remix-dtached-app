import { useEffect, useState } from 'react';

/**
 * Forces the component to re-render every `intervalMs` without a refetch.
 * Used so relative-time strings like "2m ago" tick along with the clock.
 *
 * Returns nothing; the re-render happens via an internal state update.
 * Separate from the data-loading lifecycle so the ticker doesn't drive
 * network calls.
 */
export function usePresenceTick(intervalMs = 30_000): void {
  const [, setTick] = useState(0);
  useEffect(() => {
    const id = window.setInterval(() => setTick(n => n + 1), intervalMs);
    return () => window.clearInterval(id);
  }, [intervalMs]);
}
