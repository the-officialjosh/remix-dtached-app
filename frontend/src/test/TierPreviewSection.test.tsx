import { describe, it, expect, vi, beforeEach } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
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

// Player with all 12 fields required by isProfileComplete().
const completePlayer: Player = {
  ...basePlayer,
  firstName: 'Tester',
  lastName: 'McTest',
  height: '6\'0"',
  weight: '180',
  city: 'Montreal',
  provinceState: 'QC',
  dob: '1995-01-01',
  gender: 'M',
  bio: 'A test player.',
  preferredCategory: 'Mens',
};

function renderSection(player: Player, user: { emailConfirmed: boolean }) {
  mockUseAuth.mockReturnValue({ user });
  return render(<TierPreviewSection player={player} />);
}

describe('TierPreviewSection unlock gating', () => {
  beforeEach(() => {
    mockUseAuth.mockReset();
  });

  it('shows tier-2 complete-profile CTA when profile incomplete', () => {
    renderSection(basePlayer, { emailConfirmed: true });
    expect(screen.getByText('player.card.unlock_tier2')).toBeInTheDocument();
  });

  it('hides tier-2 overlay when profile complete', () => {
    renderSection(completePlayer, { emailConfirmed: false });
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

  it('opens confirmation modal when tapping an unlocked non-active tier', () => {
    const onSelect = vi.fn().mockResolvedValue(undefined);
    mockUseAuth.mockReturnValue({ user: { emailConfirmed: true } });
    render(
      <TierPreviewSection
        player={{ ...basePlayer, teamName: 'Bandits' }}
        activeTier={1}
        onSelectTier={onSelect}
      />,
    );
    // Find the tier-3 (Epic) preview button by its accessible label
    const tier3 = screen.getByRole('button', { name: /Epic/ });
    fireEvent.click(tier3);
    expect(screen.getByText('player.card.switch_title')).toBeInTheDocument();
  });

  it('always shows tier 1 (Standard) unlocked', () => {
    mockUseAuth.mockReturnValue({ user: { emailConfirmed: false } });
    render(<TierPreviewSection player={basePlayer} activeTier={1} />);
    const standard = screen.getByRole('button', { name: /Standard/ });
    expect(standard).toBeInTheDocument();
    expect(standard).not.toBeDisabled();
  });

  it('calls onAlreadyActive when tapping active Standard (tier 1)', () => {
    const onAlreadyActive = vi.fn();
    mockUseAuth.mockReturnValue({ user: { emailConfirmed: false } });
    render(
      <TierPreviewSection
        player={basePlayer}
        activeTier={1}
        onSelectTier={vi.fn()}
        onAlreadyActive={onAlreadyActive}
      />,
    );
    const standard = screen.getByRole('button', { name: /Standard/ });
    fireEvent.click(standard);
    expect(onAlreadyActive).toHaveBeenCalledTimes(1);
  });

  it('calls onAlreadyActive when tapping the currently active tier', () => {
    const onAlreadyActive = vi.fn();
    mockUseAuth.mockReturnValue({ user: { emailConfirmed: true } });
    render(
      <TierPreviewSection
        player={{ ...basePlayer, teamName: 'Bandits' }}
        activeTier={3}
        onSelectTier={vi.fn()}
        onAlreadyActive={onAlreadyActive}
      />,
    );
    const tier3 = screen.getByRole('button', { name: /Epic/ });
    fireEvent.click(tier3);
    expect(onAlreadyActive).toHaveBeenCalledTimes(1);
    expect(screen.queryByText('player.card.switch_title')).not.toBeInTheDocument();
  });
});
