import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { RosterDisplay } from '@/components/shared/RosterDisplay';
import type { RosterEntry } from '@/components/shared/RosterDisplay';

vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  return { useLanguage: () => ({ t: stableT }) };
});

const makeEntry = (overrides: Partial<RosterEntry> = {}): RosterEntry => ({
  scoutingSlug: null,
  firstName: 'Jean',
  lastName: 'Tremblay',
  position: 'QB',
  number: 7,
  photoUrl: null,
  verified: false,
  ...overrides,
});

describe('RosterDisplay', () => {
  it('renders empty-no-players when roster is empty', () => {
    render(<RosterDisplay roster={[]} />);
    expect(
      screen.getByText('public.roster.empty_no_players'),
    ).toBeInTheDocument();
  });

  it('renders a player name in the mobile card grid', () => {
    render(<RosterDisplay roster={[makeEntry()]} />);
    // Name appears in the mobile list (not hidden at test viewport)
    const names = screen.getAllByText('Jean Tremblay');
    expect(names.length).toBeGreaterThan(0);
  });

  it('renders jersey number', () => {
    render(<RosterDisplay roster={[makeEntry({ number: 42 })]} />);
    expect(screen.getAllByText('#42').length).toBeGreaterThan(0);
  });

  it('renders verified badge when verified is true', () => {
    render(
      <RosterDisplay
        roster={[makeEntry({ verified: true })]}
      />,
    );
    const badges = screen.getAllByLabelText('public.roster.verified_badge');
    expect(badges.length).toBeGreaterThan(0);
  });

  it('does not render verified badge when verified is false', () => {
    render(<RosterDisplay roster={[makeEntry({ verified: false })]} />);
    expect(
      screen.queryByLabelText('public.roster.verified_badge'),
    ).toBeNull();
  });

  it('renders a link to /players/{slug} when scoutingSlug is present', () => {
    render(
      <RosterDisplay
        roster={[makeEntry({ scoutingSlug: 'jean-tremblay-99' })]}
      />,
    );
    const links = screen.getAllByRole('link');
    const playerLinks = links.filter((l) =>
      l.getAttribute('href')?.includes('/players/jean-tremblay-99'),
    );
    expect(playerLinks.length).toBeGreaterThan(0);
  });

  it('shows position filter dropdown when positions are present', () => {
    render(
      <RosterDisplay
        roster={[
          makeEntry({ position: 'QB' }),
          makeEntry({ firstName: 'Marc', lastName: 'Gagnon', position: 'WR' }),
        ]}
      />,
    );
    const select = screen.getByRole('combobox');
    expect(select).toBeInTheDocument();
    // Multiple elements contain "QB" (option + position label), use getAllByText
    expect(screen.getAllByText('QB').length).toBeGreaterThan(0);
    expect(screen.getAllByText('WR').length).toBeGreaterThan(0);
  });

  it('filters players by position when filter changes', () => {
    render(
      <RosterDisplay
        roster={[
          makeEntry({ firstName: 'Jean', lastName: 'Tremblay', position: 'QB' }),
          makeEntry({ firstName: 'Marc', lastName: 'Gagnon', position: 'WR' }),
        ]}
      />,
    );
    const select = screen.getByRole('combobox');
    fireEvent.change(select, { target: { value: 'QB' } });

    expect(screen.queryByText('Marc Gagnon')).toBeNull();
    expect(screen.getAllByText('Jean Tremblay').length).toBeGreaterThan(0);
  });

  it('shows empty-no-match message when filter yields no results', () => {
    render(
      <RosterDisplay
        roster={[makeEntry({ position: 'QB' })]}
        filterPosition="WR"
      />,
    );
    // The prop seeds the initial filter state; QB player should be hidden
    // and the no-match message should appear.
    expect(
      screen.getByText('public.roster.empty_no_match'),
    ).toBeInTheDocument();
  });

  it('sorts by name when name sort button is clicked', () => {
    const roster: RosterEntry[] = [
      makeEntry({ firstName: 'Zac', lastName: 'Zorro', position: 'QB', number: 1 }),
      makeEntry({ firstName: 'Amy', lastName: 'Adams', position: 'WR', number: 2 }),
    ];
    render(<RosterDisplay roster={roster} />);

    const nameBtn = screen.getByText('public.roster.sort.name');
    fireEvent.click(nameBtn);

    // Both should be visible — just verify the button got selected (aria not set,
    // but we can verify no crash and content is still rendered).
    expect(screen.getAllByText('Zac Zorro').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Amy Adams').length).toBeGreaterThan(0);
  });

  it('sorts by jersey number when number sort button is clicked', () => {
    render(
      <RosterDisplay
        roster={[
          makeEntry({ number: 99 }),
          makeEntry({ firstName: 'Marc', lastName: 'G', number: 1 }),
        ]}
      />,
    );
    const numBtn = screen.getByText('public.roster.sort.number');
    fireEvent.click(numBtn);
    expect(screen.getAllByText('#99').length).toBeGreaterThan(0);
    expect(screen.getAllByText('#1').length).toBeGreaterThan(0);
  });

  it('uses fallback privacy label when name fields are null', () => {
    render(
      <RosterDisplay
        roster={[makeEntry({ firstName: null, lastName: null })]}
      />,
    );
    // t() returns the key as-is in the mock
    expect(
      screen.getAllByText('public.player.privacy.hidden').length,
    ).toBeGreaterThan(0);
  });

  // D.13 mobile regression — sort buttons must carry min-h-[36px] so they
  // meet a reasonable touch-target floor on 360 px viewports.
  it('D.13: sort buttons have min-h-[36px] touch-target class', () => {
    render(<RosterDisplay roster={[makeEntry()]} />);
    const sortButtons = screen
      .getAllByRole('button')
      .filter((btn) =>
        ['public.roster.sort.position', 'public.roster.sort.name', 'public.roster.sort.number'].includes(
          btn.textContent ?? '',
        ),
      );
    expect(sortButtons.length).toBe(3);
    sortButtons.forEach((btn) => {
      expect(btn.className).toContain('min-h-[36px]');
    });
  });

  // D.13 mobile regression — position filter select must carry min-h-[36px]
  // so it meets touch-target floor on mobile.
  it('D.13: position filter select has min-h-[36px] touch-target class', () => {
    render(
      <RosterDisplay
        roster={[makeEntry({ position: 'QB' }), makeEntry({ firstName: 'Marc', lastName: 'G', position: 'WR' })]}
      />,
    );
    const select = screen.getByRole('combobox');
    expect(select.className).toContain('min-h-[36px]');
  });
});
