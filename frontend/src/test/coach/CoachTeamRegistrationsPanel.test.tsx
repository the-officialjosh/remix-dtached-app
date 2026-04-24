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

const getTeamRegistrationsWithPayments = vi.fn();
vi.mock('@/lib/api', async (importOriginal) => {
  const mod = await importOriginal<typeof import('@/lib/api')>();
  return {
    ...mod,
    api: {
      ...mod.api,
      coach: {
        ...mod.api.coach,
        getTeamRegistrationsWithPayments: (teamId: number, status?: string) =>
          getTeamRegistrationsWithPayments(teamId, status),
      },
    },
  };
});

import CoachTeamRegistrationsPanel from '@/components/coach/CoachTeamRegistrationsPanel';

const sampleRow = (id: number, eventName: string, paymentStatus: string) => ({
  id,
  eventId: 900 + id,
  eventName,
  status: 'CONFIRMED',
  paymentStatus,
  registeredAt: '2026-03-10T12:00:00Z',
  teamId: 100,
  teamName: 'Blue Dragons',
  divisionId: 10,
  divisionName: 'Open',
  packageId: 20,
  packageName: 'Team Entry',
  rosterLocked: false,
  purchasedSlots: 12,
  paidSlots: 8,
  packagePrice: '500.00',
});

const samplePayload = {
  registrations: [
    sampleRow(1, 'Spring Cup', 'COMPLETED'),
    sampleRow(2, 'Summer Slam', 'PENDING'),
    sampleRow(3, 'Fall Classic', 'REFUNDED'),
  ],
  summary: { total: 3, paid: 1, pending: 1, failed: 0, refunded: 1 },
};

describe('CoachTeamRegistrationsPanel', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders summary tiles and a row per registration', async () => {
    getTeamRegistrationsWithPayments.mockResolvedValueOnce(samplePayload);

    render(<CoachTeamRegistrationsPanel teamId={100} />);

    await waitFor(() => {
      expect(screen.getAllByText('Spring Cup').length).toBeGreaterThan(0);
    });

    expect(screen.getAllByText('Summer Slam').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Fall Classic').length).toBeGreaterThan(0);
    expect(screen.getAllByLabelText('payment-status-completed').length).toBeGreaterThan(0);
    expect(screen.getAllByLabelText('payment-status-pending').length).toBeGreaterThan(0);
    expect(screen.getAllByLabelText('payment-status-refunded').length).toBeGreaterThan(0);
  });

  it('sends paymentStatus=COMPLETED when the Paid filter is clicked', async () => {
    getTeamRegistrationsWithPayments.mockResolvedValueOnce(samplePayload);

    render(<CoachTeamRegistrationsPanel teamId={100} />);

    await waitFor(() => {
      expect(screen.getAllByText('Spring Cup').length).toBeGreaterThan(0);
    });

    getTeamRegistrationsWithPayments.mockResolvedValueOnce({
      registrations: [sampleRow(1, 'Spring Cup', 'COMPLETED')],
      summary: samplePayload.summary,
    });

    const paidPill = screen.getAllByRole('button').find((btn) =>
      btn.textContent?.trim().toLowerCase() === 'paid',
    );
    expect(paidPill).toBeTruthy();
    fireEvent.click(paidPill!);

    await waitFor(() => {
      expect(getTeamRegistrationsWithPayments).toHaveBeenCalledWith(100, 'COMPLETED');
    });
  });

  it('renders an error banner when the request fails', async () => {
    getTeamRegistrationsWithPayments.mockRejectedValueOnce(new Error('boom'));

    render(<CoachTeamRegistrationsPanel teamId={100} />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toBeTruthy();
    });
    expect(screen.getByRole('alert').textContent).toContain('boom');
  });

  it('renders the empty state when there are no registrations', async () => {
    getTeamRegistrationsWithPayments.mockResolvedValueOnce({
      registrations: [],
      summary: { total: 0, paid: 0, pending: 0, failed: 0, refunded: 0 },
    });

    render(<CoachTeamRegistrationsPanel teamId={100} />);

    await waitFor(() => {
      expect(screen.getByText(/No registrations/i)).toBeTruthy();
    });
  });
});
