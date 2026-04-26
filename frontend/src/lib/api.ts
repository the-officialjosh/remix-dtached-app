import type { Player, TeamStandings, Game } from '../types';
import { API_URL } from './api/config';
import { uploadsApi } from './api/media';

// Re-export the api service so consumers can import `api` from the same path
// they use for `fetchTournamentData`, `uploadImage`, and `API_URL`.
export { api, setTokenProvider, setRefreshHandler, invalidateCache, clearCache } from './api/index';
export { API_URL };

export async function fetchTournamentData(tournamentType: '7v7' | 'Flag') {
  const empty = { players: [] as Player[], games: [] as Game[], teams: [] as TeamStandings[] };
  try {
    // Note: the global /leaderboard endpoint was removed in v2.0.0 — leaderboards
    // are now per-event (/api/public/events/{id}/leaders). The dashboard player
    // strip falls back to an empty list; populated views live on event pages.
    const [gRes, tRes] = await Promise.all([
      fetch(`${API_URL}/games?type=${tournamentType}`).catch(() => null),
      fetch(`${API_URL}/teams?type=${tournamentType}`).catch(() => null),
    ]);

    // Silently return empty data if any endpoint is unavailable (403/404 = feature disabled)
    const games: Game[] = gRes?.ok ? await gRes.json() : [];
    const teams: TeamStandings[] = tRes?.ok ? await tRes.json() : [];
    return { players: [] as Player[], games, teams };
  } catch {
    return empty;
  }
}


/**
 * Upload an image file to Railway Bucket storage.
 * Falls back to base64 data URL if bucket is not configured (local dev / 503).
 * Returns the public URL or data URL of the image.
 *
 * Uses uploadsApi.image() so the request goes through the shared `request`
 * function and honours any setTokenProvider override (e.g. React Native
 * AsyncStorage) rather than reading localStorage directly.
 */
export async function uploadImage(file: File): Promise<string> {
  // Client-side validation
  const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'];
  if (!ALLOWED_TYPES.includes(file.type)) {
    throw new Error('Only JPEG, PNG, WEBP, and GIF images are allowed.');
  }
  if (file.size > 5 * 1024 * 1024) {
    throw new Error('Image must be under 5MB.');
  }

  // Try bucket upload first via the shared request helper (honours setTokenProvider)
  try {
    const formData = new FormData();
    formData.append('file', file);

    const data = await uploadsApi.image(formData);
    // If the URL is a relative proxy path (e.g. /api/files/...), prepend the backend base
    const baseUrl = import.meta.env.VITE_API_URL || '';
    const url = data.url.startsWith('/api/') ? `${baseUrl}${data.url}` : data.url;
    return url;
  } catch (e: unknown) {
    const err = e as { status?: number };

    // 503 = bucket not configured, fall back to base64 (local dev).
    if (err.status === 503) return fileToBase64(file);

    // Surface any other HTTP error (4xx/5xx) so the UI can show it.
    if (err.status && err.status >= 400) throw e;

    // No status → network/connectivity error → fall back to base64.
    return fileToBase64(file);
  }
}

function fileToBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onloadend = () => resolve(reader.result as string);
    reader.onerror = reject;
    reader.readAsDataURL(file);
  });
}
