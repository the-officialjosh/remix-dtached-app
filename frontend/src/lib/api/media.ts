import { request } from './client';

export const mediaApi = {
  getGallery: () =>
    request('GET', '/media/gallery', { noAuth: true }),
  getByEvent: (eventId: number) =>
    request('GET', '/media', { params: { event_id: eventId }, noAuth: true }),
  getByPlayer: (playerId: number) =>
    request('GET', '/media', { params: { player_id: playerId } }),
  getByTeam: (teamId: number) =>
    request('GET', '/media', { params: { team_id: teamId } }),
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
};

export const uploadsApi = {
  image: (formData: FormData) =>
    request<{ url: string }>('POST', '/uploads/image', { formData }),
};
