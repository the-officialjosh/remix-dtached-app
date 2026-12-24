import type { ReminderType, RecipientGroup } from '../../types/email';
import type {
  PublicGame,
  Team,
  TeamStaffMember,
  AdminPlayer,
  AdminUser,
  CoachApplication,
  ProvisionResult,
  Game,
  TournamentEvent,
  AdminMediaItem,
  PaymentTier,
  EmailHistoryEntry,
  EmailPreview,
  BulkEmailResult,
} from '../../types';
import { request, downloadFile } from './client';
import { API_URL } from './config';
import type { Sponsor, SponsorCreateInput, SponsorUpdateInput } from '../../types/sponsor';
import type {
  SponsorPlacement,
  SponsorPlacementCreateInput,
  SponsorPlacementUpdateInput,
  SponsorSlot,
} from '../../types/sponsorPlacement';
import type {
  SponsorSlotConfig,
  SponsorSlotConfigUpdateInput,
} from '../../types/sponsorSlotConfig';

/**
 * Payload accepted by POST /api/staff/games/{id}/score (plan C.2 / #739).
 * Matches backend StaffGameScoreRequest validation.
 */
export interface StaffScorePayload {
  homeScore: number;
  awayScore: number;
  period?: number;
  clockSeconds?: number;
  status?:
    | 'SCHEDULED'
    | 'LIVE'
    | 'HALFTIME'
    | 'FINAL'
    | 'POSTPONED'
    | 'CANCELLED'
    | 'FORFEIT'
    | 'NO_CONTEST';
  reason?: string;
}

export const GAME_STATUSES: NonNullable<StaffScorePayload['status']>[] = [
  'SCHEDULED',
  'LIVE',
  'HALFTIME',
  'FINAL',
  'POSTPONED',
  'CANCELLED',
  'FORFEIT',
  'NO_CONTEST',
];

export interface ScheduleSlotInput {
  gameId?: number;
  fieldId: number;
  startTime: string;
  durationMinutes?: number;
  homeTeamId: number;
  awayTeamId: number;
  divisionId?: number;
  type?: string;
}

export interface ScheduleConflictDTO {
  gameAId: number;
  gameBId: number;
  fieldId: number;
  overlapStart: string;
  overlapEnd: string;
}

export interface ScheduleSlotResult {
  slotIndex: number;
  gameId: number;
  action: 'CREATED' | 'UPDATED';
}

export interface BulkScheduleResponse {
  /** @deprecated use {@link results} which preserves per-slot ordering */
  created?: Array<Record<string, unknown>>;
  /** @deprecated use {@link results} which preserves per-slot ordering */
  updated?: Array<Record<string, unknown>>;
  results: ScheduleSlotResult[];
  conflicts: ScheduleConflictDTO[];
}

