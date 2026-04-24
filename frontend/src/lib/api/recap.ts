import { request } from './client';

export type RecapStatus = 'DRAFT' | 'PUBLISHED';

export interface EventRecap {
  id: number;
  eventId: number | null;
  title: string;
  bodyMarkdown: string;
  status: RecapStatus;
  publishedAt: string | null;
  updatedAt: string;
}

export interface UpdateRecapPayload {
  title?: string;
  bodyMarkdown?: string;
}

export const adminRecapsApi = {
  get: (eventId: number) =>
    request<EventRecap>('GET', `/admin/events/${eventId}/recap`),
  generate: (eventId: number) =>
    request<EventRecap>('POST', `/admin/events/${eventId}/recap/generate`),
  update: (recapId: number, body: UpdateRecapPayload) =>
    request<EventRecap>('PUT', `/admin/recaps/${recapId}`, { body: body as unknown as Record<string, unknown> }),
  publish: (recapId: number) =>
    request<EventRecap>('POST', `/admin/recaps/${recapId}/publish`),
  unpublish: (recapId: number) =>
    request<EventRecap>('POST', `/admin/recaps/${recapId}/unpublish`),
  delete: (recapId: number) =>
    request('DELETE', `/admin/recaps/${recapId}`),
};

export const publicRecapsApi = {
  byEventSlug: (slug: string) =>
    request<EventRecap>('GET', `/public/events/${encodeURIComponent(slug)}/recap`, { noAuth: true }),
};
