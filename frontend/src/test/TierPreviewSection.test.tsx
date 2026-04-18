import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import TierPreviewSection from '../components/player/card3d/TierPreviewSection';
import type { Player } from '../types/player';

// Stub the heavy 3D canvas — we only care about overlay markup.
vi.mock('../components/player/card3d/PlayerCard3D', () => ({
  PlayerCard3D: () => <div data-testid="card-stub" />,
}));

// Identity t() so assertions match raw translation keys (decoupled from copy).
vi.mock('../lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (k: string) => k }),
}));

const mockUseAuth = vi.fn();
vi.mock('../lib/AuthContext', () => ({
  useAuth: () => mockUseAuth(),
}));

const basePlayer: Player = {
  id: 1,
  name: 'Test',
  teamName: '',
  number: 7,
  position: 'QB',
  totalYards: 0,
  totalCatches: 0,
  totalInterceptions: 0,
  totalTouchdowns: 0,
};

function renderSection(player: Player, user: { emailConfirmed: boolean }) {
  mockUseAuth.mockReturnValue({ user });
  return render(<TierPreviewSection player={player} />);
}

describe('TierPreviewSection unlock gating', () => {
  beforeEach(() => {
    mockUseAuth.mockReset();
  });

  it('shows tier-2 email-confirm CTA when email not confirmed', () => {
    renderSection(basePlayer, { emailConfirmed: false });
    expect(screen.getByText('player.card.unlock_tier2')).toBeInTheDocument();
  });

  it('hides tier-2 overlay when email confirmed', () => {
    renderSection(basePlayer, { emailConfirmed: true });
    expect(screen.queryByText('player.card.unlock_tier2')).not.toBeInTheDocument();
  });

  it('shows tier-3 join-team CTA when player has no team', () => {
    renderSection(basePlayer, { emailConfirmed: true });
    expect(screen.getByText('player.card.unlock_tier3')).toBeInTheDocument();
  });

  it('hides tier-3 overlay when player has a team', () => {
    renderSection({ ...basePlayer, teamName: 'Bandits' }, { emailConfirmed: true });
    expect(screen.queryByText('player.card.unlock_tier3')).not.toBeInTheDocument();
  });

  it('shows tier-4 buy-card CTA when maxUnlockedCardTier < 4', () => {
    renderSection(
      { ...basePlayer, teamName: 'Bandits', maxUnlockedCardTier: 1 },
      { emailConfirmed: true },
    );
    expect(screen.getByText('player.card.unlock_tier4')).toBeInTheDocument();
  });

  it('hides tier-4 overlay when maxUnlockedCardTier >= 4', () => {
    renderSection(
      { ...basePlayer, teamName: 'Bandits', maxUnlockedCardTier: 4 },
      { emailConfirmed: true },
    );
    expect(screen.queryByText('player.card.unlock_tier4')).not.toBeInTheDocument();
  });
});
