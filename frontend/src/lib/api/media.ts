import type { PublicGame, Media } from '../../types';
import { request } from './client';
import { API_URL } from './config';
import type { CacheOptions } from './cache';
import type { PublicSponsor } from '../../types/sponsorPlacement';

export interface PublicMediaCard {
  id: number;
  url: string;
  type: string;
  album: string | null;
  caption: string | null;
  publishedAt: string | null;
}

export interface PublicMediaPage {
  content: PublicMediaCard[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export const mediaApi = {
  getGallery: () =>
    request('GET', '/media/gallery', { noAuth: true }),
  getByEvent: (eventId: number) =>
    request('GET', '/media', { params: { event_id: eventId }, noAuth: true }),
  getByPlayer: (playerId: number) =>
    request<Media[]>('GET', '/media', { params: { player_id: playerId } }),
  getByTeam: (teamId: number) =>
    request<Media[]>('GET', '/media', { params: { team_id: teamId } }),
};

export const publicApi = {
  leaderboard: (params?: { type?: string }) =>
    request('GET', '/leaderboard', { params, noAuth: true }),
  games: (params?: { type?: string }) =>
    request('GET', '/games', { params, noAuth: true }),
  media: () =>
    request('GET', '/media', { noAuth: true }),
  featureFlags: () =>
    request('GET', '/settings/features', { noAuth: true }),
  event: (slug: string) =>
    request('GET', `/public/events/${encodeURIComponent(slug)}`, { noAuth: true }),
  team: (slug: string) =>
    request('GET', `/public/teams/${encodeURIComponent(slug)}`, { noAuth: true }),
  player: (slug: string) =>
    request('GET', `/public/players/${encodeURIComponent(slug)}`, { noAuth: true }),
  /** Scoreboard read for a single game (plan C.3 / #745). */
  game: (gameId: number): Promise<PublicGame> =>
    request<PublicGame>('GET', `/public/games/${gameId}`, { noAuth: true }),
  /**
   * Absolute URL for the game's SSE stream (plan C.14 / #824). Callers pass
   * this to {@link EventSource} — we don't wrap because EventSource has its
   * own lifecycle (close/reconnect) the caller needs to manage directly.
   */
  streamGameUrl: (gameId: number): string =>
    `${API_URL}/public/games/${gameId}/stream`,
  // Sponsor placements for a public event page (J.3 — #820)
  listEventSponsors: (eventSlug: string, cache?: CacheOptions) =>
    request<PublicSponsor[]>('GET', `/public/events/${eventSlug}/sponsors`, {
      noAuth: true,
      ...(cache ? { cache } : {}),
    }),
  /** Team rankings for a scope (plan F.2 / issue #750). */
  teamRankings: (params: {
    scopeType?: string;
    scopeRef: string;
    season?: number;
    limit?: number;
  }) =>
    request('GET', '/public/rankings/teams', { params, noAuth: true }),
  /** Player rankings for a scope (plan F.3 / issue #755; F.4 filters / #759). */
  playerRankings: (params: {
    scopeType?: string;
    scopeRef: string;
    season?: number;
    teamId?: number;
    position?: string;
    limit?: number;
  }) =>
    request('GET', '/public/rankings/players', { params, noAuth: true }),

  eventMedia: (slug: string, page = 0, size = 20) =>
    request<PublicMediaPage>('GET', `/public/events/${encodeURIComponent(slug)}/media`, {
      params: { page, size },
      noAuth: true,
    }),
  teamMedia: (slug: string, page = 0, size = 20) =>
    request<PublicMediaPage>('GET', `/public/teams/${encodeURIComponent(slug)}/media`, {
      params: { page, size },
      noAuth: true,
    }),
  playerMedia: (slug: string, page = 0, size = 20) =>
    request<PublicMediaPage>('GET', `/public/players/${encodeURIComponent(slug)}/media`, {
      params: { page, size },
      noAuth: true,
    }),
};

export const uploadsApi = {
  image: (formData: FormData) =>
    request<{ url: string }>('POST', '/uploads/image', { formData }),
};
