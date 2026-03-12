import { useState, useEffect } from 'react';
import { API_URL as API } from './api';

export interface FeatureFlags {
  leaderboard: boolean;
  standings: boolean;
  schedule: boolean;
  mediaGallery: boolean;
  livestream: boolean;
  events: boolean;
  tournamentToggle: boolean;
}

const DEFAULTS: FeatureFlags = {
  leaderboard: false,
  standings: false,
  schedule: false,
  mediaGallery: false,
  livestream: false,
  events: true,
  tournamentToggle: false,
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
          leaderboard: data.leaderboard ?? DEFAULTS.leaderboard,
          standings: data.standings ?? DEFAULTS.standings,
          schedule: data.schedule ?? DEFAULTS.schedule,
          mediaGallery: data.mediaGallery ?? DEFAULTS.mediaGallery,
          livestream: data.livestream ?? DEFAULTS.livestream,
          events: data.events ?? DEFAULTS.events,
          tournamentToggle: data.tournamentToggle ?? DEFAULTS.tournamentToggle,
        };
        cachedFlags = merged;
        setFlags(merged);
      })
      .catch(() => {});
  }, []);

  return flags;
}
