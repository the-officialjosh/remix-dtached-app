import { request } from './client';

export const teamsApi = {
  list: (params?: { type?: string }) =>
    request('GET', '/teams', { params, noAuth: true }),
  getDivisions: (teamId: number) =>
    request('GET', `/teams/${teamId}/divisions`),
  createDivision: (teamId: number, body: Record<string, unknown>) =>
    request('POST', `/teams/${teamId}/divisions`, { body }),
  deleteDivision: (teamId: number, divisionId: number) =>
    request('DELETE', `/teams/${teamId}/divisions/${divisionId}`),
  getPlayers: (teamId: number) =>
    request('GET', `/teams/${teamId}/players`),
  getStaff: (teamId: number) =>
    request('GET', `/teams/${teamId}/staff`),
};

export const divisionsApi = {
  getCoaches: (divisionId: number) =>
    request('GET', `/divisions/${divisionId}/coaches`),
  getPlayers: (divisionId: number) =>
    request('GET', `/divisions/${divisionId}/players`),
};

export const coachApi = {
  getMyTeam: () =>
    request('GET', '/my/team'),
  getMyTeamById: (teamId: number) =>
    request('GET', `/my/team/${teamId}`),
  updateTeam: (body: Record<string, unknown>) =>
    request('PUT', '/my/team', { body }),
  getPaymentSummary: () =>
    request('GET', '/my/team/payment-summary'),
  getPaymentDashboard: () =>
    request('GET', '/my/coach/payments/dashboard'),
  getTeamRegistrationsWithPayments: (teamId: number, paymentStatus?: string) =>
    request('GET', `/my/coach/teams/${teamId}/registrations`, {
      params: paymentStatus ? { paymentStatus } : undefined,
    }),
  lockRoster: () =>
    request('PUT', '/my/team/roster/lock'),
  unlockRoster: () =>
    request('PUT', '/my/team/roster/unlock'),
  confirmJersey: (body: { playerId: number }) =>
    request('POST', '/players/confirm-jersey', { body }),
  sendTeamRequest: (playerId: number) =>
    request('POST', `/team-requests/${playerId}`),
  getMyRequests: () =>
    request('GET', '/my/requests'),
  acceptRequest: (id: number) =>
    request('PUT', `/team-requests/${id}/accept`),
  rejectRequest: (id: number) =>
    request('PUT', `/team-requests/${id}/reject`),
  removePlayer: (playerId: number) =>
    request('DELETE', `/my/team/players/${playerId}`),
  getTeamRequests: () =>
    request('GET', '/my/team/requests'),
  approveTeamRequest: (id: number) =>
    request('PUT', `/my/team/requests/${id}/approve`),
  rejectTeamRequest: (id: number) =>
    request('PUT', `/my/team/requests/${id}/reject`),
  updatePlayerProfile: (playerId: number, body: Record<string, unknown>) =>
    request('PUT', `/my/team/players/${playerId}/football-profile`, { body }),
  getStaff: () =>
    request('GET', '/my/team/staff'),
  updateStaffRole: (staffId: number, body: { role: string }) =>
    request('PUT', `/my/team/staff/${staffId}/role`, { body }),
  removeStaff: (staffId: number) =>
    request('DELETE', `/my/team/staff/${staffId}`),
  promoteHeadCoach: (staffId: number) =>
    request('PUT', `/my/team/staff/${staffId}/promote-head-coach`),
  archiveTeam: () =>
    request('PUT', '/my/team/archive'),
  getMyTeams: () =>
    request<Array<{ id: number; name: string; teamTag?: string | null; city?: string | null; logoUrl?: string | null; role: string }>>('GET', '/my/teams'),
  getManagedDivisions: (teamId: number) =>
    request('GET', '/coach/managed-divisions', { params: { teamId } }),
  updateManagedDivisions: (body: Record<string, unknown>) =>
    request('PUT', '/coach/managed-divisions', { body }),
  getStaffManagedDivisions: (staffId: number) =>
    request('GET', `/staff/${staffId}/managed-divisions`),
  updateStaffManagedDivisions: (staffId: number, body: Record<string, unknown>) =>
    request('PUT', `/staff/${staffId}/managed-divisions`, { body }),
};

export const coachApplicationsApi = {
  apply: (body: Record<string, unknown>) =>
    request('POST', '/coach-applications', { body }),
  getMyApplication: () =>
    request('GET', '/coach-applications/me'),
  submitPublic: (body: Record<string, unknown>) =>
    request('POST', '/coach-applications/public', { body, noAuth: true }),
};

export const invitesApi = {
  create: (teamId: number) =>
    request('POST', `/teams/${teamId}/invite`),
  accept: (code: string) =>
    request('GET', `/invites/${code}/accept`),
  list: (teamId: number) =>
    request('GET', `/teams/${teamId}/invites`),
  revoke: (teamId: number, inviteId: number) =>
    request('PUT', `/teams/${teamId}/invites/${inviteId}/revoke`),
  getInfo: (code: string) =>
    request('GET', `/invites/info/${code}`, { noAuth: true }),
  redeem: (code: string, body?: Record<string, unknown>) =>
    request('POST', `/invites/${code}/redeem`, { body }),
  playerAccept: (inviteId: number) =>
    request('POST', `/invites/${inviteId}/player-accept`),
  decline: (inviteId: number) =>
    request('POST', `/invites/${inviteId}/decline`),
};
