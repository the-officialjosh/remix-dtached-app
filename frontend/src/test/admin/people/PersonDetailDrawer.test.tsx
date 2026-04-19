import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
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
  useAuth: () => ({
    token: null,
    impersonate: vi.fn(),
  }),
}));

vi.mock('@/lib/api', () => ({
  api: { admin: {} },
}));

vi.mock('@/hooks/useToast', () => ({
  useToast: () => ({ showToast: vi.fn(), ToastOverlay: null }),
}));

import { PersonDetailDrawer } from '@/components/admin/people/PersonDetailDrawer';

const adminUser: AdminUser = {
  id: 1,
  email: 'admin@example.com',
  firstName: 'Ada',
  lastName: 'Admin',
  role: 'ADMIN',
  isActive: true,
};

const playerUser: AdminUser = {
  id: 2,
  email: 'player@example.com',
  firstName: 'Grace',
  lastName: 'Player',
  role: 'PLAYER',
  isActive: true,
};

const playerRow: AdminPlayer = {
  id: 100,
  name: 'Grace Player',
  teamName: 'Aces',
  number: 7,
  position: 'QB',
  totalYards: 0,
  totalCatches: 0,
  totalInterceptions: 0,
  totalTouchdowns: 0,
};

describe('PersonDetailDrawer', () => {
  it('renders nothing when user is null', () => {
    const { container } = render(
      <PersonDetailDrawer
        user={null}
        onClose={() => {}}
        onUserChange={() => {}}
        onUserDeleted={() => {}}
      />,
    );
    expect(container.querySelector('[role="dialog"]')).toBeNull();
  });

  it('shows only the Account tab when no player is provided', () => {
    render(
      <PersonDetailDrawer
        user={adminUser}
        onClose={() => {}}
        onUserChange={() => {}}
        onUserDeleted={() => {}}
      />,
    );
    const dialog = screen.getByRole('dialog');
    const tabButtons = Array.from(dialog.querySelectorAll('button')).map(b => b.textContent?.trim());
    expect(tabButtons).toContain('Account');
    expect(tabButtons).not.toContain('Player');
  });

  it('shows both Account and Player tabs when a player is provided', () => {
    render(
      <PersonDetailDrawer
        user={playerUser}
        player={playerRow}
        onClose={() => {}}
        onUserChange={() => {}}
        onUserDeleted={() => {}}
      />,
    );
    const dialog = screen.getByRole('dialog');
    const tabButtons = Array.from(dialog.querySelectorAll('button')).map(b => b.textContent?.trim());
    expect(tabButtons).toContain('Account');
    expect(tabButtons).toContain('Player');
  });

  it('defaults to the Player tab when a player is provided', () => {
    render(
      <PersonDetailDrawer
        user={playerUser}
        player={playerRow}
        onClose={() => {}}
        onUserChange={() => {}}
        onUserDeleted={() => {}}
      />,
    );
    // Player tab body shows the stats section heading
    expect(screen.getByRole('heading', { name: /Player Stats/i })).toBeTruthy();
  });

  it('fires onClose when the close button is clicked', () => {
    const onClose = vi.fn();
    render(
      <PersonDetailDrawer
        user={adminUser}
        onClose={onClose}
        onUserChange={() => {}}
        onUserDeleted={() => {}}
      />,
    );
    const closeButtons = screen.getAllByLabelText('Close');
    fireEvent.click(closeButtons[0]);
    expect(onClose).toHaveBeenCalled();
  });

  it('switches from Player to Account tab when clicked', () => {
    render(
      <PersonDetailDrawer
        user={playerUser}
        player={playerRow}
        onClose={() => {}}
        onUserChange={() => {}}
        onUserDeleted={() => {}}
      />,
    );
    fireEvent.click(screen.getByText('Account'));
    // Account tab shows Role label
    expect(screen.getByText('Role')).toBeTruthy();
  });
});
