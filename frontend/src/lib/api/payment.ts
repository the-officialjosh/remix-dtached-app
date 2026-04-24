import { request } from './client';

export const paymentsApi = {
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
  checkoutUniformRequest: (uniformRequestId: number) =>
    request<{ sessionId: string; url: string }>(
      'POST',
      `/payments/checkout/uniform-request/${uniformRequestId}`,
    ),
  /**
   * Returns payment summary for a single event (issue #825).
   * Coaches see only their teams; admins see all teams.
   * Corresponds to GET /api/events/{eventId}/payments.
   */
  listForEvent: (eventId: number) =>
    request('GET', `/events/${eventId}/payments`),
};
