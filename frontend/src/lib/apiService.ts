/**
 * Dtached API Service Layer
 * 
 * Shared API client for both web and Expo (React Native) frontends.
 * All API calls go through this layer instead of raw fetch() scattered across components.
 * 
 * Usage:
 *   import { api } from '../lib/apiService';
 *   const player = await api.players.getMe();
 *   const events = await api.events.getPublished();
 */

import { API_URL } from './api';
import type { RegistrationView } from '../types';

interface ApiError extends Error {
  status?: number;
  data?: Record<string, unknown>;
}

// ─── Types ─────────────────────────────────────────────────────────
type HttpMethod = 'GET' | 'POST' | 'PUT' | 'DELETE' | 'PATCH';

interface RequestOptions {
  body?: Record<string, unknown>;
  formData?: FormData;
  params?: Record<string, string | number | boolean | undefined>;
  noAuth?: boolean;
  /** @internal Used to prevent infinite retry loops on 401 */
  _retried?: boolean;
}

// ─── Base Client ───────────────────────────────────────────────────

function getToken(): string | null {
  // Web: localStorage. Expo: AsyncStorage (override via setTokenProvider)
  return tokenProvider();
}

let tokenProvider: () => string | null = () => {
  try { return localStorage.getItem('dtached_token'); } catch { return null; }
};

/**
 * Override the token provider (e.g. for React Native AsyncStorage).
 * Call this once in your Expo app's initialization.
 */
export function setTokenProvider(provider: () => string | null) {
  tokenProvider = provider;
}

/**
 * Shared refresh handler — set by AuthContext to prevent dual refresh race condition.
 * Only ONE refresh can run at a time (mutex via in-flight promise).
 */
let refreshHandler: (() => Promise<string | null>) | null = null;
let refreshPromise: Promise<string | null> | null = null;

export function setRefreshHandler(handler: () => Promise<string | null>) {
  refreshHandler = handler;
}

async function doRefresh(): Promise<string | null> {
  if (!refreshHandler) return null;
  // Mutex: if a refresh is already in-flight, wait for it instead of starting a new one
  if (refreshPromise) return refreshPromise;
  refreshPromise = refreshHandler().finally(() => { refreshPromise = null; });
  return refreshPromise;
}

async function request<T = any>(method: HttpMethod, path: string, options: RequestOptions = {}): Promise<T> {
  const { body, formData, params, noAuth } = options;

  // Build URL with query params
  let url = `${API_URL}${path}`;
  if (params) {
    const searchParams = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== null) {
        searchParams.append(key, String(value));
      }
    });
    const qs = searchParams.toString();
    if (qs) url += `?${qs}`;
  }

  const headers: Record<string, string> = {};
  const token = getToken();
  if (token && !noAuth) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  let fetchBody: BodyInit | undefined = undefined;
  if (formData) {
    fetchBody = formData; // let browser set Content-Type with boundary
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    fetchBody = JSON.stringify(body);
  }

  const res = await fetch(url, { method, headers, body: fetchBody });

  if (!res.ok) {
    // Auto-refresh on 401: use shared mutex-protected refresh handler
    if (res.status === 401 && !noAuth && !options._retried) {
      const newToken = await doRefresh();
      if (newToken) {
        return request(method, path, { ...options, _retried: true });
      }
    }

    const errorData = await res.json().catch(() => ({}));
    const error: ApiError = new Error(errorData.error || errorData.message || `HTTP ${res.status}`);
    error.status = res.status;
    error.data = errorData;
    throw error;
  }

  // 204 No Content
  if (res.status === 204) return undefined as T;

  return res.json();
}

// ─── File Download Helper ──────────────────────────────────────────

async function downloadFile(path: string, filename: string): Promise<void> {
  const url = `${API_URL}${path}`;
  const headers: Record<string, string> = {};
  const token = getToken();
  if (token) headers['Authorization'] = `Bearer ${token}`;

  const res = await fetch(url, { headers });
  if (!res.ok) throw new Error(`Export failed: HTTP ${res.status}`);

  const blob = await res.blob();
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(link.href);
}

