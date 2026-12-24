import type { Player, Team, FreeAgent, PendingInvite, TeamJoinRequest } from '../../types';
import { request } from './client';

/**
 * Cache config for `players.getMe()`. The current-user record changes rarely during a
 * session (join/leave team, profile update), so a 30s TTL with a 10s SWR window keeps
 * the UI snappy while still refreshing opportunistically. Mutations that touch the
 * current player should call `invalidateCache('/players/me')`.
 */
const ME_CACHE = { ttlMs: 30_000, staleMs: 10_000 };

/** Player fields returned by UserProfileDTO, also available before registration. */
interface UserProfile {
  firstName: string;
  lastName: string;
  position?: string | null;
  height?: string | null;
  weight?: string | null;
  city?: string | null;
  province?: string | null;
  dob?: string | null;
  gender?: string | null;
}

export const profileApi = {
  get: () =>
    request<UserProfile>('GET', '/my/profile'),
  update: (body: Record<string, unknown>) =>
    request<UserProfile>('PUT', '/my/profile', { body }),
};

export const playersApi = {
  register: (body: Record<string, unknown>) =>
    request('POST', '/players/register', { body }),
  getMe: () =>
    request<Player>('GET', '/players/me', { cache: ME_CACHE }),
  getByTag: (tag: string) =>
    request('GET', `/players/by-tag/${tag}`),
  getFreeAgents: (params?: { position?: string; includeUnverified?: boolean; division?: string }) =>
    request<FreeAgent[]>('GET', '/free-agents', { params }),
  verify: (body: Record<string, unknown>) =>
    request('POST', '/players/verify', { body }),
  updateFreeAgentStatus: (body: { openToOffers: boolean }) =>
    request('PUT', '/players/me/free-agent', { body }),
  getMyTeam: () =>
    request<Team>('GET', '/players/my-team'),
  updateFreeAgentVisibility: (body: { visible: boolean }) =>
    request('PUT', '/players/me/free-agent-visibility', { body }),
  updateDivision: (playerId: number, body: { divisionId: number }) =>
    request('PUT', `/players/${playerId}/division`, { body }),
  updateActiveCardTier: (body: { tier: number }) =>
    request('PATCH', '/players/me/active-card-tier', { body }),
};

export const scoutingApi = {
  getBySlug: (slug: string) =>
    request('GET', `/public/scouting/${encodeURIComponent(slug)}`, { noAuth: true }),
};

export const meApi = {
  setAccountType: (body: { accountType: string }) =>
    request('POST', '/me/account-type', { body }),
  pendingInvites: () =>
    request<PendingInvite[]>('GET', '/me/pending-invites'),
  teams: () =>
    request('GET', '/me/teams'),
};

export interface PendingMembership {
  id: number;
  type: 'player' | 'coach';
  firstName: string;
  lastName: string;
  role: string | null;
}

export const membershipApi = {
  pending: (teamId: number) =>
    request<PendingMembership[]>('GET', `/membership/teams/${teamId}/pending`),
  approvePlayer: (id: number) =>
    request('POST', `/membership/player/${id}/approve`),
  rejectPlayer: (id: number) =>
    request('POST', `/membership/player/${id}/reject`),
  approveCoach: (id: number) =>
    request('POST', `/membership/coach/${id}/approve`),
  rejectCoach: (id: number) =>
    request('POST', `/membership/coach/${id}/reject`),
};

export const matchingApi = {
  teamInterestInPlayer: (teamId: number, playerId: number) =>
    request('POST', `/interests/team/${teamId}/player/${playerId}`),
  playerInterestInTeam: (teamId: number) =>
    request('POST', `/interests/player/team/${teamId}`),
  getMyInterests: () =>
    request('GET', '/interests/my'),
  getTeamInterests: (teamId: number) =>
    request<TeamJoinRequest[]>('GET', `/interests/team/${teamId}`),
};

export const transfersApi = {
  request: (body: { teamTag: string }) =>
    request('POST', '/transfers', { body }),
};

export const contactApi = {
  submitTeamInterest: (body: Record<string, unknown>) =>
    request('POST', '/contact/team-interest', { body, noAuth: true }),
  submitSupport: (body: Record<string, unknown>) =>
    request('POST', '/contact/support', { body, noAuth: true }),
};
