/**
 * Admin venue + venue-scoped field API. Tournament v2 — A.8 (#730).
 * Mirrors AdminVenueController and AdminFieldController on the backend.
 */
import { request } from './client';
import type {
  Venue,
  VenueCreateInput,
  VenueUpdateInput,
  VenueField,
  VenueFieldCreateInput,
  VenueFieldUpdateInput,
  FieldBulkConditionInput,
} from '../../types/venue';

export const adminVenuesApi = {
  list: () => request<Venue[]>('GET', '/admin/venues'),
  get: (id: number) => request<Venue>('GET', `/admin/venues/${id}`),
  create: (body: VenueCreateInput) =>
    request<Venue>('POST', '/admin/venues', { body: { ...body } }),
  update: (id: number, body: VenueUpdateInput) =>
    request<Venue>('PATCH', `/admin/venues/${id}`, { body: { ...body } }),
  delete: (id: number) => request<void>('DELETE', `/admin/venues/${id}`),
};

export const adminFieldsApi = {
  listByVenue: (venueId: number) =>
    request<VenueField[]>('GET', '/admin/fields', { params: { venueId } }),
  get: (id: number) => request<VenueField>('GET', `/admin/fields/${id}`),
  create: (body: VenueFieldCreateInput) =>
    request<VenueField>('POST', '/admin/fields', { body: { ...body } }),
  update: (id: number, body: VenueFieldUpdateInput) =>
    request<VenueField>('PATCH', `/admin/fields/${id}`, { body: { ...body } }),
  delete: (id: number) => request<void>('DELETE', `/admin/fields/${id}`),
  bulkCondition: (body: FieldBulkConditionInput) =>
    request<VenueField[]>('PATCH', '/admin/fields/bulk', { body: { ...body } }),
};
