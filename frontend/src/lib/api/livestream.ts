import { request } from './client';

export type LivestreamProvider = 'YOUTUBE' | 'TWITCH' | 'VIMEO' | 'CUSTOM';
export type LivestreamStatus = 'SCHEDULED' | 'LIVE' | 'ENDED';

export interface Livestream {
  id: number;
  gameId: number | null;
  eventId: number | null;
  provider: LivestreamProvider;
  url: string;
  title: string | null;
  startsAt: string | null;
  isLive: boolean;
  status: LivestreamStatus;
  createdAt: string;
  updatedAt: string;
}

export interface UpsertLivestreamPayload {
  gameId?: number;
  eventId?: number;
  provider: LivestreamProvider;
  url: string;
  title?: string;
  startsAt?: string;
  isLive?: boolean;
}

export const livestreamsApi = {
  live: () =>
    request<Livestream[]>('GET', '/livestreams/live', { noAuth: true }),
  byGame: (gameId: number) =>
    request<Livestream[]>('GET', `/livestreams/game/${gameId}`, { noAuth: true }),
  byEvent: (eventId: number) =>
    request<Livestream[]>('GET', `/livestreams/event/${eventId}`, { noAuth: true }),
};

export const adminLivestreamsApi = {
  create: (body: UpsertLivestreamPayload) =>
    request<Livestream>('POST', '/admin/livestreams', { body: body as unknown as Record<string, unknown> }),
  update: (id: number, body: UpsertLivestreamPayload) =>
    request<Livestream>('PUT', `/admin/livestreams/${id}`, { body: body as unknown as Record<string, unknown> }),
  delete: (id: number) =>
    request('DELETE', `/admin/livestreams/${id}`),
  transitionStatus: (id: number, status: LivestreamStatus) =>
    request<Livestream>('PUT', `/admin/livestreams/${id}/status`, {
      body: { status },
    }),
};
