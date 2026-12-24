import type { RegistrationView, TournamentEvent, EventPackage, EventRegistration, StatDef } from '../../types';
import { request } from './client';

/** An event agenda item (#968) — a non-match schedule entry (time + label). */
export interface AgendaItem {
  id: number;
  startTime: string;
  label: string;
  labelFr?: string;
  location?: string;
  sortOrder?: number;
}

export interface AgendaItemInput {
  startTime: string;
  label: string;
  labelFr?: string;
  location?: string;
  sortOrder?: number;
}

export const eventsApi = {
  getPublished: () =>
    request<TournamentEvent[]>('GET', '/events/published', { noAuth: true }),
  getAll: () =>
    request<TournamentEvent[]>('GET', '/events'),
  getById: (eventId: number) =>
    request<TournamentEvent>('GET', `/events/${eventId}`),
  create: (body: Record<string, unknown>) =>
    request<TournamentEvent>('POST', '/events', { body }),
  update: (eventId: number, body: Record<string, unknown>) =>
    request('PUT', `/events/${eventId}`, { body }),
  delete: (eventId: number) =>
    request('DELETE', `/events/${eventId}`),
  getPackages: (eventId: number) =>
    request('GET', `/events/${eventId}/packages`),
  /** Admin: read an event's agenda items (#968). */
  getAgenda: (eventId: number): Promise<AgendaItem[]> =>
    request<AgendaItem[]>('GET', `/events/${eventId}/agenda`),
  /** Admin: replace an event's full agenda set (#968). */
  setAgenda: (eventId: number, items: AgendaItemInput[]): Promise<AgendaItem[]> =>
    request<AgendaItem[]>('PUT', `/events/${eventId}/agenda`, { body: { items } }),
  /**
   * Returns a typed discriminated union. Consumers should narrow on `kind`:
   *   - 'TEAM': team-owned registration (coach can mutate)
   *   - 'INDIVIDUAL': player's own registration (player can mutate)
   *   - 'TEAM_ASSIGNED': read-only slot inside a coach-owned team reg
   */
  getMyRegistrations: (): Promise<RegistrationView[]> =>
    request<RegistrationView[]>('GET', '/events/my-registrations'),
  registerTeam: (eventId: number, body: Record<string, unknown>) =>
    request<EventRegistration>('POST', `/events/${eventId}/register`, { body }),
  updateTeamRegistration: (eventId: number, body: Record<string, unknown>) =>
    request<EventRegistration>('PUT', `/events/${eventId}/register`, { body }),
  getTeamRegistrations: (teamId: number) =>
    request<EventRegistration[]>('GET', `/events/team/${teamId}/registrations`),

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
    request<EventPackage[]>('GET', `/events/${eventId}/packages/team`),
  registerPlayer: (eventId: number, body: Record<string, unknown>) =>
    request('POST', `/events/${eventId}/register/player`, { body }),

  // Stat leaders (E.8) — public per-event leaderboards
  getStatLeaders: (eventId: number) =>
    request('GET', `/public/events/${eventId}/stat-leaders`, { noAuth: true }),
  getStatLeadersBySlug: (slug: string) =>
    request('GET', `/public/events/slug/${slug}/stat-leaders`, { noAuth: true }),

  // Single-stat leaders (E.4 / #758) — filterable PLAYER|TEAM, paginated.
  getLeaders: (
    eventId: number,
    params: { stat: string; type?: 'PLAYER' | 'TEAM'; limit?: number },
  ) => {
    const qs = new URLSearchParams();
    qs.set('stat', params.stat);
    if (params.type) qs.set('type', params.type);
    if (params.limit) qs.set('limit', String(params.limit));
    return request('GET', `/public/events/${eventId}/leaders?${qs.toString()}`, { noAuth: true });
  },

  // Top performers (E.12 / #862) — union of stat leaders + awards per player.
  getTopPerformers: (eventId: number, limit = 20) =>
    request('GET', `/public/events/${eventId}/top-performers?limit=${limit}`, { noAuth: true }),

  // Awards — public list (E.10 / E.12).
  getPublicAwards: (eventId: number) =>
    request('GET', `/public/events/${eventId}/awards`, { noAuth: true }),
};

// Per-game player stats (E.2 / #746, E.5 / #763, E.6 / #770).
export const gameStatsApi = {
  definitions: (format?: string) =>
    request<StatDef[]>('GET', '/public/stat-definitions', { noAuth: true, params: { format } }),
  list: (gameId: number) =>
    request('GET', `/games/${gameId}/stats`),
  record: (
    gameId: number,
    body: { playerId: number; statDefinitionId: number; value: number; periodId?: number; reason?: string },
  ) => request('POST', `/games/${gameId}/stats`, { body }),
  update: (gameId: number, statId: number, body: { value: number; reason?: string }) =>
    request('PUT', `/games/${gameId}/stats/${statId}`, { body }),
  delete: (gameId: number, statId: number) =>
    request('DELETE', `/games/${gameId}/stats/${statId}`),
};

// Awards admin (E.10 / #835, E.11 / #851).
export const awardsApi = {
  listTypes: () =>
    request('GET', `/awards/types`),
  listByEvent: (eventId: number) =>
    request('GET', `/admin/events/${eventId}/awards`),
  create: (
    eventId: number,
    body: { awardType: string; playerId: number; gameId?: number; divisionId?: number; notes?: string },
  ) => request('POST', `/admin/events/${eventId}/awards`, { body }),
  revoke: (eventId: number, awardId: number) =>
    request('DELETE', `/admin/events/${eventId}/awards/${awardId}`),
};
