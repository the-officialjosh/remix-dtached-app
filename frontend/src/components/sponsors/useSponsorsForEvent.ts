import { useEffect, useState } from 'react';
import { publicApi } from '../../lib/api/media';
import type { PublicSponsor } from '../../types/sponsorPlacement';

/** Five-minute TTL — sponsor placements change rarely. */
const SPONSOR_CACHE_TTL_MS = 5 * 60 * 1000;

interface SponsorsState {
  sponsors: PublicSponsor[];
  loading: boolean;
  error: Error | null;
}

/**
 * Fetches the PublicSponsor list for a given event slug via the public endpoint
 * introduced in J.3. Uses the shared API cache (5-min TTL) so multiple slot
 * components on the same page share one underlying request.
 */
export function useSponsorsForEvent(eventSlug: string | null | undefined): SponsorsState {
  const [state, setState] = useState<SponsorsState>({
    sponsors: [],
    loading: !!eventSlug,
    error: null,
  });

  useEffect(() => {
    if (!eventSlug) {
      setState({ sponsors: [], loading: false, error: null });
      return;
    }

    let cancelled = false;
    setState((prev) => ({ ...prev, loading: true, error: null }));

    publicApi
      .listEventSponsors(eventSlug, { ttlMs: SPONSOR_CACHE_TTL_MS })
      .then((sponsors) => {
        if (cancelled) return;
        setState({ sponsors, loading: false, error: null });
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        const error = err instanceof Error ? err : new Error('Failed to load sponsors');
        setState({ sponsors: [], loading: false, error });
      });

    return () => {
      cancelled = true;
    };
  }, [eventSlug]);

  return state;
}
