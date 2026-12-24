/** Matches GameDTO.java */
export interface Game {
  id: number;
  homeTeam: string;
  awayTeam: string;
  homeTeamId: number;
  awayTeamId: number;
  field: string;
  type: '7v7' | 'Flag';
  startTime: string;
  status: string;
  homeScore: number;
  awayScore: number;
  gameDate?: string;
  possessionTeamId?: number;
  currentDown?: number;
  distance?: string;
  yardLine?: string;
  streamUrl?: string;
}

/**
 * Matches PublicGameResponse.java — the narrow public scoreboard shape
 * returned by GET /api/public/games/{id} and the C.14 SSE stream.
 * lastUpdatedAt powers client-side staleness checks; lastScoredAt is
 * only bumped when the scoreline actually changed.
 */
export interface PublicGame {
  id: number;
  homeTeam: string | null;
  awayTeam: string | null;
  homeTeamId: number | null;
  awayTeamId: number | null;
  field: string | null;
  type: string | null;
  startTime: string | null;
  status: string | null;
  homeScore: number | null;
  awayScore: number | null;
  possessionTeamId?: number | null;
  currentDown?: number | null;
  distance?: string | null;
  yardLine?: string | null;
  period?: number | null;
  periodFormat?: 'TWO_HALVES' | 'FOUR_QUARTERS' | null;
  maxPeriods?: number | null;
  periodDurationSeconds?: number | null;
  clockSeconds?: number | null;
  isClockRunning?: boolean | null;
  lastScoredAt?: string | null;
  lastUpdatedAt?: string | null;
}

export interface Field {
  id: number;
  name: string;
  location?: string;
  capacity?: number;
  surfaceType?: string;
}

export interface Division {
  id: number;
  name: string;
  nameFr?: string;
  description?: string;
  maxTeams?: number;
  ageGroup?: string;
}

export interface StatDef {
  id: number;
  code: string;
  label: string;
  sportFormat: string | null;
  side: string | null;
}
