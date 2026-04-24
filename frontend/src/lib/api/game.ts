import { request } from './client';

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

export const adminGamesApi = {
  /** Fetch admin game detail including admin-only notes and full timeline. */
  getDetail: (id: number): Promise<AdminGameDetail> =>
    request<AdminGameDetail>('GET', `/admin/games/${id}`),
};
