import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { TeamSchedule } from '@/components/team/TeamSchedule';
import type { TeamGame } from '@/components/team/TeamSchedule';

vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  return { useLanguage: () => ({ t: stableT }) };
});

const makeGame = (overrides: Partial<TeamGame> = {}): TeamGame => ({
  id: 1,
  opponentName: 'Bandits',
  opponentSlug: 'bandits-fc',
  status: 'SCHEDULED',
  kickoffAt: '2026-06-15T14:00:00',
  ownScore: null,
  opponentScore: null,
  location: 'Field 1',
  ...overrides,
});

describe('TeamSchedule', () => {
  describe('empty states', () => {
    it('shows upcoming_empty key when no upcoming games', () => {
      render(<TeamSchedule games={[]} filter="upcoming" />);
      expect(screen.getByText('public.team.games.upcoming_empty')).toBeInTheDocument();
    });

    it('shows past_empty key when no past games', () => {
      render(<TeamSchedule games={[]} filter="past" />);
      expect(screen.getByText('public.team.games.past_empty')).toBeInTheDocument();
    });
  });

  describe('opponent display', () => {
    it('renders a link to /teams/{slug} when opponentSlug is present', () => {
      render(<TeamSchedule games={[makeGame()]} filter="upcoming" />);
      const links = screen.getAllByRole('link');
      const teamLink = links.find((l) =>
        l.getAttribute('href') === '/teams/bandits-fc',
      );
      expect(teamLink).toBeTruthy();
      expect(teamLink?.textContent).toBe('Bandits');
    });

    it('renders opponent name as plain text when opponentSlug is null', () => {
      render(
        <TeamSchedule
          games={[makeGame({ opponentSlug: null })]}
          filter="upcoming"
        />,
      );
      // No link to a team page
      const links = screen.queryAllByRole('link');
      const teamLinks = links.filter((l) => l.getAttribute('href')?.startsWith('/teams/'));
      expect(teamLinks).toHaveLength(0);
      // Name still rendered
      expect(screen.getAllByText('Bandits').length).toBeGreaterThan(0);
    });

    it('renders — when opponentName is null and no slug', () => {
      render(
        <TeamSchedule
          games={[makeGame({ opponentName: null, opponentSlug: null })]}
          filter="upcoming"
        />,
      );
      expect(screen.getAllByText('—').length).toBeGreaterThan(0);
    });
  });

  describe('status badge', () => {
    it('renders translated status badge for known status', () => {
      render(<TeamSchedule games={[makeGame({ status: 'SCHEDULED' })]} filter="upcoming" />);
      // t() returns the key; 'public.team.status.scheduled' should appear
      expect(screen.getAllByText('public.team.status.scheduled').length).toBeGreaterThan(0);
    });

    it('renders LIVE status badge', () => {
      render(<TeamSchedule games={[makeGame({ status: 'LIVE' })]} filter="upcoming" />);
      expect(screen.getAllByText('public.team.status.live').length).toBeGreaterThan(0);
    });

    it('renders raw status for unknown statuses', () => {
      render(
        <TeamSchedule games={[makeGame({ status: 'POSTPONED' })]} filter="upcoming" />,
      );
      expect(screen.getAllByText('POSTPONED').length).toBeGreaterThan(0);
    });
  });

  describe('score column', () => {
    it('shows score in past filter when scores are set', () => {
      render(
        <TeamSchedule
          games={[makeGame({ status: 'FINAL', ownScore: 21, opponentScore: 14 })]}
          filter="past"
        />,
      );
      expect(screen.getAllByText('21 – 14').length).toBeGreaterThan(0);
    });

    it('does not show score column header in upcoming filter', () => {
      render(<TeamSchedule games={[makeGame()]} filter="upcoming" />);
      expect(screen.queryByText('public.team.games.col.score')).toBeNull();
    });

    it('shows score column header in past filter', () => {
      render(
        <TeamSchedule
          games={[makeGame({ status: 'FINAL', ownScore: 7, opponentScore: 0 })]}
          filter="past"
        />,
      );
      expect(screen.getByText('public.team.games.col.score')).toBeInTheDocument();
    });
  });

  describe('location', () => {
    it('renders location when provided', () => {
      render(<TeamSchedule games={[makeGame({ location: 'Parc Jean-Drapeau' })]} filter="upcoming" />);
      expect(screen.getAllByText('Parc Jean-Drapeau').length).toBeGreaterThan(0);
    });
  });

  describe('table headers', () => {
    it('renders column headers', () => {
      render(<TeamSchedule games={[makeGame()]} filter="upcoming" />);
      expect(screen.getByText('public.team.games.col.opponent')).toBeInTheDocument();
      expect(screen.getByText('public.team.games.col.date')).toBeInTheDocument();
      expect(screen.getByText('public.team.games.col.time')).toBeInTheDocument();
      expect(screen.getByText('public.team.games.col.location')).toBeInTheDocument();
      expect(screen.getByText('public.team.games.col.status')).toBeInTheDocument();
    });
  });
});
