import type { Player, TeamStandings, Game } from '../types';

// Railway: set VITE_API_URL to your backend URL (e.g. https://backend-xxxx.up.railway.app)
// Local: defaults to '' so relative /api/ paths work with Nginx proxy
export const API_URL = `${import.meta.env.VITE_API_URL || ''}/api`;

export async function fetchTournamentData(tournamentType: '7v7' | 'Flag') {
  try {
    const [pRes, gRes, tRes] = await Promise.all([
      fetch(`${API_URL}/leaderboard?type=${tournamentType}`),
      fetch(`${API_URL}/games?type=${tournamentType}`),
      fetch(`${API_URL}/teams?type=${tournamentType}`)
    ]);

    if (!pRes.ok || !gRes.ok || !tRes.ok) {
      throw new Error(`HTTP error! status: ${pRes.status} ${gRes.status} ${tRes.status}`);
    }

    const players: Player[] = await pRes.json();
    const games: Game[] = await gRes.json();
    const teams: TeamStandings[] = await tRes.json();
    return { players, games, teams };
  } catch (err) {
    console.error("Fetch error:", err);
    return { players: [] as Player[], games: [] as Game[], teams: [] as TeamStandings[] };
  }
}


