import { request } from './client';

/**
 * Types + client for {@code GET /api/public/events/{id}/schedule}. Mirrors
 * backend {@code PublicScheduleResponse}. Issue #726 — Tournament v2 A.4.
 */

export interface ScheduleTeamRef {
  id: number;
  name: string;
  logo?: string;
}

/**
 * A.8 follow-up (#918) — schedule + game-detail wires now expose field
 * condition / weather / venue summary projected from the Field.venue chain.
 * All new fields are optional so legacy free-form field rows still parse.
 */
export type ScheduleFieldCondition = 'EXCELLENT' | 'GOOD' | 'FAIR' | 'POOR';

export interface ScheduleVenueRef {
  id: number;
  name: string;
  location?: string;
  capacity?: number;
  amenities?: Record<string, boolean>;
}

export interface ScheduleFieldRef {
  id?: number;
  name: string;
  location?: string;
  fieldNumber?: number;
  condition?: ScheduleFieldCondition;
  weatherTempCelsius?: number;
  weatherHumidityPct?: number;
  /** ISO-8601 server timestamp for the last condition/weather write. */
  lastConditionUpdateAt?: string;
  venue?: ScheduleVenueRef;
}

export interface ScheduleDivisionRef {
  id: number;
  name: string;
}

export interface PublicScheduleGame {
  id: number;
  startTime: string;
  status: string;
  homeScore?: number;
  awayScore?: number;
  roundLabel?: string;
  gameNumber?: number;
  /** Admin notes — truncated client-side on the public card (A.9 / #731). */
  notes?: string;
  homeTeam?: ScheduleTeamRef;
  awayTeam?: ScheduleTeamRef;
  field?: ScheduleFieldRef;
  division?: ScheduleDivisionRef;
}

/** A non-match agenda entry (Registration, Media Day, a 1on1 competition, …). #968 */
export interface PublicAgendaItem {
  id: number;
  startTime: string;
  label: string;
  labelFr?: string;
  location?: string;
}

export interface ScheduleDay {
  date: string;
  games: PublicScheduleGame[];
  /** Non-match agenda entries for the day (#968), ordered by start time. */
  agenda?: PublicAgendaItem[];
}

export interface PublicScheduleResponse {
  eventId: number;
  eventName: string;
  days: ScheduleDay[];
}

export const scheduleApi = {
  /** Fetch public schedule grouped by day for a tournament event. */
  getSchedule: (eventId: number): Promise<PublicScheduleResponse> =>
    request<PublicScheduleResponse>('GET', `/public/events/${eventId}/schedule`, {
      noAuth: true,
    }),
};
