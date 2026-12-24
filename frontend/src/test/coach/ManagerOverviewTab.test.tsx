import { render, screen } from '@testing-library/react';
import { expect, it, vi } from 'vitest';
import ManagerOverviewTab from '@/components/coach/tabs/ManagerOverviewTab';
import type { Team } from '@/types';

const getPaymentSummary = vi.hoisted(() => vi.fn());
vi.mock('@/lib/api', () => ({ api: {
  coach: { getPaymentSummary },
  events: { getTeamRegistrations: async () => [] },
  notifications: { getUnreadCount: async () => ({ count: 0 }) },
} }));
vi.mock('@/lib/AuthContext', () => ({ useAuth: () => ({ token: 'test' }) }));
vi.mock('@/lib/LanguageContext', () => ({ useLanguage: () => ({ t: (key: string) => key }) }));

const team: Team = {
  id: 2, name: 'Team two', type: '7v7', division: 'U18',
  gp: 0, wins: 0, losses: 0, ties: 0, pts: 0, pf: 0, pa: 0, pd: 0, l5: '',
};

it('reports cents for the selected team without treating missing data as a cleared balance', async () => {
  getPaymentSummary.mockResolvedValue({
    teamId: 2, totalPaidCents: 1050, totalOutstandingCents: 425, verifiedPlayerIds: [1],
    rosterCount: 2, verifiedRosterCount: 1, unverifiedRosterCount: 1, payments: [],
  });
  const { rerender } = render(<ManagerOverviewTab team={team} onNavigate={vi.fn()} />);
  expect(screen.queryByText('coach.payments.cleared')).toBeNull();
  expect(await screen.findByText('$10.50')).toBeInTheDocument();
  expect(screen.getByText('$4.25')).toBeInTheDocument();
  expect(getPaymentSummary).toHaveBeenCalledWith(2);

  getPaymentSummary.mockResolvedValue({ teamId: 3, totalPaidCents: 0, totalOutstandingCents: 0, rosterCount: 0 });
  rerender(<ManagerOverviewTab team={{ ...team, id: 3 }} onNavigate={vi.fn()} />);
  expect(screen.queryByText('$10.50')).toBeNull();
  expect(await screen.findByText('coach.payments.cleared')).toBeInTheDocument();
  expect(getPaymentSummary).toHaveBeenCalledWith(3);
});
