import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';

/**
 * Behavioural tests for the public StandingsPage. Exercises the five
 * observable states: initial loading, divisions rendered, coming-soon on
 * 404, error banner on other failures, and refetch-on-event-change.
 *
 * Issue #748 — Tournament v2 B.5.
 */

const { mockGetStandings, mockGetPublished } = vi.hoisted(() => ({
  mockGetStandings: vi.fn(),
  mockGetPublished: vi.fn(),
}));

vi.mock('motion/react', () => ({
  motion: new Proxy({}, {
    get: () => (props: Record<string, unknown>) => {
      const {
        initial: _i,
        animate: _a,
        transition: _tr,
        exit: _e,
        variants: _v,
        whileHover: _wh,
        whileTap: _wt,
        ...rest
      } = props;
      return React.createElement('div', rest);
    },
  }),
  AnimatePresence: ({ children }: { children: React.ReactNode }) =>
    React.createElement(React.Fragment, null, children),
}));

// Stable t() reference across renders — without this, the page's
// useCallback(loadStandings, [t]) sees a new dep each render and re-fires.
vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  const ctx = { t: stableT };
  return { useLanguage: () => ctx };
});

vi.mock('@/lib/api', () => ({
  api: {
    standings: { getStandings: mockGetStandings },
    events: { getPublished: mockGetPublished },
  },
}));

// Import AFTER mocks.
import StandingsPage from '@/components/pages/StandingsPage';

describe('StandingsPage', () => {
  beforeEach(() => {
    mockGetStandings.mockReset();
    mockGetPublished.mockReset();
    mockGetPublished.mockResolvedValue([]);
  });

  it('renders loading initially', () => {
    mockGetStandings.mockReturnValue(new Promise(() => { /* pending */ }));
    render(<StandingsPage />);
    expect(screen.getByText('standings.loading')).toBeInTheDocument();
  });

  it('renders divisions + rows when API resolves', async () => {
    mockGetStandings.mockResolvedValue({
      eventId: 1,
      eventName: 'Summer Cup',
      updatedAt: null,
      divisions: [
        {
          divisionId: 10,
          divisionName: 'Elite',
          entries: [
            {
              rank: 1, teamId: 7, teamName: 'Alpha',
              wins: 3, losses: 0, ties: 0, gamesPlayed: 3,
              pointsFor: 70, pointsAgainst: 30, pointsDifferential: 40,
              tournamentPoints: 9, winPct: '1.0000', seed: 1,
            },
          ],
        },
      ],
    });

    render(<StandingsPage />);

    await waitFor(() =>
      expect(screen.getByText('Summer Cup')).toBeInTheDocument(),
    );
    expect(screen.getByText('Elite')).toBeInTheDocument();
    expect(screen.getByText('Alpha')).toBeInTheDocument();
    expect(screen.getByText('9')).toBeInTheDocument();
  });

  it('renders coming-soon when API rejects with 404', async () => {
    const err = Object.assign(new Error('no_published_event'), { status: 404 });
    mockGetStandings.mockRejectedValue(err);

    render(<StandingsPage />);

    await waitFor(() =>
      expect(screen.getByText('standings.coming_soon')).toBeInTheDocument(),
    );
    expect(screen.getByText('standings.coming_soon_desc')).toBeInTheDocument();
  });

  it('renders error banner on non-404 errors', async () => {
    const err = Object.assign(new Error('boom'), { status: 500 });
    mockGetStandings.mockRejectedValue(err);

    render(<StandingsPage />);

    await waitFor(() =>
      expect(screen.getByText('standings.error_load')).toBeInTheDocument(),
    );
  });

  it('refetches when the event dropdown changes', async () => {
    mockGetPublished.mockResolvedValue([
      { id: 1, name: 'Summer Cup', startDate: '2026-06-01', endDate: '2026-06-03' },
      { id: 2, name: 'Fall Classic', startDate: '2026-10-01', endDate: '2026-10-03' },
    ]);
    mockGetStandings.mockResolvedValue({
      eventId: 1,
      eventName: 'Summer Cup',
      updatedAt: null,
      divisions: [],
    });

    render(<StandingsPage />);

    const select = await screen.findByTestId('standings-event-select');
    // First load completed (no eventId).
    await waitFor(() => expect(mockGetStandings).toHaveBeenCalledTimes(1));

    fireEvent.change(select, { target: { value: '2' } });

    await waitFor(() => expect(mockGetStandings).toHaveBeenCalledTimes(2));
    expect(mockGetStandings).toHaveBeenLastCalledWith(2);
  });
});
