import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor, act } from '@testing-library/react';
import { translations } from '@/lib/translations';
import type { AdminUser, AdminPlayer } from '@/types';

function testTranslate(key: string): string {
  const entry = translations[key];
  if (entry) return entry.en || key;
  const last = key.split('.').pop() ?? key;
  return last.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: testTranslate }),
}));

vi.mock('@/lib/AuthContext', () => ({
  useAuth: () => ({ token: 'token', impersonate: vi.fn() }),
}));

const getUsers = vi.fn();
const getPlayers = vi.fn();
const exportPlayers = vi.fn();

vi.mock('@/lib/api', () => ({
  api: {
    admin: {
      getUsers: (...args: unknown[]) => getUsers(...args),
      getPlayers: (...args: unknown[]) => getPlayers(...args),
      exportPlayers: (...args: unknown[]) => exportPlayers(...args),
    },
  },
}));

vi.mock('@/hooks/useToast', () => ({
  useToast: () => ({ showToast: vi.fn(), ToastOverlay: null }),
}));

import PeopleHub from '@/components/admin/people/PeopleHub';

const sampleUsers: AdminUser[] = [
  { id: 1, email: 'ada@example.com', firstName: 'Ada', lastName: 'Lovelace', role: 'ADMIN', isActive: true },
  { id: 2, email: 'grace@example.com', firstName: 'Grace', lastName: 'Hopper', role: 'PLAYER', isActive: true },
  { id: 3, email: 'rick@example.com', firstName: 'Rick', lastName: 'Coach', role: 'COACH', isActive: true },
];

const samplePlayers: AdminPlayer[] = [
  {
    id: 100,
    name: 'Grace Hopper',
    firstName: 'Grace',
    lastName: 'Hopper',
    teamName: 'Aces',
    number: 7,
    position: 'QB',
    totalYards: 0,
    totalCatches: 0,
    totalInterceptions: 0,
    totalTouchdowns: 0,
    linkedUserId: '2',
    isVerified: true,
  },
  // Coach Rick's child is registered under his account — the Player row's
  // user_id points at Rick (the guardian). Regression guard for #719.
  {
    id: 101,
    name: 'Ricky Jr',
    firstName: 'Ricky',
    lastName: 'Jr',
    teamName: 'Aces',
    number: 11,
    position: 'WR',
    totalYards: 0,
    totalCatches: 0,
    totalInterceptions: 0,
    totalTouchdowns: 0,
    linkedUserId: '3',
    isVerified: true,
  },
];

beforeEach(() => {
  getUsers.mockReset();
  getPlayers.mockReset();
  exportPlayers.mockReset();
  getUsers.mockResolvedValue(sampleUsers);
  getPlayers.mockResolvedValue(samplePlayers);
  window.history.replaceState({}, '', '?tab=people');
});

describe('PeopleHub', () => {
  it('defaults to the All segment and loads users', async () => {
    await act(async () => {
      render(<PeopleHub teams={[]} onUpdate={() => {}} />);
    });
    await waitFor(() => expect(getUsers).toHaveBeenCalled());
    expect(await screen.findByText('Ada Lovelace')).toBeTruthy();
    expect(screen.getByText('Rick Coach')).toBeTruthy();
  });

  it('reads the segment from the URL on mount', async () => {
    window.history.replaceState({}, '', '?tab=people&segment=players');
    await act(async () => {
      render(<PeopleHub teams={[]} onUpdate={() => {}} />);
    });
    await waitFor(() => expect(getPlayers).toHaveBeenCalled());
    // Players segment renders position column header.
    expect(await screen.findByText('Position')).toBeTruthy();
    // Grace is shown as a player row.
    expect(screen.getByText(/Grace Hopper/)).toBeTruthy();
  });

  it('switches segment and updates the URL', async () => {
    await act(async () => {
      render(<PeopleHub teams={[]} onUpdate={() => {}} />);
    });
    await waitFor(() => expect(getUsers).toHaveBeenCalled());

    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: /^Players$/ }));
    });
    await waitFor(() => {
      const params = new URLSearchParams(window.location.search);
      expect(params.get('segment')).toBe('players');
    });
  });

  it('opens the drawer on a user row click with Account tab for non-players', async () => {
    await act(async () => {
      render(<PeopleHub teams={[]} onUpdate={() => {}} />);
    });
    await waitFor(() => expect(getUsers).toHaveBeenCalled());
    await act(async () => {
      fireEvent.click(await screen.findByText('Ada Lovelace'));
    });
    const dialog = await screen.findByRole('dialog');
    const tabButtons = Array.from(dialog.querySelectorAll('button')).map(b => b.textContent?.trim());
    expect(tabButtons).toContain('Account');
    expect(tabButtons).not.toContain('Player');
  });

  it('shows Player tab when clicking a PLAYER user that has a linked player', async () => {
    await act(async () => {
      render(<PeopleHub teams={[]} onUpdate={() => {}} />);
    });
    await waitFor(() => expect(getPlayers).toHaveBeenCalled());
    await act(async () => {
      fireEvent.click(await screen.findByText('Grace Hopper'));
    });
    const dialog = await screen.findByRole('dialog');
    const tabButtons = Array.from(dialog.querySelectorAll('button')).map(b => b.textContent?.trim());
    expect(tabButtons).toContain('Account');
    expect(tabButtons).toContain('Player');
  });

  it('hides Player tab when clicking a COACH whose child is linked under their account (#719)', async () => {
    await act(async () => {
      render(<PeopleHub teams={[]} onUpdate={() => {}} />);
    });
    await waitFor(() => expect(getUsers).toHaveBeenCalled());
    await act(async () => {
      fireEvent.click(await screen.findByText('Rick Coach'));
    });
    const dialog = await screen.findByRole('dialog');
    const tabButtons = Array.from(dialog.querySelectorAll('button')).map(b => b.textContent?.trim());
    expect(tabButtons).toContain('Account');
    expect(tabButtons).not.toContain('Player');
  });
});
