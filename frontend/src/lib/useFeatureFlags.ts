import { useState, useEffect } from 'react';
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
  navStandings: false,
  navSchedule: false,
  navMedia: false,
  navLivestream: false,
  navEvents: true,
};

let cachedFlags: FeatureFlags | null = null;

export function useFeatureFlags(): FeatureFlags {
  const [flags, setFlags] = useState<FeatureFlags>(cachedFlags || DEFAULTS);

  useEffect(() => {
    if (cachedFlags) return;
    fetch(`${API}/settings/features`)
      .then(r => r.ok ? r.json() : {})
      .then((data: Record<string, boolean>) => {
        const merged: FeatureFlags = {
          standings: data.standings ?? DEFAULTS.standings,
          schedule: data.schedule ?? DEFAULTS.schedule,
          mediaGallery: data.mediaGallery ?? DEFAULTS.mediaGallery,
          livestream: data.livestream ?? DEFAULTS.livestream,
          events: data.events ?? DEFAULTS.events,
          tournamentToggle: data.tournamentToggle ?? DEFAULTS.tournamentToggle,
          navStandings: data['nav.standings'] ?? DEFAULTS.navStandings,
          navSchedule: data['nav.schedule'] ?? DEFAULTS.navSchedule,
          navMedia: data['nav.media'] ?? DEFAULTS.navMedia,
          navLivestream: data['nav.livestream'] ?? DEFAULTS.navLivestream,
          navEvents: data['nav.events'] ?? DEFAULTS.navEvents,
        };
        cachedFlags = merged;
        setFlags(merged);
      })
      .catch((err) => { console.warn('Failed to load feature flags:', err.message); });
  }, []);

  return flags;
}
