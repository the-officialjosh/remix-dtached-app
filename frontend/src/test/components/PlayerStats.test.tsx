import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { PlayerStats } from '@/components/shared/PlayerStats';
import type { PlayerStatEntry } from '@/components/shared/PlayerStats';

// Mock LanguageContext — t(key) returns the key so assertions are stable.
vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  return { useLanguage: () => ({ t: stableT }) };
});

describe('PlayerStats — empty state', () => {
  it('renders the section heading', () => {
    render(<PlayerStats stats={[]} />);
    expect(
      screen.getByRole('region', { name: 'public.player.stats.heading' }),
    ).toBeInTheDocument();
  });

  it('shows the empty-state message when stats array is empty', () => {
    render(<PlayerStats stats={[]} />);
    expect(
      screen.getByText('public.player.stats.empty'),
    ).toBeInTheDocument();
  });

  it('does NOT render a stat list when stats array is empty', () => {
    render(<PlayerStats stats={[]} />);
    expect(screen.queryByRole('list')).toBeNull();
  });
});

describe('PlayerStats — populated state', () => {
  function makeStats(extra: PlayerStatEntry[] = []): PlayerStatEntry[] {
    return [
      { label: 'GP', value: '10' },
      { label: 'Passing TD', value: '7' },
      { label: 'Interceptions', value: '2' },
      ...extra,
    ];
  }

  it('renders a list when stats are provided', () => {
    render(<PlayerStats stats={makeStats()} />);
    expect(screen.getByRole('list')).toBeInTheDocument();
  });

  it('renders one list item per stat entry', () => {
    render(<PlayerStats stats={makeStats()} />);
    const items = screen.getAllByRole('listitem');
    expect(items).toHaveLength(3);
  });

  it('maps GP label to the translated games-played key', () => {
    render(<PlayerStats stats={makeStats()} />);
    // t('public.player.stats.gamesPlayed') returns the key in test
    expect(
      screen.getByText('public.player.stats.gamesPlayed'),
    ).toBeInTheDocument();
  });

  it('renders non-GP stat labels as-is', () => {
    render(<PlayerStats stats={makeStats()} />);
    expect(screen.getByText('Passing TD')).toBeInTheDocument();
    expect(screen.getByText('Interceptions')).toBeInTheDocument();
  });

  it('renders stat values', () => {
    render(<PlayerStats stats={makeStats()} />);
    expect(screen.getByText('10')).toBeInTheDocument();
    expect(screen.getByText('7')).toBeInTheDocument();
    expect(screen.getByText('2')).toBeInTheDocument();
  });

  it('renders em-dash when value is null', () => {
    render(<PlayerStats stats={[{ label: 'GP', value: null }]} />);
    expect(screen.getByText('—')).toBeInTheDocument();
  });

  it('does NOT show the empty-state message when stats are present', () => {
    render(<PlayerStats stats={makeStats()} />);
    expect(
      screen.queryByText('public.player.stats.empty'),
    ).toBeNull();
  });
});
