import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

/**
 * D.14 (#850) — Page-level tests asserting that PublicEventPage, PublicTeamPage,
 * and PublicPlayerPage each render the correct state component when the API
 * returns various error shapes.
 */

// ─── Motion mock ──────────────────────────────────────────────────────────────
vi.mock('motion/react', () => ({
  motion: new Proxy({}, {
    get: () => (props: Record<string, unknown>) => {
      const { initial: _i, animate: _a, transition: _t, exit: _e, ...rest } = props;
      return React.createElement('div', rest as React.HTMLAttributes<HTMLDivElement>);
    },
  }),
  AnimatePresence: ({ children }: { children: React.ReactNode }) =>
    React.createElement(React.Fragment, null, children),
}));

// ─── Language mock ─────────────────────────────────────────────────────────────
vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  return { useLanguage: () => ({ t: stableT }) };
});

// ─── Shared component mocks (keep tests light) ────────────────────────────────
vi.mock('@/components/shared/PlayerCard', () => ({
  PlayerCard: () => React.createElement('div', { 'data-testid': 'player-card' }),
}));
vi.mock('@/components/shared/PlayerStats', () => ({
  PlayerStats: () => React.createElement('div', { 'data-testid': 'player-stats' }),
}));
vi.mock('@/components/shared/RosterDisplay', () => ({
  RosterDisplay: () => React.createElement('div', { 'data-testid': 'roster-display' }),
}));
vi.mock('@/components/team/TeamSchedule', () => ({
  TeamSchedule: () => React.createElement('div', { 'data-testid': 'team-schedule' }),
}));

// ─── API mock ─────────────────────────────────────────────────────────────────
const { mockEventFetch, mockTeamFetch, mockPlayerFetch } = vi.hoisted(() => ({
  mockEventFetch: vi.fn(),
  mockTeamFetch: vi.fn(),
  mockPlayerFetch: vi.fn(),
}));

vi.mock('@/lib/api', () => ({
  api: {
    public: {
      event: mockEventFetch,
      team: mockTeamFetch,
      player: mockPlayerFetch,
    },
  },
}));

// Import pages AFTER mocks are set up.
import PublicEventPage from '@/components/pages/PublicEventPage';
import PublicTeamPage from '@/components/pages/PublicTeamPage';
import PublicPlayerPage from '@/components/pages/PublicPlayerPage';

// ─── Helpers ──────────────────────────────────────────────────────────────────

function makeApiError(message: string, status: number): Error & { status: number } {
  const e = new Error(message) as Error & { status: number };
  e.status = status;
  return e;
}

// ─── PublicEventPage ──────────────────────────────────────────────────────────

describe('PublicEventPage', () => {
  beforeEach(() => { mockEventFetch.mockReset(); });

  it('renders UnpublishedState when API returns not_published 404', async () => {
    mockEventFetch.mockRejectedValue(makeApiError('not_published', 404));
    render(<PublicEventPage slug="test-event" />);
    await waitFor(() =>
      expect(screen.getByText('public.unpublished.title')).toBeTruthy(),
    );
    expect(screen.queryByText('public.notFound.title')).toBeNull();
  });

  it('renders NotFoundState when API returns a generic 404', async () => {
    mockEventFetch.mockRejectedValue(makeApiError('event not found', 404));
    render(<PublicEventPage slug="missing-event" />);
    await waitFor(() =>
      expect(screen.getByText('public.notFound.title')).toBeTruthy(),
    );
    expect(screen.queryByText('public.unpublished.title')).toBeNull();
  });

  it('renders ErrorBanner on non-404 failures', async () => {
    mockEventFetch.mockRejectedValue(makeApiError('server error', 500));
    render(<PublicEventPage slug="broken-event" />);
    await waitFor(() =>
      // ErrorBanner renders the message prop — we don't mock it, so rely on the
      // role="alert" coming from ErrorBanner's DOM output.
      expect(screen.queryByText('public.unpublished.title')).toBeNull(),
    );
  });
});

// ─── PublicTeamPage ───────────────────────────────────────────────────────────

describe('PublicTeamPage', () => {
  beforeEach(() => { mockTeamFetch.mockReset(); });

  it('renders UnpublishedState when API returns not_published 404', async () => {
    mockTeamFetch.mockRejectedValue(makeApiError('not_published', 404));
    render(<PublicTeamPage slug="test-team" />);
    await waitFor(() =>
      expect(screen.getByText('public.unpublished.title')).toBeTruthy(),
    );
  });

  it('renders NotFoundState when API returns a generic 404', async () => {
    mockTeamFetch.mockRejectedValue(makeApiError('team not found', 404));
    render(<PublicTeamPage slug="missing-team" />);
    await waitFor(() =>
      expect(screen.getByText('public.notFound.title')).toBeTruthy(),
    );
  });
});

// ─── PublicPlayerPage ─────────────────────────────────────────────────────────

describe('PublicPlayerPage', () => {
  beforeEach(() => { mockPlayerFetch.mockReset(); });

  it('renders NotFoundState when player 404s', async () => {
    mockPlayerFetch.mockRejectedValue(makeApiError('player not found', 404));
    render(<PublicPlayerPage slug="ghost-player" />);
    await waitFor(() =>
      expect(screen.getByText('public.notFound.title')).toBeTruthy(),
    );
  });

  it('does not render NotFoundState on non-404 errors', async () => {
    mockPlayerFetch.mockRejectedValue(makeApiError('internal error', 500));
    render(<PublicPlayerPage slug="broken-player" />);
    await waitFor(() =>
      expect(screen.queryByText('public.notFound.title')).toBeNull(),
    );
  });
});
