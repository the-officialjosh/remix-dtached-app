import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { translations } from '@/lib/translations';

function testTranslate(key: string): string {
  const entry = translations[key];
  if (entry) return entry.en || key;
  const last = key.split('.').pop() ?? key;
  return last.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: testTranslate }),
}));

const getReconciliation = vi.fn();
vi.mock('@/lib/api', async (importOriginal) => {
  const mod = await importOriginal<typeof import('@/lib/api')>();
  return {
    ...mod,
    api: {
      ...mod.api,
      admin: {
        ...mod.api.admin,
        getReconciliation: (params: unknown) => getReconciliation(params),
        exportReconciliation: vi.fn(),
      },
    },
  };
});

import AdminReconciliationPanel from '@/components/admin/reconciliation/AdminReconciliationPanel';

function row(overrides: Record<string, unknown>) {
  return {
    paymentId: 1,
    stripeSessionId: null,
    stripePaymentIntentId: null,
    amountCents: 50000,
    currency: 'CAD',
    status: 'COMPLETED',
    paymentType: 'TEAM_ENTRY',
    eventRegistrationId: null,
    eventName: null,
    teamName: null,
    playerName: null,
    userEmail: 'u@example.com',
    createdAt: '2026-04-01T12:00:00Z',
    completedAt: '2026-04-01T12:05:00Z',
    refundedAt: null,
    discrepancyType: null,
    ...overrides,
  };
}

describe('AdminReconciliationPanel', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders summary tiles and a table row per discrepancy', async () => {
    getReconciliation.mockResolvedValueOnce({
      rows: [
        row({ paymentId: 10, discrepancyType: 'UNPROCESSED_EVENT', eventName: 'Spring Cup', teamName: 'Blue' }),
        row({ paymentId: 11, discrepancyType: 'ORPHANED_CHARGE', stripeSessionId: 'cs_1', eventName: null, teamName: null }),
        row({ paymentId: 12, discrepancyType: null, stripeSessionId: 'cs_2', eventRegistrationId: 99 }),
      ],
      summary: {
        totalPayments: 3,
        withStripeRef: 2,
        withoutStripeRef: 1,
        discrepancyCount: 2,
        discrepanciesByType: { UNPROCESSED_EVENT: 1, ORPHANED_CHARGE: 1 },
      },
    });

    render(<AdminReconciliationPanel />);

    await waitFor(() => {
      expect(screen.getByText('#10')).toBeTruthy();
    });

    expect(screen.getByText('#11')).toBeTruthy();
    expect(screen.queryByText('#12')).toBeNull(); // clean rows hidden
    expect(screen.getByLabelText('discrepancy-unprocessed_event')).toBeTruthy();
    expect(screen.getByLabelText('discrepancy-orphaned_charge')).toBeTruthy();
  });

  it('renders all-clear state when no discrepancies', async () => {
    getReconciliation.mockResolvedValueOnce({
      rows: [row({ paymentId: 20, stripeSessionId: 'cs_ok', eventRegistrationId: 5 })],
      summary: {
        totalPayments: 1,
        withStripeRef: 1,
        withoutStripeRef: 0,
        discrepancyCount: 0,
        discrepanciesByType: {},
      },
    });

    render(<AdminReconciliationPanel />);

    await waitFor(() => {
      expect(screen.getByText(/No discrepancies/i)).toBeTruthy();
    });
  });

  it('renders an error banner when the request fails', async () => {
    getReconciliation.mockRejectedValueOnce(new Error('boom'));

    render(<AdminReconciliationPanel />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toBeTruthy();
    });
    expect(screen.getByRole('alert').textContent).toContain('boom');
  });
});
