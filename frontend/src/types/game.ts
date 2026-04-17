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
