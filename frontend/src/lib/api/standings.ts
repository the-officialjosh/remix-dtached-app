import { request } from './client';

/**
 * Single row of a public standings table. Mirrors backend
 * {@code StandingsRowDTO}. Issue #748 — Tournament v2 B.5.
 */
export interface StandingsRow {
  rank: number;
  teamId: number;
  teamName: string;
  wins: number;
  losses: number;
  ties: number;
  gamesPlayed: number;
  pointsFor: number;
  pointsAgainst: number;
  pointsDifferential: number;
  tournamentPoints: number;
  /** Backend ships BigDecimal as a JSON string or number — keep it loose. */
  winPct: string | number;
  seed: number | null;
}

/**
 * One division's slice of the standings. Named divisions come first;
 * entries with no division land in a trailing bucket with
 * {@code divisionId = null} and {@code divisionName = null}.
 */
export interface DivisionStandings {
  divisionId: number | null;
  divisionName: string | null;
  entries: StandingsRow[];
}

/**
 * Top-level response from {@code GET /api/public/standings}.
 */
export interface PublicStandingsResponse {
  eventId: number;
  eventName: string;
  updatedAt: string | null;
  divisions: DivisionStandings[];
}

export const standingsApi = {
  /**
   * Fetch public standings for an event. Omit {@code eventId} to fall back
   * to the most-recently-updated published event; the backend returns 404
   * {@code no_published_event} when no event is available.
   */
  getStandings: (eventId?: number): Promise<PublicStandingsResponse> =>
    request<PublicStandingsResponse>('GET', '/public/standings', {
      params: eventId !== undefined ? { eventId } : undefined,
      noAuth: true,
    }),
};
