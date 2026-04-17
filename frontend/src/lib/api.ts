import type { Player, TeamStandings, Game } from '../types';

// Re-export the api service so consumers can import `api` from the same path
// they use for `fetchTournamentData`, `uploadImage`, and `API_URL`.
export { api, setTokenProvider, setRefreshHandler } from './api/index';

// Railway: set VITE_API_URL to your backend URL (e.g. https://backend-xxxx.up.railway.app)
// Local: defaults to '' so relative /api/ paths work with Nginx proxy
export const API_URL = `${import.meta.env.VITE_API_URL || ''}/api`;

export async function fetchTournamentData(tournamentType: '7v7' | 'Flag') {
  const empty = { players: [] as Player[], games: [] as Game[], teams: [] as TeamStandings[] };
  try {
    const [pRes, gRes, tRes] = await Promise.all([
      fetch(`${API_URL}/leaderboard?type=${tournamentType}`).catch(() => null),
      fetch(`${API_URL}/games?type=${tournamentType}`).catch(() => null),
      fetch(`${API_URL}/teams?type=${tournamentType}`).catch(() => null),
    ]);

    // Silently return empty data if any endpoint is unavailable (403/404 = feature disabled)
    const players: Player[] = pRes?.ok ? await pRes.json() : [];
    const games: Game[] = gRes?.ok ? await gRes.json() : [];
    const teams: TeamStandings[] = tRes?.ok ? await tRes.json() : [];
    return { players, games, teams };
  } catch {
    return empty;
  }
}


/**
 * Upload an image file to Railway Bucket storage.
 * Falls back to base64 data URL if bucket is not configured (local dev).
 * Returns the public URL or data URL of the image.
 */
export async function uploadImage(file: File): Promise<string> {
  const token = localStorage.getItem('dtached_token');

  // Client-side validation
  const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'];
  if (!ALLOWED_TYPES.includes(file.type)) {
    throw new Error('Only JPEG, PNG, WEBP, and GIF images are allowed.');
  }
  if (file.size > 5 * 1024 * 1024) {
    throw new Error('Image must be under 5MB.');
  }

  // Try bucket upload first
  try {
    const formData = new FormData();
    formData.append('file', file);

    const res = await fetch(`${API_URL}/uploads/image`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}` },
      body: formData,
    });

    if (res.ok) {
      const data = await res.json();
      // If the URL is a relative proxy path (e.g. /api/files/...), prepend the backend base
      const baseUrl = import.meta.env.VITE_API_URL || '';
      const url = data.url.startsWith('/api/') ? `${baseUrl}${data.url}` : data.url;
      return url;
    }

    // 503 = bucket not configured, fall back to base64
    if (res.status === 503) {
      return fileToBase64(file);
    }

    const err = await res.json().catch(() => ({}));
    throw new Error(err.error || 'Upload failed');
  } catch (e: unknown) {
    // Network error — fall back to base64
    if (e instanceof Error && e.message === 'Upload failed') throw e;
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
