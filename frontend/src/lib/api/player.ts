import { request } from './client';

export const profileApi = {
  get: () =>
    request('GET', '/my/profile'),
  update: (body: Record<string, unknown>) =>
    request('PUT', '/my/profile', { body }),
};

export const playersApi = {
  register: (body: Record<string, unknown>) =>
    request('POST', '/players/register', { body }),
  getMe: () =>
    request('GET', '/players/me'),
  getByTag: (tag: string) =>
    request('GET', `/players/by-tag/${tag}`),
  getFreeAgents: (params?: { position?: string; all?: boolean }) =>
    request('GET', '/free-agents', { params }),
  verify: (body: Record<string, unknown>) =>
    request('POST', '/players/verify', { body }),
  updateFreeAgentStatus: (body: { openToOffers: boolean }) =>
    request('PUT', '/players/me/free-agent', { body }),
  getMyTeam: () =>
    request('GET', '/players/my-team'),
  updateFreeAgentVisibility: (body: { visible: boolean }) =>
    request('PUT', '/players/me/free-agent-visibility', { body }),
  updateDivision: (playerId: number, body: { divisionId: number }) =>
    request('PUT', `/players/${playerId}/division`, { body }),
};

export const meApi = {
  setAccountType: (body: { accountType: string }) =>
    request('POST', '/me/account-type', { body }),
  pendingInvites: () =>
    request('GET', '/me/pending-invites'),
  teams: () =>
    request('GET', '/me/teams'),
};

export const membershipApi = {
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
    request('GET', `/interests/team/${teamId}`),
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