// ─── API Modules ───────────────────────────────────────────────────

export const api = {
  // ── Auth ──────────────────────────────────────────────────────
  auth: {
    register: (body: { email: string; password: string; firstName: string; lastName: string }) =>
      request('POST', '/auth/register', { body, noAuth: true }),
    login: (body: { email: string; password: string }) =>
      request<{ token: string; user: { id: number; email: string; firstName?: string; lastName?: string; role: string; photoUrl?: string } }>('POST', '/auth/login', { body, noAuth: true }),
    me: () =>
      request('GET', '/auth/me'),
    confirmEmail: (token: string) =>
      request('GET', '/auth/confirm', { params: { token }, noAuth: true }),
    selectRole: (body: { role: string }) =>
      request('POST', '/auth/select-role', { body }),
    resendConfirmation: (body: { email: string }) =>
      request('POST', '/auth/resend-confirmation', { body, noAuth: true }),
    forgotPassword: (body: { email: string }) =>
      request('POST', '/auth/forgot-password', { body, noAuth: true }),
    resetPassword: (body: { token: string; password: string }) =>
      request('POST', '/auth/reset-password', { body, noAuth: true }),
    forceResetPassword: (body: { newPassword: string }) =>
      request('POST', '/auth/force-reset-password', { body }),
    changePassword: (body: { currentPassword: string; newPassword: string }) =>
      request('POST', '/auth/change-password', { body }),
    revokeSessions: () =>
      request('POST', '/auth/revoke-sessions'),
    resendConfirmationAuthed: () =>
      request('POST', '/auth/resend-confirmation'),
    oauthGoogle: (body: { idToken: string }) =>
      request<{ token: string; [key: string]: unknown }>('POST', '/auth/oauth/google', { body, noAuth: true }),
    linkOAuth: (body: { idToken: string }) =>
      request<{ token: string; [key: string]: unknown }>('POST', '/auth/link-oauth', { body }),
    refreshToken: (body: { refreshToken: string }) =>
      request<{ token: string; refreshToken: string; [key: string]: unknown }>('POST', '/auth/refresh', { body, noAuth: true }),
    getSessions: () =>
      request<Array<{ id: number; ipAddress: string; deviceLabel: string; createdAt: string }>>('GET', '/auth/sessions'),
    logout: (body: { refreshToken: string }) =>
      request('POST', '/auth/logout', { body, noAuth: true }),
  },

  // ── Me ───────────────────────────────────────────────────────
  me: {
    setAccountType: (body: { accountType: string }) =>
      request('POST', '/me/account-type', { body }),
    pendingInvites: () =>
      request('GET', '/me/pending-invites'),
    teams: () =>
      request('GET', '/me/teams'),
  },

  // ── Profile ──────────────────────────────────────────────────
  profile: {
    get: () =>
      request('GET', '/my/profile'),
    update: ( body: Record<string, unknown>) =>
      request('PUT', '/my/profile', { body }),
  },

  // ── Players ──────────────────────────────────────────────────
  players: {
    register: ( body: Record<string, unknown>) =>
      request('POST', '/players/register', { body }),
    getMe: () =>
      request('GET', '/players/me'),
    getByTag: (tag: string) =>
      request('GET', `/players/by-tag/${tag}`),
    getFreeAgents: (params?: { position?: string; all?: boolean }) =>
      request('GET', '/free-agents', { params }),
    verify: ( body: Record<string, unknown>) =>
      request('POST', '/players/verify', { body }),
    updateFreeAgentStatus: (body: { openToOffers: boolean }) =>
      request('PUT', '/players/me/free-agent', { body }),
    getMyTeam: () =>
      request('GET', '/players/my-team'),
    updateFreeAgentVisibility: (body: { visible: boolean }) =>
      request('PUT', '/players/me/free-agent-visibility', { body }),
    updateDivision: (playerId: number, body: { divisionId: number }) =>
      request('PUT', `/players/${playerId}/division`, { body }),
  },

  // ── Teams ────────────────────────────────────────────────────
  teams: {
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
  },

  // ── Divisions ───────────────────────────────────────────────
  divisions: {
    getCoaches: (divisionId: number) =>
      request('GET', `/divisions/${divisionId}/coaches`),
    getPlayers: (divisionId: number) =>
      request('GET', `/divisions/${divisionId}/players`),
  },

  // ── Membership ──────────────────────────────────────────────
  membership: {
    approvePlayer: (id: number) =>
      request('POST', `/membership/player/${id}/approve`),
    rejectPlayer: (id: number) =>
      request('POST', `/membership/player/${id}/reject`),
    approveCoach: (id: number) =>
      request('POST', `/membership/coach/${id}/approve`),
    rejectCoach: (id: number) =>
      request('POST', `/membership/coach/${id}/reject`),
  },

  // ── Coach / Team Management ──────────────────────────────────
  coach: {
    getMyTeam: () =>
      request('GET', '/my/team'),
    getMyTeamById: (teamId: number) =>
      request('GET', `/my/team/${teamId}`),
    updateTeam: ( body: Record<string, unknown>) =>
      request('PUT', '/my/team', { body }),
    getPaymentSummary: () =>
      request('GET', '/my/team/payment-summary'),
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
  },

  // ── Coach Applications ───────────────────────────────────────
  coachApplications: {
    apply: ( body: Record<string, unknown>) =>
      request('POST', '/coach-applications', { body }),
    getMyApplication: () =>
      request('GET', '/coach-applications/me'),
    submitPublic: (body: Record<string, unknown>) =>
      request('POST', '/coach-applications/public', { body, noAuth: true }),
  },

  // ── Events ───────────────────────────────────────────────────
  events: {
    getPublished: () =>
      request('GET', '/events/published', { noAuth: true }),
    getAll: () =>
      request('GET', '/events'),
    getById: (eventId: number) =>
      request('GET', `/events/${eventId}`),
    create: (body: Record<string, unknown>) =>
      request('POST', '/events', { body }),
    update: (eventId: number, body: Record<string, unknown>) =>
      request('PUT', `/events/${eventId}`, { body }),
    delete: (eventId: number) =>
      request('DELETE', `/events/${eventId}`),
    getPackages: (eventId: number) =>
      request('GET', `/events/${eventId}/packages`),
    /**
     * Returns a typed discriminated union. Consumers should narrow on `kind`:
     *   - 'TEAM': team-owned registration (coach can mutate)
     *   - 'INDIVIDUAL': player's own registration (player can mutate)
     *   - 'TEAM_ASSIGNED': read-only slot inside a coach-owned team reg
     */
    getMyRegistrations: (): Promise<RegistrationView[]> =>
      request<RegistrationView[]>('GET', '/events/my-registrations'),
    registerTeam: (eventId: number, body: Record<string, unknown>) =>
      request('POST', `/events/${eventId}/register`, { body }),
    updateTeamRegistration: (eventId: number, body: Record<string, unknown>) =>
      request('PUT', `/events/${eventId}/register`, { body }),
    getTeamRegistrations: (teamId: number) =>
      request('GET', `/events/team/${teamId}/registrations`),

    // Divisions
    addDivision: (eventId: number, body: Record<string, unknown>) =>
      request('POST', `/events/${eventId}/divisions`, { body }),
    deleteDivision: (divisionId: number) =>
      request('DELETE', `/events/divisions/${divisionId}`),

    // Fields
    addField: (eventId: number, body: Record<string, unknown>) =>
      request('POST', `/events/${eventId}/fields`, { body }),
    deleteField: (fieldId: number) =>
      request('DELETE', `/events/fields/${fieldId}`),

    // Packages
    addPackage: (eventId: number, body: Record<string, unknown>) =>
      request('POST', `/events/${eventId}/packages`, { body }),
    updatePackage: (packageId: number, body: Record<string, unknown>) =>
      request('PUT', `/events/packages/${packageId}`, { body }),
    deletePackage: (packageId: number) =>
      request('DELETE', `/events/packages/${packageId}`),

    // Registration status
    updateRegistrationStatus: (regId: number, body: { status: string }) =>
      request('PUT', `/events/registrations/${regId}/status`, { body }),
    updatePlayerRegistrationStatus: (regId: number, body: { status: string }) =>
      request('PUT', `/events/player-registrations/${regId}/status`, { body }),
    getTeamPackages: (eventId: number) =>
      request('GET', `/events/${eventId}/packages/team`),
    registerPlayer: (eventId: number, body: Record<string, unknown>) =>
      request('POST', `/events/${eventId}/register/player`, { body }),
  },

  // ── Payments ─────────────────────────────────────────────────
  payments: {
    getTiers: () =>
      request('GET', '/payments/tiers', { noAuth: true }),
    checkoutPlayerCard: () =>
      request('POST', '/payments/checkout/player-card'),
    checkoutPlayerCardByCoach: (body: { playerIds: number[]; registrationId?: number }) =>
      request('POST', '/payments/checkout/player-card-by-coach', { body }),
    checkoutTeamEntry: (body: { eventId: number; teamId: number; registrationId: number }) =>
      request('POST', '/payments/checkout/team-entry', { body }),
    getMyPayments: () =>
      request('GET', '/payments/my'),
    checkoutCoachBulk: (body: Record<string, unknown>) =>
      request('POST', '/payments/checkout/coach-bulk', { body }),
    checkoutUpgradePackage: (body: Record<string, unknown>) =>
      request('POST', '/payments/checkout/upgrade-package', { body }),
  },

  // ── Notifications ────────────────────────────────────────────
  notifications: {
    list: () =>
      request('GET', '/notifications'),
    getUnreadCount: () =>
      request<{ count: number }>('GET', '/notifications/unread-count'),
    markRead: (id: number) =>
      request('PUT', `/notifications/${id}/read`),
    markAllRead: () =>
      request('PUT', '/notifications/read-all'),
  },

  // ── Uploads ──────────────────────────────────────────────────
  uploads: {
    image: (formData: FormData) =>
      request<{ url: string }>('POST', '/uploads/image', { formData }),
  },

  // ── Matching (Interests) ─────────────────────────────────────
  matching: {
    teamInterestInPlayer: (teamId: number, playerId: number) =>
      request('POST', `/interests/team/${teamId}/player/${playerId}`),
    playerInterestInTeam: (teamId: number) =>
      request('POST', `/interests/player/team/${teamId}`),
    getMyInterests: () =>
      request('GET', '/interests/my'),
    getTeamInterests: (teamId: number) =>
      request('GET', `/interests/team/${teamId}`),
  },

  // ── Invites ──────────────────────────────────────────────────
  invites: {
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
  },

  // ── Public Data ──────────────────────────────────────────────
  public: {
    leaderboard: (params?: { type?: string }) =>
      request('GET', '/leaderboard', { params, noAuth: true }),
    games: (params?: { type?: string }) =>
      request('GET', '/games', { params, noAuth: true }),
    media: () =>
      request('GET', '/media', { noAuth: true }),
    featureFlags: () =>
      request('GET', '/settings/features', { noAuth: true }),
  },

  // ── Admin ────────────────────────────────────────────────────
  admin: {
    // Dashboard & Activity
    dashboard: () =>
      request('GET', '/admin/dashboard'),
    recentActivity: () =>
      request('GET', '/admin/recent-activity'),

    // Teams
    getTeams: () =>
      request('GET', '/admin/teams'),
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
      request('GET', `/admin/teams/${teamId}/staff`),
    removeTeamStaff: (teamId: number, userId: number) =>
      request('DELETE', `/admin/teams/${teamId}/staff/${userId}`),
    resendProvisioning: (teamId: number) =>
      request('POST', `/admin/teams/${teamId}/resend-provisioning`),

    // Players
    getPlayers: (params?: { status?: string; position?: string }) =>
      request('GET', '/admin/players', { params }),
    createPlayer: (body: Record<string, unknown>) =>
      request('POST', '/admin/players', { body }),
    updatePlayer: (playerId: number, body: Record<string, unknown>) =>
      request('PUT', `/admin/players/${playerId}`, { body }),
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
      request('GET', '/admin/users', { params }),
    getUserDetail: (userId: number) =>
      request('GET', `/admin/users/${userId}`),
    updateUser: (userId: number, body: Record<string, unknown>) =>
      request('PUT', `/admin/users/${userId}`, { body }),
    deactivateUser: (userId: number) =>
      request('PUT', `/admin/users/${userId}/deactivate`),
    activateUser: (userId: number) =>
      request('PUT', `/admin/users/${userId}/activate`),
    deleteUser: (userId: number) =>
      request('DELETE', `/admin/users/${userId}`),
    changeUserRole: (userId: number, body: { role: string }) =>
      request('PUT', `/admin/users/${userId}/role`, { body }),
    impersonateUser: (userId: number) =>
      request('POST', `/admin/users/${userId}/impersonate`),
    adminResetPassword: (userId: number, body: { newPassword: string }) =>
      request('POST', `/admin/users/${userId}/reset-password`, { body }),

    // Settings
    getSettings: () =>
      request('GET', '/admin/settings'),
    updateSettings: (settings: Record<string, string>) =>
      request('PUT', '/admin/settings', { body: { settings } }),

    // Coach Applications / Support Inbox
    getCoachApplications: () =>
      request('GET', '/admin/coach-applications'),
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
      request('POST', '/admin/teams/onboard', { body }),
    approveOnboardingRequest: (id: number) =>
      request('PUT', `/admin/onboarding-requests/${id}/approve`),
    rejectOnboardingRequest: (id: number, body?: Record<string, unknown>) =>
      request('PUT', `/admin/onboarding-requests/${id}/reject`, { body }),

    // Exports
    exportPlayers: () => downloadFile('/admin/export/players', 'players-export.csv'),
    exportTeams: () => downloadFile('/admin/export/teams', 'teams-export.csv'),
    exportRegistrations: () => downloadFile('/admin/export/registrations', 'event-registrations-export.csv'),
    exportPayments: () => downloadFile('/admin/export/payments', 'payments-export.csv'),

    // Games
    getGames: () =>
      request('GET', '/admin/games'),
    createGame: (body: Record<string, unknown>) =>
      request('POST', '/admin/games', { body }),
    updateGame: (gameId: number, body: Record<string, unknown>) =>
      request('PUT', `/admin/games/${gameId}`, { body }),
    deleteGame: (gameId: number) =>
      request('DELETE', `/admin/games/${gameId}`),

    // Events
    getEvents: () =>
      request('GET', '/events'),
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
    updateEventPackage: (eventId: number, packageId: number, body: Record<string, unknown>) =>
      request('PUT', `/events/${eventId}/packages/${packageId}`, { body }),
    deleteEventPackage: (eventId: number, packageId: number) =>
      request('DELETE', `/events/${eventId}/packages/${packageId}`),

    // Revenue / Payments
    getRevenue: () =>
      request('GET', '/payments/admin/revenue'),
    getAllPayments: () =>
      request('GET', '/payments/admin/all'),

    // Pricing Tiers
    updatePricingTier: (tierId: number, body: { priceCents: number }) =>
      request('PUT', `/admin/pricing-tiers/${tierId}`, { body }),

    // Email Center
    emailPreview: (type: string) =>
      request('GET', `/admin/email/preview/${type}`),
    sendBulkEmail: (body: { type: string }) =>
      request('POST', '/admin/email/bulk', { body }),
    sendCustomEmail: (body: { subject: string; body: string; recipientGroup: string; userIds?: number[] }) =>
      request('POST', '/admin/email/custom', { body }),
    sendIndividualEmail: (body: { userId: number; subject: string; body: string }) =>
      request('POST', '/admin/email/individual', { body }),
    emailHistory: (params?: { page?: number; size?: number }) =>
      request('GET', '/admin/email/history', { params }),

    // Media
    uploadMedia: (formData: FormData) =>
      request<{ uploaded: number }>('POST', '/admin/media/bulk-upload', { formData }),
    getMedia: (params?: { eventId?: number }) =>
      request('GET', '/admin/media', { params }),
    deleteMedia: (id: number) =>
      request('DELETE', `/admin/media/${id}`),
  },

  // ── Media (public) ──────────────────────────────────────────
  media: {
    getGallery: () =>
      request('GET', '/media/gallery', { noAuth: true }),
    getByEvent: (eventId: number) =>
      request('GET', '/media', { params: { event_id: eventId }, noAuth: true }),
    getByPlayer: (playerId: number) =>
      request('GET', '/media', { params: { player_id: playerId } }),
    getByTeam: (teamId: number) =>
      request('GET', '/media', { params: { team_id: teamId } }),
  },

  // ── Staff ─────────────────────────────────────────────────────
  staff: {
    updateLivestream: (gameId: number, body: Record<string, unknown>) =>
      request('PUT', `/staff/games/${gameId}/livestream`, { body }),
    uploadMedia: (body: { url: string; type: string }) =>
      request('POST', '/staff/media', { body }),
    getDashboard: () =>
      request('GET', '/staff/dashboard'),
    getCoachApplications: () =>
      request('GET', '/staff/coach-applications'),
    getRecentActivity: () =>
      request('GET', '/staff/recent-activity'),
    getPlayers: () =>
      request('GET', '/staff/players'),
    getTeams: () =>
      request('GET', '/staff/teams'),
    getGames: () =>
      request('GET', '/staff/games'),
    verifyPlayer: (playerId: number) =>
      request('PUT', `/staff/players/${playerId}/verify`),
  },

  // ── Transfers ────────────────────────────────────────────────
  transfers: {
    request: (body: { teamTag: string }) =>
      request('POST', '/transfers', { body }),
  },

  // ── Contact ──────────────────────────────────────────────────
  contact: {
    submitTeamInterest: ( body: Record<string, unknown>) =>
      request('POST', '/contact/team-interest', { body, noAuth: true }),
    submitSupport: ( body: Record<string, unknown>) =>
      request('POST', '/contact/support', { body, noAuth: true }),
  },

  // ── DocuSign ─────────────────────────────────────────────────
  docusign: {
    sign: (returnPath?: string) =>
      request('POST', '/docusign/sign', { params: returnPath ? { returnPath } : undefined }),
  },

  // ── Two-Factor Auth ─────────────────────────────────────────
  twoFactor: {
    setup: () =>
      request<{ secret: string; qrCode: string }>('POST', '/auth/2fa/setup'),
    verify: (body: { code: string }) =>
      request<{ success: boolean; message: string }>('POST', '/auth/2fa/verify', { body }),
    disable: () =>
      request<{ success: boolean }>('DELETE', '/auth/2fa'),
    status: () =>
      request<{ enabled: boolean }>('GET', '/auth/2fa/status'),
    authenticate: (body: { pendingAuthToken: string; code: string }) =>
      request('POST', '/auth/2fa/authenticate', { body, noAuth: true }),
  },

  // ── Passkeys (WebAuthn) ─────────────────────────────────────
  passkeys: {
    registerBegin: () =>
      request('POST', '/auth/passkey/register/begin'),
    registerFinish: ( body: Record<string, unknown>) =>
      request('POST', '/auth/passkey/register/finish', { body }),
    loginBegin: () =>
      request('POST', '/auth/passkey/login/begin', { noAuth: true }),
    loginFinish: ( body: Record<string, unknown>) =>
      request('POST', '/auth/passkey/login/finish', { body, noAuth: true }),
    list: () =>
      request<Array<{ id: number; displayName: string; createdAt: string }>>('GET', '/auth/passkey/list'),
    delete: (credentialId: number) =>
      request('DELETE', `/auth/passkey/${credentialId}`),
  },

  // ── Audit Log ───────────────────────────────────────────────
  audit: {
    getLog: (params?: { entityType?: string; page?: number; size?: number }) =>
      request('GET', '/admin/audit-log', { params }),
    getTrash: (params?: { entityType?: string; page?: number; size?: number }) =>
      request('GET', '/admin/trash', { params }),
    restore: (entityType: string, entityId: number) =>
      request('POST', `/admin/restore/${entityType}/${entityId}`),
    getEntityHistory: (entityType: string, entityId: number) =>
      request('GET', `/admin/audit-log/${entityType}/${entityId}`),
  },
};
