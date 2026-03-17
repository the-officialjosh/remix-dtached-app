import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import type { Player, TeamStandings } from '../types';

const { mockUseLanguage, mockUseFeatureFlags } = vi.hoisted(() => ({
  mockUseLanguage: vi.fn(),
  mockUseFeatureFlags: vi.fn(),
}));

vi.mock('../lib/LanguageContext', () => ({
  useLanguage: mockUseLanguage,
}));

vi.mock('../lib/useFeatureFlags', () => ({
  useFeatureFlags: mockUseFeatureFlags,
}));

vi.mock('motion/react', () => {
  const motionProxy = new Proxy({}, {
    get() {
      return ({ initial, animate, exit, transition, whileHover, whileTap, ...rest }: Record<string, unknown>) => <div {...rest} />;
    },
  });
  return { motion: motionProxy };
});

import LeaderboardPage from '../components/pages/LeaderboardPage';

describe('LeaderboardPage', () => {
  const onPlayerClick = vi.fn();
  const onTeamClick = vi.fn();
  const toggleCategory = vi.fn();

  const samplePlayer: Player = {
    id: 1, name: 'John Doe', teamName: 'Lions', position: 'QB', number: 7,
    photo: '', height: '6\'0', weight: '180', city: 'MTL', provinceState: 'QC',
    instagram: '', dob: '2000-01-01', gender: 'M',
    totalYards: 500, totalCatches: 20, totalInterceptions: 3, totalTouchdowns: 8,
    totalPassYards: 1200, totalPassAttempts: 100, totalPassCompletions: 60, totalSacks: 2,
    isVerified: 1, registrationStatus: 'approved',
  };

  beforeEach(() => {
    vi.clearAllMocks();
    mockUseLanguage.mockReturnValue({ t: (key: string) => key });
    mockUseFeatureFlags.mockReturnValue({ leaderboard: true });
  });

  it('should show coming soon when no players', () => {
    render(
      <LeaderboardPage
        players={[]}
        teams={[]}
        expandedCategories={{}}
        toggleCategory={toggleCategory}
        onPlayerClick={onPlayerClick}
        onTeamClick={onTeamClick}
      />
    );
    expect(screen.getByText('leaderboard.coming_soon')).toBeTruthy();
    expect(screen.getByText('leaderboard.coming_soon_desc')).toBeTruthy();
  });

  it('should show coming soon when feature flag disabled', () => {
    mockUseFeatureFlags.mockReturnValue({ leaderboard: false });

    render(
      <LeaderboardPage
        players={[samplePlayer]}
        teams={[]}
        expandedCategories={{}}
        toggleCategory={toggleCategory}
        onPlayerClick={onPlayerClick}
        onTeamClick={onTeamClick}
      />
    );
    expect(screen.getByText('leaderboard.coming_soon')).toBeTruthy();
  });

  it('should render stat category cards in coming soon mode', () => {
    render(
      <LeaderboardPage
        players={[]}
        teams={[]}
        expandedCategories={{}}
        toggleCategory={toggleCategory}
        onPlayerClick={onPlayerClick}
        onTeamClick={onTeamClick}
      />
    );
    expect(screen.getByText('leaderboard.passing')).toBeTruthy();
    expect(screen.getByText('leaderboard.receiving')).toBeTruthy();
    expect(screen.getByText('leaderboard.touchdowns')).toBeTruthy();
    expect(screen.getByText('leaderboard.receptions')).toBeTruthy();
    expect(screen.getByText('leaderboard.interceptions')).toBeTruthy();
    expect(screen.getByText('leaderboard.sacks')).toBeTruthy();
  });

  it('should render leaderboard title when data exists', () => {
    render(
      <LeaderboardPage
        players={[samplePlayer]}
        teams={[]}
        expandedCategories={{}}
        toggleCategory={toggleCategory}
        onPlayerClick={onPlayerClick}
        onTeamClick={onTeamClick}
      />
    );
    expect(screen.getByText('leaderboard.title')).toBeTruthy();
    expect(screen.getByText('leaderboard.subtitle')).toBeTruthy();
  });

  it('should render player name in stat leader card', () => {
    render(
      <LeaderboardPage
        players={[samplePlayer]}
        teams={[]}
        expandedCategories={{}}
        toggleCategory={toggleCategory}
        onPlayerClick={onPlayerClick}
        onTeamClick={onTeamClick}
      />
    );
    // Player name appears in leader cards
    expect(screen.getAllByText('John Doe').length).toBeGreaterThan(0);
  });

  it('should render ranking rows with player info', () => {
    render(
      <LeaderboardPage
        players={[samplePlayer]}
        teams={[]}
        expandedCategories={{}}
        toggleCategory={toggleCategory}
        onPlayerClick={onPlayerClick}
        onTeamClick={onTeamClick}
      />
    );
    // Player name and team info appear in ranking rows
    const playerNames = screen.getAllByText('John Doe');
    expect(playerNames.length).toBeGreaterThan(0);
  });
});
