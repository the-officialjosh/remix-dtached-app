import type { RegistrationView } from '../../types';
import { request } from './client';

export const eventsApi = {
  getPublished: () =>
    request('GET', '/events/published', { noAuth: true }),
  getAll: () =>
    request('GET', '/events'),
  getById: (eventId: number) =>
    request('GET', `/events/${eventId}`),
  create: (body: Record<string, unknown>) =>
    request('POST', '/events', { body }),
  update: (eventId: number, body: Record<string, unknown>) =>
    request('PUT', `/events/${eventId}`, { body }),
  delete: (eventId: number) =>
    request('DELETE', `/events/${eventId}`),
  getPackages: (eventId: number) =>
    request('GET', `/events/${eventId}/packages`),
  /**
   * Returns a typed discriminated union. Consumers should narrow on `kind`:
   *   - 'TEAM': team-owned registration (coach can mutate)
   *   - 'INDIVIDUAL': player's own registration (player can mutate)
   *   - 'TEAM_ASSIGNED': read-only slot inside a coach-owned team reg
   */
  getMyRegistrations: (): Promise<RegistrationView[]> =>
    request<RegistrationView[]>('GET', '/events/my-registrations'),
  registerTeam: (eventId: number, body: Record<string, unknown>) =>
    request('POST', `/events/${eventId}/register`, { body }),
  updateTeamRegistration: (eventId: number, body: Record<string, unknown>) =>
    request('PUT', `/events/${eventId}/register`, { body }),
  getTeamRegistrations: (teamId: number) =>
    request('GET', `/events/team/${teamId}/registrations`),

  // Divisions
  addDivision: (eventId: number, body: Record<string, unknown>) =>
    request('POST', `/events/${eventId}/divisions`, { body }),
  deleteDivision: (divisionId: number) =>
    request('DELETE', `/events/divisions/${divisionId}`),

  // Fields
  addField: (eventId: number, body: Record<string, unknown>) =>
    request('POST', `/events/${eventId}/fields`, { body }),
  deleteField: (fieldId: number) =>
    request('DELETE', `/events/fields/${fieldId}`),

  // Packages
  addPackage: (eventId: number, body: Record<string, unknown>) =>
    request('POST', `/events/${eventId}/packages`, { body }),
  updatePackage: (packageId: number, body: Record<string, unknown>) =>
    request('PUT', `/events/packages/${packageId}`, { body }),
  deletePackage: (packageId: number) =>
    request('DELETE', `/events/packages/${packageId}`),

  // Registration status
  updateRegistrationStatus: (regId: number, body: { status: string }) =>
    request('PUT', `/events/registrations/${regId}/status`, { body }),
  updatePlayerRegistrationStatus: (regId: number, body: { status: string }) =>
    request('PUT', `/events/player-registrations/${regId}/status`, { body }),
  getTeamPackages: (eventId: number) =>
    request('GET', `/events/${eventId}/packages/team`),
  registerPlayer: (eventId: number, body: Record<string, unknown>) =>
    request('POST', `/events/${eventId}/register/player`, { body }),

  // Stat leaders (E.8) — public per-event leaderboards
  getStatLeaders: (eventId: number) =>
    request('GET', `/public/events/${eventId}/stat-leaders`, { noAuth: true }),
  getStatLeadersBySlug: (slug: string) =>
    request('GET', `/public/events/slug/${slug}/stat-leaders`, { noAuth: true }),
};
