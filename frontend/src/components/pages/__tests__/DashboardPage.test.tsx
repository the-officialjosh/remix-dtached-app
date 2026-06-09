import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render } from '@testing-library/react';

const { mockUseAuth } = vi.hoisted(() => ({ mockUseAuth: vi.fn() }));

vi.mock('@/lib/AuthContext', () => ({ useAuth: mockUseAuth }));
vi.mock('@/lib/LanguageContext', () => ({ useLanguage: () => ({ t: (k: string) => k }) }));
vi.mock('@/lib/onboarding/useOnboarding', () => ({
  useOnboarding: () => ({ replayTour: vi.fn(), setUserRole: vi.fn() }),
}));
vi.mock('@/lib/api', () => ({
  api: {
    admin: {
      getPlayers: vi.fn().mockResolvedValue([]),
      getTeams: vi.fn().mockResolvedValue([]),
      getGames: vi.fn().mockResolvedValue([]),
    },
  },
  fetchTournamentData: vi.fn().mockResolvedValue({ players: [], teams: [], games: [] }),
}));

// Mock the heavy role dashboards so we only exercise DashboardPage's own hook order.
vi.mock('@/components/pages/PlayerDashboard', () => ({ default: () => <div data-testid="player-dashboard" /> }));
vi.mock('@/components/pages/AdminPage', () => ({ default: () => <div data-testid="admin-page" /> }));
vi.mock('@/components/pages/StaffDashboard', () => ({ default: () => <div data-testid="staff-dashboard" /> }));
vi.mock('@/components/coach/dashboard/CoachDashboard', () => ({ default: () => <div data-testid="coach-dashboard" /> }));

import DashboardPage from '@/components/pages/DashboardPage';

const adminUser = {
  user: { userId: 1, role: 'ADMIN', email: 'admin@dtached.com', createdAt: null, emailConfirmed: true, accountType: null },
  token: 'tok',
  isAuthenticated: true,
  isAdmin: true,
  isCoach: false,
  isStaff: false,
  resendConfirmation: vi.fn(),
};

const loggedOut = {
  user: null,
  token: null,
  isAuthenticated: false,
  isAdmin: false,
  isCoach: false,
  isStaff: false,
  resendConfirmation: vi.fn(),
};

/**
 * Regression for #950: DashboardPage must call its hooks unconditionally.
 *
 * The admin panel renders inside DashboardPage, and entering impersonation can
 * briefly clear the user (a failed /auth/me reload calls logout()). If an early
 * `return null` guard sits ABOVE the hooks, the hook count changes between
 * renders and React throws "Rendered fewer/more hooks than expected", unmounting
 * the whole tree — the blank white screen. These tests fail on that bug and pass
 * once the guard is moved below every hook.
 */
describe('DashboardPage — Rules of Hooks (#950)', () => {
  beforeEach(() => vi.clearAllMocks());

  it('does not crash when the user transitions to null mid-session (impersonation/logout)', () => {
    mockUseAuth.mockReturnValue(adminUser);
    const { rerender } = render(<DashboardPage onNavigate={() => {}} />);

    mockUseAuth.mockReturnValue(loggedOut);
    expect(() => rerender(<DashboardPage onNavigate={() => {}} />)).not.toThrow();
  });

  it('does not crash when the user transitions from null to present (login)', () => {
    mockUseAuth.mockReturnValue(loggedOut);
    const { rerender } = render(<DashboardPage onNavigate={() => {}} />);

    mockUseAuth.mockReturnValue(adminUser);
    expect(() => rerender(<DashboardPage onNavigate={() => {}} />)).not.toThrow();
  });
});
