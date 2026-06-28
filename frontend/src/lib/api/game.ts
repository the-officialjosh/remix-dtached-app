import { request } from './client';
import type { ScheduleFieldRef } from './schedule';

/**
 * Types + client for the A.7 (#729) game-detail endpoints:
 *
 *   GET /api/public/games/{id}        — public scoreboard detail
 *   GET /api/admin/games/{id}         — admin detail with notes + timeline
 *
 * Mirrors backend {@code PublicGameResponse} / {@code AdminGameDetailResponse}.
 */

export interface PublicGameStatusHistoryEntry {
  id: number;
  from?: string;
  to: string;
  changedAt: string;
  changedByName?: string;
  reason?: string;
}

export interface PublicGameDetail {
  id: number;
  homeTeam?: string;
  awayTeam?: string;
  homeTeamId?: number;
  awayTeamId?: number;
  field?: string;
  /**
   * A.8 follow-up (#918) — structured venue+field summary. Null for legacy
   * games that only carry the free-form {@link field} string.
   */
  fieldDetail?: ScheduleFieldRef;
  type?: string;
  startTime?: string;
  status?: string;
  homeScore?: number;
  awayScore?: number;
  possessionTeamId?: number;
  currentDown?: number;
  distance?: string;
  yardLine?: string;
  period?: number;
  clockSeconds?: number;
  lastScoredAt?: string;
  lastUpdatedAt?: string;
  statusHistory?: PublicGameStatusHistoryEntry[];
}

export interface AdminGameStatusHistoryEntry extends PublicGameStatusHistoryEntry {
  changedByUserId?: number;
}

export interface AdminGameDetail extends Omit<PublicGameDetail, 'statusHistory'> {
  roundLabel?: string;
  gameNumber?: number;
  divisionId?: number;
  divisionName?: string;
  notes?: string;
  isForfeit?: boolean;
  forfeitTeamId?: number;
  statusHistory?: AdminGameStatusHistoryEntry[];
}

export const gamesApi = {
  /** Fetch public game detail including status timeline. */
  getPublic: (id: number): Promise<PublicGameDetail> =>
    request<PublicGameDetail>('GET', `/public/games/${id}`, { noAuth: true }),
};

/**
 * Partial-update payload for PATCH /admin/games/{id} (A.9 / #731).
 *
 * All fields optional. Semantics mirror the backend
 * {@code AdminGamePatchRequest}:
 *   • {@code roundLabel} / {@code notes}: empty string clears, null/missing leaves unchanged.
 *   • {@code gameNumber} / {@code startTime} / {@code fieldId}: null/missing leaves unchanged.
 *     Clearing those is not supported by this endpoint.
 */
export interface AdminGamePatchRequest {
  roundLabel?: string;
  gameNumber?: number;
  notes?: string;
  /** ISO-8601 local datetime (no timezone), e.g. {@code "2026-06-27T11:00:00"}. */
  startTime?: string;
  fieldId?: number;
}

/**
 * Payload for POST /api/events/{eventId}/games/{gameId}/score-correction
 * (C.11 / #805). Client generates a fresh {@code idempotencyKey} per
 * user-initiated correction; retries with the same key are guaranteed
 * not to double-apply.
 */
export interface ScoreCorrectionRequest {
  playId?: number;
  newHomeScore: number;
  newAwayScore: number;
  reason: string;
  idempotencyKey: string;
}

export interface ScoreCorrectionResponse {
  correctionId: number;
  gameId: number;
  playId?: number;
  previousHomeScore: number;
  previousAwayScore: number;
  newHomeScore: number;
  newAwayScore: number;
  reason: string;
  correctedByUserId: number;
  correctedAt: string;
  idempotentReplay: boolean;
}

export const scoreCorrectionsApi = {
  apply: (
    eventId: number,
    gameId: number,
    body: ScoreCorrectionRequest,
  ): Promise<ScoreCorrectionResponse> =>
    request<ScoreCorrectionResponse>(
      'POST',
      `/events/${eventId}/games/${gameId}/score-correction`,
      { body: body as unknown as Record<string, unknown> },
    ),
};

export const adminGamesApi = {
  /** Fetch admin game detail including admin-only notes and full timeline. */
  getDetail: (id: number): Promise<AdminGameDetail> =>
    request<AdminGameDetail>('GET', `/admin/games/${id}`),

  /** Partial update — see {@link AdminGamePatchRequest}. */
  patch: (id: number, body: AdminGamePatchRequest): Promise<AdminGameDetail> =>
    request<AdminGameDetail>('PATCH', `/admin/games/${id}`, {
      body: body as unknown as Record<string, unknown>,
    }),

  /** Admin score override (#974): set home/away score + status (e.g. FINAL). */
  score: (id: number, body: { homeScore: number; awayScore: number; status?: string }): Promise<unknown> =>
    request('POST', `/admin/games/${id}/score`, { body }),
};
