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

export interface ScheduleFieldRef {
  id?: number;
  name: string;
  location?: string;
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

export interface ScheduleDay {
  date: string;
  games: PublicScheduleGame[];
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
