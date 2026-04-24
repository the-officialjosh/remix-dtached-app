import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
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

const getPaymentDashboard = vi.fn();
vi.mock('@/lib/api', async (importOriginal) => {
  const mod = await importOriginal<typeof import('@/lib/api')>();
  return {
    ...mod,
    api: {
      ...mod.api,
      coach: {
        ...mod.api.coach,
        getPaymentDashboard: () => getPaymentDashboard(),
      },
    },
  };
});

import CoachPaymentsDashboard from '@/components/coach/CoachPaymentsDashboard';

const samplePayload = {
  payments: [
    {
      id: 1,
      amountCents: 50000,
      currency: 'CAD',
      status: 'COMPLETED',
      paymentType: 'TEAM_ENTRY',
      playerName: null,
      teamName: 'Blue Dragons',
      eventName: 'Spring Cup',
      description: null,
      paymentDate: '2026-03-10T12:00:00Z',
      completedAt: '2026-03-10T12:05:00Z',
      refundedAt: null,
      refundReason: null,
    },
    {
      id: 2,
      amountCents: 50000,
      currency: 'CAD',
      status: 'PENDING',
      paymentType: 'TEAM_ENTRY',
      playerName: null,
      teamName: 'Red Falcons',
      eventName: 'Summer Slam',
      description: null,
      paymentDate: '2026-03-11T12:00:00Z',
      completedAt: null,
      refundedAt: null,
      refundReason: null,
    },
    {
      id: 3,
      amountCents: 25000,
      currency: 'CAD',
      status: 'REFUNDED',
      paymentType: 'TEAM_ENTRY',
      playerName: null,
      teamName: 'Red Falcons',
      eventName: 'Fall Classic',
      description: null,
      paymentDate: '2026-02-01T12:00:00Z',
      completedAt: '2026-02-01T12:05:00Z',
      refundedAt: '2026-02-15T12:00:00Z',
      refundReason: 'Tournament cancelled',
    },
  ],
  totals: {
    totalCount: 3,
    totalRevenueCents: 50000,
    pendingCount: 1,
    completedCount: 1,
    refundedCount: 1,
  },
};

describe('CoachPaymentsDashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders totals and every payment row on successful load', async () => {
    getPaymentDashboard.mockResolvedValueOnce(samplePayload);

    render(<CoachPaymentsDashboard />);

    await waitFor(() => {
      expect(screen.getAllByText('Spring Cup').length).toBeGreaterThan(0);
    });

    expect(screen.getAllByText('Summer Slam').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Fall Classic').length).toBeGreaterThan(0);
    expect(screen.getAllByText(/500\.00/).length).toBeGreaterThan(0);
    expect(screen.getAllByText(/Tournament cancelled/).length).toBeGreaterThan(0);
  });

  it('filters the list when a status pill is clicked', async () => {
    getPaymentDashboard.mockResolvedValueOnce(samplePayload);

    render(<CoachPaymentsDashboard />);

    await waitFor(() => {
      expect(screen.getAllByText('Spring Cup').length).toBeGreaterThan(0);
    });

    const completedPill = screen.getAllByRole('button').find((btn) =>
      btn.textContent?.trim().toLowerCase() === 'completed',
    );
    expect(completedPill).toBeTruthy();
    fireEvent.click(completedPill!);

    await waitFor(() => {
      expect(screen.queryByText('Summer Slam')).toBeNull();
    });
    expect(screen.getAllByText('Spring Cup').length).toBeGreaterThan(0);
  });

  it('shows an error banner when the dashboard request fails', async () => {
    getPaymentDashboard.mockRejectedValueOnce(new Error('boom'));

    render(<CoachPaymentsDashboard />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toBeTruthy();
    });
    expect(screen.getByRole('alert').textContent).toContain('boom');
  });

  it('renders the empty state when the coach has no payments', async () => {
    getPaymentDashboard.mockResolvedValueOnce({
      payments: [],
      totals: {
        totalCount: 0,
        totalRevenueCents: 0,
        pendingCount: 0,
        completedCount: 0,
        refundedCount: 0,
      },
    });

    render(<CoachPaymentsDashboard />);

    await waitFor(() => {
      expect(screen.getByText(/No payments/i)).toBeTruthy();
    });
  });
});