export const adminApi = {
  // Dashboard & Activity
  dashboard: () =>
    request('GET', '/admin/dashboard'),
  recentActivity: () =>
    request('GET', '/admin/recent-activity'),

  // Teams
  getTeams: () =>
    request<Team[]>('GET', '/admin/teams'),
  createTeam: (body: Record<string, unknown>) =>
    request('POST', '/admin/teams', { body }),
  updateTeam: (teamId: number, body: Record<string, unknown>) =>
    request('PUT', `/admin/teams/${teamId}`, { body }),
  deleteTeam: (teamId: number) =>
    request('DELETE', `/admin/teams/${teamId}`),
  restoreTeam: (teamId: number) =>
    request('PUT', `/admin/teams/${teamId}/restore`),
  approveTeam: (teamId: number) =>
    request('PUT', `/admin/teams/${teamId}/approve`),
  rejectTeam: (teamId: number) =>
    request('PUT', `/admin/teams/${teamId}/reject`),
  getTeamStaff: (teamId: number) =>
    request<TeamStaffMember[]>('GET', `/admin/teams/${teamId}/staff`),
  removeTeamStaff: (teamId: number, userId: number) =>
    request('DELETE', `/admin/teams/${teamId}/staff/${userId}`),
  resendProvisioning: (teamId: number) =>
    request('POST', `/admin/teams/${teamId}/resend-provisioning`),

  // Players
  getPlayers: (params?: { status?: string; position?: string }) =>
    request<AdminPlayer[]>('GET', '/admin/players', { params }),
  createPlayer: (body: Record<string, unknown>) =>
    request('POST', '/admin/players', { body }),
  updatePlayer: (playerId: number, body: Record<string, unknown>) =>
    request<AdminPlayer>('PUT', `/admin/players/${playerId}`, { body }),
  updatePlayerPhoto: (playerId: number, body: { photoUrl?: string; cardPhotoUrl?: string }) =>
    request<AdminPlayer>('PUT', `/admin/players/${playerId}/photo`, { body }),
  deletePlayer: (playerId: number) =>
    request('DELETE', `/admin/players/${playerId}`),
  verifyPlayer: (playerId: number) =>
    request('POST', `/admin/players/${playerId}/verify`),
  updatePlayerPricingTier: (playerId: number, body: Record<string, unknown>) =>
    request('PUT', `/admin/players/${playerId}/pricing-tier`, { body }),

  // Stats
  updateStats: (body: { playerId: number; stats: Record<string, number> }) =>
    request('POST', '/admin/stats/update', { body }),

  // Requests (join/transfer)
  getRequests: () =>
    request('GET', '/admin/requests'),
  approveRequest: (id: number) =>
    request('PUT', `/admin/requests/${id}/approve`),
  rejectRequest: (id: number) =>
    request('PUT', `/admin/requests/${id}/reject`),

  // Matches (mutual interest)
  getMatches: () =>
    request('GET', '/admin/matches'),
  approveMatch: (id: number) =>
    request('PUT', `/admin/matches/${id}/approve`),
  rejectMatch: (id: number) =>
    request('PUT', `/admin/matches/${id}/reject`),

  // Roster movements
  getRosterMovements: () =>
    request('GET', '/admin/roster-movements'),

  // Users
  getUsers: (params?: { role?: string; search?: string }) =>
    request<AdminUser[]>('GET', '/admin/users', { params }),
  getUserDetail: (userId: number) =>
    request<AdminUser>('GET', `/admin/users/${userId}`),
  updateUser: (userId: number, body: Record<string, unknown>) =>
    request<AdminUser>('PUT', `/admin/users/${userId}`, { body }),
  deactivateUser: (userId: number) =>
    request('PUT', `/admin/users/${userId}/deactivate`),
  activateUser: (userId: number) =>
    request('PUT', `/admin/users/${userId}/activate`),
  deleteUser: (userId: number) =>
    request('DELETE', `/admin/users/${userId}`),
  changeUserRole: (userId: number, body: { role: string }) =>
    request('PUT', `/admin/users/${userId}/role`, { body }),
  impersonateUser: (userId: number) =>
    request<{ token: string }>('POST', `/admin/users/${userId}/impersonate`),
  adminResetPassword: (userId: number, body: { newPassword: string }) =>
    request('POST', `/admin/users/${userId}/reset-password`, { body }),

  // Settings
  getSettings: () =>
    request('GET', '/admin/settings'),
  updateSettings: (settings: Record<string, string>) =>
    request('PUT', '/admin/settings', { body: { settings } }),

  // Coach Applications / Support Inbox
  getCoachApplications: () =>
    request<Array<CoachApplication & { email: string }>>('GET', '/admin/coach-applications'),
  approveCoachApplication: (id: number, body?: Record<string, unknown>) =>
    request('PUT', `/admin/coach-applications/${id}/approve`, { body }),
  rejectCoachApplication: (id: number, body?: Record<string, unknown>) =>
    request('PUT', `/admin/coach-applications/${id}/reject`, { body }),
  approveAndProvisionCoachApp: (id: number) =>
    request('PUT', `/admin/coach-applications/${id}/approve-provision`),
  archiveCoachApp: (id: number) =>
    request('PUT', `/admin/coach-applications/${id}/archive`),
  reconsiderCoachApp: (id: number) =>
    request('PUT', `/admin/coach-applications/${id}/reconsider`),
  sendSupportReply: (body: { to: string; recipientName: string; originalSubject: string; originalMessage: string; replyBody: string }) =>
    request('POST', '/admin/support/reply', { body }),

  // Onboarding
  getOnboardingRequests: () =>
    request('GET', '/admin/onboarding-requests'),
  provisionTeam: (body: Record<string, unknown>) =>
    request<ProvisionResult>('POST', '/admin/teams/onboard', { body }),
  approveOnboardingRequest: (id: number) =>
    request('PUT', `/admin/onboarding-requests/${id}/approve`),
  rejectOnboardingRequest: (id: number, body?: Record<string, unknown>) =>
    request('PUT', `/admin/onboarding-requests/${id}/reject`, { body }),

  // Exports
  exportPlayers: () => downloadFile('/admin/export/players', 'players-export.csv'),
  exportTeams: () => downloadFile('/admin/export/teams', 'teams-export.csv'),
  exportRegistrations: () => downloadFile('/admin/export/registrations', 'event-registrations-export.csv'),
  exportPayments: () => downloadFile('/admin/export/payments', 'payments-export.csv'),
  // Builds the per-team player contact sheet (+ roster history) and emails it to the admin inbox.
  emailPlayerContactSheet: () =>
    request<{ sent: boolean; recipient: string; playerCount: number; teamCount: number; reason?: string }>(
      'POST', '/admin/export/players/email'),
  // Emails a contact sheet for a People-hub segment (players | coaches | all) to the admin inbox.
  emailPeopleContactSheet: (segment: string) =>
    request<{ sent: boolean; recipient: string; segment: string; count: number; reason?: string }>(
      'POST', `/admin/export/people/email?segment=${encodeURIComponent(segment)}`),

  // Games
  getGames: () =>
    request<Game[]>('GET', '/admin/games'),
  createGame: (body: Record<string, unknown>) =>
    request('POST', '/admin/games', { body }),
  updateGame: (gameId: number, body: Record<string, unknown>) =>
    request('PUT', `/admin/games/${gameId}`, { body }),
  deleteGame: (gameId: number) =>
    request('DELETE', `/admin/games/${gameId}`),

  // Schedule (bulk admin create/edit + conflict detection)
  getScheduleConflicts: (eventId: number) =>
    request<ScheduleConflictDTO[]>('GET', `/admin/schedule/conflicts?eventId=${eventId}`),
  bulkSchedule: (body: { eventId: number; defaultDurationMinutes?: number; games: ScheduleSlotInput[] }) =>
    request<BulkScheduleResponse>('POST', '/admin/schedule/bulk', { body: body as unknown as Record<string, unknown> }),

  // Events — cancel + cascade-refund (#874)
  cancelEventAndRefund: (eventId: number) =>
    request<{
      totalRegistrations: number;
      refundedCount: number;
      skippedCount: number;
      errors: string[];
    }>('POST', `/admin/events/${eventId}/cancel`),

  getEvents: () =>
    request<TournamentEvent[]>('GET', '/events'),
  createEvent: (body: Record<string, unknown>) =>
    request('POST', '/events', { body }),
  updateEvent: (eventId: number, body: Record<string, unknown>) =>
    request('PUT', `/events/${eventId}`, { body }),
  deleteEvent: (eventId: number) =>
    request('DELETE', `/events/${eventId}`),
  getEventRegistrations: (eventId: number) =>
    request('GET', `/events/${eventId}/registrations`),
  updateRegistrationStatus: (eventId: number, regId: number, body: Record<string, unknown>) =>
    request('PUT', `/events/${eventId}/registrations/${regId}`, { body }),
  createEventPackage: (eventId: number, body: Record<string, unknown>) =>
    request('POST', `/events/${eventId}/packages`, { body }),
  deleteEventPackage: (eventId: number, packageId: number) =>
    request('DELETE', `/events/${eventId}/packages/${packageId}`),

  // Revenue / Payments
  getRevenue: () =>
    request('GET', '/payments/admin/revenue'),
  getAllPayments: () =>
    request('GET', '/payments/admin/all'),

  // Reconciliation (issue #856)
  getReconciliation: (params: { from: string; to: string; status?: string }) =>
    request('GET', '/admin/reconciliation', { params }),
  exportReconciliation: (params: { from: string; to: string; status?: string }) => {
    const qs = new URLSearchParams({ from: params.from, to: params.to });
    if (params.status) qs.set('status', params.status);
    return downloadFile(`/admin/reconciliation/export?${qs.toString()}`, 'reconciliation-export.csv');
  },

  // Pricing Tiers
  updatePricingTier: (tierId: number, body: { priceCents: number }) =>
    request<PaymentTier>('PUT', `/admin/pricing-tiers/${tierId}`, { body }),

  // Email Center
  emailPreview: (type: ReminderType) =>
    request<EmailPreview>('GET', `/admin/email/preview/${type}`),
  sendBulkEmail: (body: { type: ReminderType }) =>
    request<BulkEmailResult>('POST', '/admin/email/bulk', { body }),
  sendCustomEmail: (body: { subject: string; body: string; recipientGroup: RecipientGroup; userIds?: number[] }) =>
    request<BulkEmailResult>('POST', '/admin/email/custom', { body }),
  sendIndividualEmail: (body: { userId: number; subject: string; body: string }) =>
    request('POST', '/admin/email/individual', { body }),
  emailHistory: (params?: { page?: number; size?: number }) =>
    request<{ content: EmailHistoryEntry[]; totalPages: number; totalElements: number }>('GET', '/admin/email/history', { params }),

  // Rankings (plan F-group)
  computeTeamRankings: (body: {
    scopeType: string;
    scopeRef: string;
    season?: number;
  }) => request('POST', '/admin/rankings/teams/compute', { body }),
  computePlayerRankings: (body: {
    scopeType: string;
    scopeRef: string;
    season?: number;
  }) => request('POST', '/admin/rankings/players/compute', { body }),
  listRankingOverrides: (params: {
    scopeType?: string;
    scopeRef: string;
    season?: number;
  }) => request('GET', '/admin/rankings/overrides', { params }),
  createRankingOverride: (body: {
    scopeType: string;
    scopeRef: string;
    season?: number;
    subjectType: 'TEAM' | 'PLAYER';
    subjectId: number;
    overrideRank: number;
    reason: string;
  }) => request('POST', '/admin/rankings/overrides', { body }),
  deleteRankingOverride: (id: number) =>
    request('DELETE', `/admin/rankings/overrides/${id}`),

  // Media
  uploadMedia: (formData: FormData) =>
    request<{
      successCount: number;
      errorCount: number;
      errors: { file: string; error: string }[];
    }>('POST', '/admin/media/bulk-upload', { formData }),
  getMedia: (params?: { eventId?: number }) =>
    request<AdminMediaItem[]>('GET', '/admin/media', { params }),
  deleteMedia: (id: number) =>
    request('DELETE', `/admin/media/${id}`),

  // Sponsors (J.2 — #801)
  getSponsors: () =>
    request<Sponsor[]>('GET', '/admin/sponsors'),
  getSponsor: (id: number) =>
    request<Sponsor>('GET', `/admin/sponsors/${id}`),
  createSponsor: (body: SponsorCreateInput) =>
    request<Sponsor>('POST', '/admin/sponsors', { body: { ...body } }),
  updateSponsor: (id: number, body: SponsorUpdateInput) =>
    request<Sponsor>('PUT', `/admin/sponsors/${id}`, { body: { ...body } }),
  deleteSponsor: (id: number) =>
    request<void>('DELETE', `/admin/sponsors/${id}`),

  // Sponsor placements (J.3 — #820)
  getSponsorPlacements: (eventId: number) =>
    request<SponsorPlacement[]>('GET', `/admin/sponsor-placements/events/${eventId}`),
  createSponsorPlacement: (body: SponsorPlacementCreateInput) =>
    request<SponsorPlacement>('POST', '/admin/sponsor-placements', { body: { ...body } }),
  updateSponsorPlacement: (id: number, body: SponsorPlacementUpdateInput) =>
    request<SponsorPlacement>('PUT', `/admin/sponsor-placements/${id}`, { body: { ...body } }),
  deleteSponsorPlacement: (id: number) =>
    request<void>('DELETE', `/admin/sponsor-placements/${id}`),

  // Sponsor slot config (J.5 — #842)
  getSponsorSlotConfigs: () =>
    request<SponsorSlotConfig[]>('GET', '/admin/sponsor-slot-config'),
  updateSponsorSlotConfig: (slot: SponsorSlot, body: SponsorSlotConfigUpdateInput) =>
    request<SponsorSlotConfig>('PATCH', `/admin/sponsor-slot-config/${slot}`, {
      body: { ...body },
    }),

  publishMedia: (id: number) =>
    request('PUT', `/admin/media/${id}/publish`),
  unpublishMedia: (id: number) =>
    request('PUT', `/admin/media/${id}/unpublish`),
};

