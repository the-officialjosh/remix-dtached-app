import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

const { mockUseAuth, mockUseLanguage, mockFetch } = vi.hoisted(() => ({
  mockUseAuth: vi.fn(),
  mockUseLanguage: vi.fn(),
  mockFetch: vi.fn(),
}));

vi.mock('@/lib/AuthContext', () => ({
  useAuth: mockUseAuth,
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: mockUseLanguage,
}));

vi.mock('@/lib/api', async (importOriginal) => {
  const actual = await importOriginal<Record<string, unknown>>();
  return { ...actual, API_URL: 'http://localhost:8080/api', uploadImage: vi.fn() };
});

vi.mock('@/lib/utils', () => ({
  cn: (...args: string[]) => args.filter(Boolean).join(' '),
  formatRole: (r: string) => r || 'PLAYER',
}));

// Mock sub-components
vi.mock('@/components/player/card3d/PlayerCard3D', () => ({
  PlayerCard3D: () => <div data-testid="player-card-3d">Card</div>,
}));

vi.mock('@/components/player/card3d/ShareButton', () => ({
  default: () => <button data-testid="share-button">Share</button>,
}));

vi.mock('@/components/player/card3d/TierPreviewSection', () => ({
  default: () => <div data-testid="tier-preview-section">Tiers</div>,
}));

vi.mock('@/components/shared/SecuritySettings', () => ({
  default: () => <div data-testid="security-settings">SecuritySettings</div>,
}));

vi.mock('@/components/player/PlayerProfileTab', () => ({
  default: () => <div data-testid="player-profile-tab">PlayerProfileTab</div>,
}));

vi.mock('@/components/player/PlayerSecurityTab', () => ({
  default: () => <div data-testid="player-security-tab">PlayerSecurityTab</div>,
}));

vi.mock('@/components/player/PlayerSettingsNewTab', () => ({
  default: () => <div data-testid="player-settings-new-tab">PlayerSettingsNewTab</div>,
}));

vi.mock('@/components/shared/TeamSwitcher', () => ({
  default: () => <div data-testid="team-switcher">TeamSwitcher</div>,
}));

vi.mock('@/components/shared/PendingInvites', () => ({
  default: () => <div data-testid="pending-invites">PendingInvites</div>,
}));

vi.mock('@/lib/onboarding/useOnboarding', () => ({
  useOnboarding: () => ({
    state: { status: 'completed', currentStep: 0, role: 'PLAYER', completedAt: null, skippedAt: null },
    isActive: false,
    currentStepDef: null,
    totalSteps: 0,
    startTour: vi.fn(),
    nextStep: vi.fn(),
    prevStep: vi.fn(),
    skipTour: vi.fn(),
    finishTour: vi.fn(),
    replayTour: vi.fn(),
    dismissWelcome: vi.fn(),
    showWelcome: false,
    setUserRole: vi.fn(),
  }),
}));

vi.mock('@/components/layout/NotificationBell', () => ({
  default: () => <div data-testid="notification-bell">Bell</div>,
}));

import PlayerDashboard from '@/components/pages/PlayerDashboard';
import { clearCache } from '../../../lib/api';

