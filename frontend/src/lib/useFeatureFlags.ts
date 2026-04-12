import { useState, useEffect, useCallback } from 'react';
import { API_URL as API } from './api';

export interface FeatureFlags {
  /** Controls data vs "coming soon" placeholder */
  standings: boolean;
  schedule: boolean;
  mediaGallery: boolean;
  livestream: boolean;
  events: boolean;
  tournamentToggle: boolean;
  /** Controls nav visibility (hidden entirely when false) */
  navLeaderboard: boolean;
  navStandings: boolean;
  navSchedule: boolean;
  navMedia: boolean;
  navLivestream: boolean;
  navEvents: boolean;
}

const DEFAULTS: FeatureFlags = {
  standings: false,
  schedule: false,
  mediaGallery: false,
  livestream: false,
  events: true,
  tournamentToggle: false,
  navLeaderboard: false,
  navStandings: false,
  navSchedule: false,
  navMedia: false,
  navLivestream: false,
  navEvents: true,
};

/** How often to re-fetch flags in the background (5 minutes) */
const STALE_MS = 5 * 60 * 1000;

let cachedFlags: FeatureFlags | null = null;
let lastFetchedAt = 0;

function parseFlags(data: Record<string, boolean>): FeatureFlags {
  return {
    standings: data.standings ?? DEFAULTS.standings,
    schedule: data.schedule ?? DEFAULTS.schedule,
    mediaGallery: data.mediaGallery ?? DEFAULTS.mediaGallery,
    livestream: data.livestream ?? DEFAULTS.livestream,
    events: data.events ?? DEFAULTS.events,
    tournamentToggle: data.tournamentToggle ?? DEFAULTS.tournamentToggle,
    navLeaderboard: data['nav.leaderboard'] ?? DEFAULTS.navLeaderboard,
    navStandings: data['nav.standings'] ?? DEFAULTS.navStandings,
    navSchedule: data['nav.schedule'] ?? DEFAULTS.navSchedule,
    navMedia: data['nav.media'] ?? DEFAULTS.navMedia,
    navLivestream: data['nav.livestream'] ?? DEFAULTS.navLivestream,
    navEvents: data['nav.events'] ?? DEFAULTS.navEvents,
  };
}

export function useFeatureFlags(): FeatureFlags {
  const [flags, setFlags] = useState<FeatureFlags>(cachedFlags || DEFAULTS);

  const fetchFlags = useCallback(() => {
    fetch(`${API}/settings/features`)
      .then(r => r.ok ? r.json() : {})
      .then((data: Record<string, boolean>) => {
        const merged = parseFlags(data);
        cachedFlags = merged;
        lastFetchedAt = Date.now();
        setFlags(merged);
      })
      .catch((err) => { console.warn('Failed to load feature flags:', err.message); });
  }, []);

  useEffect(() => {
    // Fetch on mount if stale or never fetched
    const isStale = Date.now() - lastFetchedAt > STALE_MS;
    if (!cachedFlags || isStale) {
      fetchFlags();
    }

    // Re-fetch periodically while mounted
    const interval = setInterval(fetchFlags, STALE_MS);

    // Re-fetch when tab regains focus (e.g. admin toggles a flag, user switches back)
    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        const isNowStale = Date.now() - lastFetchedAt > STALE_MS;
        if (isNowStale) fetchFlags();
      }
    };
    document.addEventListener('visibilitychange', onVisibilityChange);

    return () => {
      clearInterval(interval);
      document.removeEventListener('visibilitychange', onVisibilityChange);
    };
  }, [fetchFlags]);

  return flags;
}
