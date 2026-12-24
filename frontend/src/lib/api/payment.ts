import type { Payment, PaymentTier } from '../../types';
import { request } from './client';

interface CheckoutSession {
  sessionId: string;
  url: string;
}

export const paymentsApi = {
  getTiers: () =>
    request<PaymentTier[]>('GET', '/payments/tiers', { noAuth: true }),
  checkoutPlayerCard: () =>
    request<CheckoutSession>('POST', '/payments/checkout/player-card'),
  checkoutPlayerCardByCoach: (body: { playerIds: number[]; registrationId?: number }) =>
    request<CheckoutSession>('POST', '/payments/checkout/player-card-by-coach', { body }),
  checkoutTeamEntry: (teamId: number, eventRegistrationId: number) =>
    request<CheckoutSession>('POST', '/payments/checkout/team-entry', {
      body: { teamId, eventRegistrationId },
    }),
  getMyPayments: () =>
    request<Payment[]>('GET', '/payments/my'),
  checkoutCoachBulk: (body: Record<string, unknown>) =>
    request<CheckoutSession>('POST', '/payments/checkout/coach-bulk', { body }),
  checkoutUpgradePackage: (body: Record<string, unknown>) =>
    request<CheckoutSession>('POST', '/payments/checkout/upgrade-package', { body }),
  checkoutUniformRequest: (uniformRequestId: number) =>
    request<CheckoutSession>(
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

  /**
   * Admin: issue a full or partial refund for a completed payment.
   * Corresponds to POST /api/payments/admin/{paymentId}/refund.
   * @param amountCents — if omitted, a full refund is issued.
   */
  adminRefund: (paymentId: number, body?: { amountCents?: number }) =>
    request<{ message: string; refundId: string; amount: string }>(
      'POST',
      `/payments/admin/${paymentId}/refund`,
      { body: body ?? {} },
    ),
};
