import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import type { ReactNode } from 'react';

const { mockLogout, mockExitImpersonation, mockUseAuth, mockUseFeatureFlags } = vi.hoisted(() => ({
  mockLogout: vi.fn(),
  mockExitImpersonation: vi.fn(),
  mockUseAuth: vi.fn(),
  mockUseFeatureFlags: vi.fn(),
}));

vi.mock('../lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

vi.mock('../lib/AuthContext', () => ({
  useAuth: mockUseAuth,
}));

vi.mock('../lib/useFeatureFlags', () => ({
  useFeatureFlags: mockUseFeatureFlags,
}));

vi.mock('../lib/ThemeContext', () => ({
  useTheme: () => ({ theme: 'dark', toggleTheme: vi.fn(), isDark: true }),
}));

vi.mock('../components/layout/NotificationBell', () => ({
  default: () => <div data-testid="notification-bell">Bell</div>,
}));

vi.mock('motion/react', () => ({
  motion: {
    div: (props: Record<string, unknown>) => {
      const { initial, animate, exit, transition, ...rest } = props;
      return <div {...rest} />;
    },
  },
  AnimatePresence: (props: { children: ReactNode }) => <>{props.children}</>,
}));

import Header from '../components/layout/Header';

describe('Header', () => {
  const setActiveTab = vi.fn();
  const setTournamentType = vi.fn();

  const defaultProps = {
    activeTab: 'home',
    setActiveTab,
    tournamentType: '7v7' as const,
    setTournamentType,
  };

  const defaultFlags = {
    navStandings: true,
    navSchedule: true,
    navMedia: false,
    navLivestream: false,
    navEvents: true,
    tournamentToggle: true,
  };

  beforeEach(() => {
    vi.clearAllMocks();
    mockUseFeatureFlags.mockReturnValue(defaultFlags);
  });

  // ─── Unauthenticated ───

  it('should render logo', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: false, user: null, isAdmin: false, isCoach: false, isImpersonating: false, logout: mockLogout, exitImpersonation: mockExitImpersonation });

    render(<Header {...defaultProps} />);
    expect(screen.getByAltText('Dtached Logo')).toBeTruthy();
  });

  it('should render login and signup buttons when unauthenticated', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: false, user: null, isAdmin: false, isCoach: false, isImpersonating: false, logout: mockLogout, exitImpersonation: mockExitImpersonation });

    render(<Header {...defaultProps} />);
    expect(screen.getAllByText('nav.log_in').length).toBeGreaterThan(0);
    expect(screen.getAllByText('nav.sign_up').length).toBeGreaterThan(0);
  });

  it('should navigate to login when login button clicked', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: false, user: null, isAdmin: false, isCoach: false, isImpersonating: false, logout: mockLogout, exitImpersonation: mockExitImpersonation });

    render(<Header {...defaultProps} />);
    const buttons = screen.getAllByText('nav.log_in');
    fireEvent.click(buttons[0]);
    expect(setActiveTab).toHaveBeenCalledWith('login');
  });

  // ─── Authenticated ───

  it('should show user initials when authenticated without photo', () => {
    mockUseAuth.mockReturnValue({
      isAuthenticated: true,
      user: { firstName: 'John', lastName: 'Doe', email: 'john@test.com', role: 'PLAYER' },
      isAdmin: false, isCoach: false, isImpersonating: false, logout: mockLogout, exitImpersonation: mockExitImpersonation
    });

    render(<Header {...defaultProps} />);
    expect(screen.getAllByText('JD').length).toBeGreaterThan(0);
  });

  // ─── Navigation ───

  it('should render filtered nav items based on feature flags', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: false, user: null, isAdmin: false, isCoach: false, isImpersonating: false, logout: mockLogout, exitImpersonation: mockExitImpersonation });

    render(<Header {...defaultProps} />);
    expect(screen.queryByText('nav.media')).toBeNull();
    expect(screen.queryByText('nav.leaderboard')).toBeNull(); // navLeaderboard defaults to false
  });

  it('should navigate home when logo clicked', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: false, user: null, isAdmin: false, isCoach: false, isImpersonating: false, logout: mockLogout, exitImpersonation: mockExitImpersonation });

    render(<Header {...defaultProps} />);
    fireEvent.click(screen.getByAltText('Dtached Logo'));
    expect(setActiveTab).toHaveBeenCalledWith('home');
  });

  // ─── Impersonation ───

  it('should show exit impersonation in dropdown when impersonating', () => {
    mockUseAuth.mockReturnValue({
      isAuthenticated: true,
      user: { firstName: 'Jane', lastName: 'Doe', email: 'jane@test.com', role: 'PLAYER' },
      isAdmin: false, isCoach: false, isImpersonating: true, logout: mockLogout, exitImpersonation: mockExitImpersonation
    });

    render(<Header {...defaultProps} />);
    // Open the desktop dropdown
    fireEvent.click(screen.getAllByText('Jane')[0]);
    expect(screen.getByText('nav.exit_impersonation')).toBeTruthy();
  });

  it('should call exitImpersonation when exit button clicked in dropdown', () => {
    mockUseAuth.mockReturnValue({
      isAuthenticated: true,
      user: { firstName: 'Jane', lastName: 'Doe', email: 'jane@test.com', role: 'PLAYER' },
      isAdmin: false, isCoach: false, isImpersonating: true, logout: mockLogout, exitImpersonation: mockExitImpersonation
    });

    render(<Header {...defaultProps} />);
    // Open the desktop dropdown
    fireEvent.click(screen.getAllByText('Jane')[0]);
    fireEvent.click(screen.getByText('nav.exit_impersonation'));
    expect(mockExitImpersonation).toHaveBeenCalledOnce();
  });

  // ─── Contact (always visible) ───

  it('should always show contact nav item', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: false, user: null, isAdmin: false, isCoach: false, isImpersonating: false, logout: mockLogout, exitImpersonation: mockExitImpersonation });

    render(<Header {...defaultProps} />);
    expect(screen.getAllByText('nav.contact').length).toBeGreaterThan(0);
  });

  it('should always show rules nav item', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: false, user: null, isAdmin: false, isCoach: false, isImpersonating: false, logout: mockLogout, exitImpersonation: mockExitImpersonation });

    render(<Header {...defaultProps} />);
    expect(screen.getAllByText('nav.rules').length).toBeGreaterThan(0);
  });
});
