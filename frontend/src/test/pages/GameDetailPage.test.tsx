import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

/**
 * Behavioural tests for the public GameDetailPage (A.7 / #729).
 * Covers loading, populated (with timeline), and error states.
 */

const { mockGetPublic, mockFetch } = vi.hoisted(() => ({
  mockGetPublic: vi.fn(),
  mockFetch: vi.fn(),
}));

vi.mock('motion/react', () => ({
  motion: new Proxy(
    {},
    {
      get: () => (props: Record<string, unknown>) => {
        const { initial: _i, animate: _a, transition: _tr, exit: _e, ...rest } = props;
        return React.createElement('div', rest);
      },
    },
  ),
  AnimatePresence: ({ children }: { children: React.ReactNode }) =>
    React.createElement(React.Fragment, null, children),
}));

vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  const ctx = { t: stableT, language: 'en' };
  return { useLanguage: () => ctx };
});

vi.mock('@/lib/useOnlineStatus', () => ({
  useOnlineStatus: () => true,
}));

vi.mock('@/lib/api', () => ({
  api: {
    games: { getPublic: mockGetPublic },
  },
}));

import GameDetailPage from '@/components/pages/GameDetailPage';

function jsonResponse(body: unknown, headers: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), {
    status: 200,
    headers: { 'Content-Type': 'application/json', ...headers },
  });
}

describe('GameDetailPage', () => {
  beforeEach(() => {
    mockGetPublic.mockReset();
    mockFetch.mockReset();
    vi.stubGlobal('fetch', mockFetch);
  });

  it('renders loading skeleton initially', () => {
    mockFetch.mockReturnValue(
      new Promise(() => {
        /* pending */
      }),
    );
    const { container } = render(<GameDetailPage gameId={7} />);
    expect(container.querySelector('[aria-busy="true"]')).not.toBeNull();
  });

  it('renders header, score, and status timeline when populated', async () => {
    mockFetch.mockResolvedValue(
      jsonResponse({
        id: 7,
        homeTeam: 'Sharks',
        awayTeam: 'Wolves',
        homeScore: 21,
        awayScore: 14,
        status: 'FINAL',
        field: 'A1',
        startTime: '2026-04-24T15:00:00',
        statusHistory: [
          {
            id: 2,
            from: 'LIVE',
            to: 'FINAL',
            changedAt: '2026-04-24T16:00:00',
            changedByName: 'Alex Diallo',
            reason: 'final whistle',
          },
          {
            id: 1,
            from: 'SCHEDULED',
            to: 'LIVE',
            changedAt: '2026-04-24T15:00:00',
          },
        ],
      }),
    );

    render(<GameDetailPage gameId={7} />);

    await waitFor(() => expect(screen.getByText('Sharks')).toBeInTheDocument());
    expect(screen.getByText('Wolves')).toBeInTheDocument();
    expect(screen.getByText('21')).toBeInTheDocument();
    expect(screen.getByText('14')).toBeInTheDocument();
    expect(screen.getByText('game.detail.timeline_title')).toBeInTheDocument();
    expect(screen.getByText('Alex Diallo')).toBeInTheDocument();
    expect(screen.getByText('final whistle')).toBeInTheDocument();
  });

  it('renders error state when fetch fails', async () => {
    mockFetch.mockRejectedValue(new Error('boom'));

    render(<GameDetailPage gameId={7} />);

    await waitFor(() => expect(screen.getByText('boom')).toBeInTheDocument());
  });
});