describe('PlayerDashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    // api.players.getMe() now uses the SWR cache — clear it so one test's fetch
    // response (or an unresolved in-flight promise) can't leak into the next test.
    clearCache();
    mockUseAuth.mockReturnValue({
      user: { firstName: 'John', lastName: 'Doe', role: 'PLAYER', photoUrl: null },
      token: 'test-token',
    });
    mockUseLanguage.mockReturnValue({ t: (key: string) => key });
    global.fetch = mockFetch;
  });

  it('should show loading spinner initially', () => {
    mockFetch.mockReturnValue(new Promise(() => {}));

    render(<PlayerDashboard />);
    const spinner = document.querySelector('.animate-spin');
    expect(spinner).toBeTruthy();
  });

  it('should show profile setup when no player data', async () => {
    // /players/me returns 404 → no player
    mockFetch.mockImplementation((url: string) => {
      if (url.includes('/players/me')) return Promise.resolve({ ok: false, status: 404 });
      return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
    });

    render(<PlayerDashboard />);

    await waitFor(() => {
      // Profile setup wizard should render when no player is found
      expect(screen.getByText('wizard.title')).toBeTruthy();
    }, { timeout: 3000 });
  });

  it('should render player name and overview after loading', async () => {
    const playerData = {
      id: 1, name: 'John Doe', firstName: 'John', lastName: 'Doe',
      teamName: 'Lions', position: 'QB', playerTag: 'ABC123',
      isVerified: 1, number: 7,
    };

    mockFetch.mockImplementation((url: string) => {
      if (url.includes('/players/me')) return Promise.resolve({ ok: true, json: () => Promise.resolve(playerData) });
      if (url.includes('/my/requests')) return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
      if (url.includes('/payments/my')) return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
      if (url.includes('/events/my-registrations')) return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
      if (url.includes('/payments/tiers')) return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
      if (url.includes('/teams')) return Promise.resolve({ ok: true, json: () => Promise.resolve([{ name: 'Lions', coachName: 'Coach K' }]) });
      return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
    });

    render(<PlayerDashboard />);

    await waitFor(() => {
      expect(screen.getByText('John Doe')).toBeTruthy();
    }, { timeout: 3000 });
  });

  it('should render bottom tab bar items', async () => {
    const playerData = {
      id: 1, name: 'John Doe', firstName: 'John', lastName: 'Doe',
      teamName: null, position: 'QB', playerTag: 'ABC123',
      isVerified: 0, number: 7,
    };

    mockFetch.mockImplementation((url: string) => {
      if (url.includes('/players/me')) return Promise.resolve({ ok: true, json: () => Promise.resolve(playerData) });
      return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
    });

    render(<PlayerDashboard />);

    await waitFor(() => {
      // 4 primary mobile tabs: Home, Team, Payments, Profile
      expect(screen.getAllByText('player.tab.home').length).toBeGreaterThan(0);
      expect(screen.getAllByText('player.tab.team').length).toBeGreaterThan(0);
      expect(screen.getAllByText('player.tab.payments').length).toBeGreaterThan(0);
      expect(screen.getAllByText('player.tab.profile').length).toBeGreaterThan(0);
    }, { timeout: 3000 });
  });

  it('should render PlayerCard3D after loading', async () => {
    const playerData = {
      id: 1, name: 'John Doe', firstName: 'John', lastName: 'Doe',
      teamName: 'Lions', position: 'QB', playerTag: 'ABC123',
      isVerified: 1, number: 7,
    };

    mockFetch.mockImplementation((url: string) => {
      if (url.includes('/players/me')) return Promise.resolve({ ok: true, json: () => Promise.resolve(playerData) });
      if (url.includes('/teams')) return Promise.resolve({ ok: true, json: () => Promise.resolve([{ name: 'Lions' }]) });
      return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
    });

    render(<PlayerDashboard />);

    await waitFor(() => {
      expect(screen.getByTestId('player-card-3d')).toBeTruthy();
    }, { timeout: 3000 });
  });

  it('should render TeamSwitcher', async () => {
    const playerData = {
      id: 1, name: 'John Doe', firstName: 'John', lastName: 'Doe',
      position: 'QB', playerTag: 'ABC123', isVerified: 0, number: 7,
    };

    mockFetch.mockImplementation((url: string) => {
      if (url.includes('/players/me')) return Promise.resolve({ ok: true, json: () => Promise.resolve(playerData) });
      return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
    });

    render(<PlayerDashboard />);

    await waitFor(() => {
      expect(screen.getAllByTestId('team-switcher').length).toBeGreaterThan(0);
    }, { timeout: 3000 });
  });

  it('should show free agent badge when no team', async () => {
    const playerData = {
      id: 1, name: 'John Doe', firstName: 'John', lastName: 'Doe',
      teamName: null, position: 'QB', playerTag: 'ABC123',
      isVerified: 0, number: 7,
    };

    mockFetch.mockImplementation((url: string) => {
      if (url.includes('/players/me')) return Promise.resolve({ ok: true, json: () => Promise.resolve(playerData) });
      return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
    });

    render(<PlayerDashboard />);

    await waitFor(() => {
      const freeAgentElements = screen.getAllByText('player.free_agent');
      expect(freeAgentElements.length).toBeGreaterThan(0);
    }, { timeout: 3000 });
  });

  it('should display player tag', async () => {
    const playerData = {
      id: 1, name: 'John Doe', firstName: 'John', lastName: 'Doe',
      teamName: 'Lions', position: 'QB', playerTag: 'XYZ789',
      isVerified: 1, number: 7,
    };

    mockFetch.mockImplementation((url: string) => {
      if (url.includes('/players/me')) return Promise.resolve({ ok: true, json: () => Promise.resolve(playerData) });
      if (url.includes('/teams')) return Promise.resolve({ ok: true, json: () => Promise.resolve([{ name: 'Lions' }]) });
      return Promise.resolve({ ok: true, json: () => Promise.resolve([]) });
    });

    render(<PlayerDashboard />);

    await waitFor(() => {
      expect(screen.getAllByText('XYZ789').length).toBeGreaterThan(0);
    }, { timeout: 3000 });
  });
});
