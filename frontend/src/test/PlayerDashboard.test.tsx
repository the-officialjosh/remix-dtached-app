import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

const { mockUseAuth, mockUseLanguage, mockFetch } = vi.hoisted(() => ({
  mockUseAuth: vi.fn(),
  mockUseLanguage: vi.fn(),
  mockFetch: vi.fn(),
}));

vi.mock('../lib/AuthContext', () => ({
  useAuth: mockUseAuth,
}));

vi.mock('../lib/LanguageContext', () => ({
  useLanguage: mockUseLanguage,
}));

vi.mock('../lib/api', () => ({
  API_URL: 'http://localhost:8080/api',
  uploadImage: vi.fn(),
}));

vi.mock('../lib/utils', () => ({
  cn: (...args: string[]) => args.filter(Boolean).join(' '),
  formatRole: (r: string) => r || 'PLAYER',
}));

// Mock sub-components
vi.mock('../components/player/DigitalPlayerCard', () => ({
  default: () => <div data-testid="digital-player-card">Card</div>,
}));

vi.mock('../components/shared/SecuritySettings', () => ({
  default: () => <div data-testid="security-settings">SecuritySettings</div>,
}));

vi.mock('../components/shared/TeamSwitcher', () => ({
  default: () => <div data-testid="team-switcher">TeamSwitcher</div>,
}));

vi.mock('../components/shared/PendingInvites', () => ({
  default: () => <div data-testid="pending-invites">PendingInvites</div>,
}));

import PlayerDashboard from '../components/pages/PlayerDashboard';

describe('PlayerDashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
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
      // Profile setup form should render when no player is found
      expect(screen.getByText('Set Up Your Profile')).toBeTruthy();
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

  it('should render sidebar nav items', async () => {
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
      expect(screen.getByText('player.tab.home')).toBeTruthy();
      expect(screen.getByText('player.tab.team')).toBeTruthy();
      expect(screen.getByText('player.tab.events')).toBeTruthy();
      expect(screen.getByText('player.tab.payments')).toBeTruthy();
      expect(screen.getByText('player.tab.settings')).toBeTruthy();
    }, { timeout: 3000 });
  });

  it('should render DigitalPlayerCard after loading', async () => {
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
      expect(screen.getByTestId('digital-player-card')).toBeTruthy();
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
      expect(screen.getByTestId('team-switcher')).toBeTruthy();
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
      expect(screen.getByText('player.free_agent')).toBeTruthy();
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
      expect(screen.getByText('XYZ789')).toBeTruthy();
    }, { timeout: 3000 });
  });
});