export const auditApi = {
  getLog: (params?: { entityType?: string; page?: number; size?: number }) =>
    request('GET', '/admin/audit-log', { params }),
  getTrash: (params?: { entityType?: string; page?: number; size?: number }) =>
    request('GET', '/admin/trash', { params }),
  restore: (entityType: string, entityId: number) =>
    request('POST', `/admin/restore/${entityType}/${entityId}`),
  getEntityHistory: (entityType: string, entityId: number) =>
    request('GET', `/admin/audit-log/${entityType}/${entityId}`),
};

export const staffApi = {
  updateLivestream: (gameId: number, body: Record<string, unknown>) =>
    request('PUT', `/staff/games/${gameId}/livestream`, { body }),
  uploadMedia: (body: { url: string; type: string }) =>
    request('POST', '/staff/media', { body }),
  /**
   * Apply a live score update (plan C.2 / #739). Pass a UUID idempotency
   * key to make retries safe — the backend replays the stored response
   * for matching (user, key, body-hash) triples and 409s on hash mismatch.
   */
  applyScore: (
    gameId: number,
    body: StaffScorePayload,
    idempotencyKey?: string,
  ): Promise<PublicGame> =>
    request<PublicGame>('POST', `/staff/games/${gameId}/score`, {
      body: body as unknown as Record<string, unknown>,
      headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    }),
  getDashboard: () =>
    request('GET', '/staff/dashboard'),
  getCoachApplications: () =>
    request('GET', '/staff/coach-applications'),
  getRecentActivity: () =>
    request('GET', '/staff/recent-activity'),
  getPlayers: () =>
    request('GET', '/staff/players'),
  scoringRoster: (teamId: number) =>
    request<Array<{ id: number; firstName: string | null; lastName: string | null; number: number | null }>>(
      'GET', `/staff/teams/${teamId}/players`,
    ),
  getTeams: () =>
    request('GET', '/staff/teams'),
  getGames: () =>
    request('GET', '/staff/games'),
  verifyPlayer: (playerId: number) =>
    request('PUT', `/staff/players/${playerId}/verify`),
  getEventScopes: (eventId: number) =>
    request<UserEventScopeType[]>('GET', `/staff/events/${eventId}/scopes`),
  getMyScopes: () =>
    request<StaffEventScopeDTO[]>('GET', '/staff/my-scopes'),
};

export type UserEventScopeType = 'ADMIN' | 'SCORER' | 'CHECKIN' | 'MEDIA';

export interface StaffEventScopeDTO {
  eventId: number;
  eventName: string;
  scopes: UserEventScopeType[];
}
