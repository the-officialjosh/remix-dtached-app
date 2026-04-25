import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

/**
 * Behavioural tests for AdminGameDetailPage (A.7 / #729).
 * Covers loading, populated (with admin notes + timeline user-id), and
 * error states.
 */

const { mockGetDetail } = vi.hoisted(() => ({
  mockGetDetail: vi.fn(),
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
    adminGames: { getDetail: mockGetDetail },
  },
}));

import AdminGameDetailPage from '@/components/pages/AdminGameDetailPage';

describe('AdminGameDetailPage', () => {
  beforeEach(() => {
    mockGetDetail.mockReset();
  });

  it('renders loading skeleton initially', () => {
    mockGetDetail.mockReturnValue(
      new Promise(() => {
        /* pending */
      }),
    );
    const { container } = render(<AdminGameDetailPage gameId={42} />);
    expect(container.querySelector('[aria-busy="true"]')).not.toBeNull();
  });

  it('renders admin notes and timeline with user-id fallback', async () => {
    mockGetDetail.mockResolvedValue({
      id: 42,
      homeTeam: 'Lions',
      awayTeam: 'Eagles',
      homeScore: 28,
      awayScore: 21,
      status: 'FINAL',
      field: 'B2',
      startTime: '2026-04-24T17:00:00',
      notes: 'Ref review pending',
      isForfeit: false,
      statusHistory: [
        {
          id: 1,
          from: 'LIVE',
          to: 'FINAL',
          changedAt: '2026-04-24T17:45:00',
          changedByUserId: 9,
          reason: 'time expired',
        },
      ],
    });

    render(<AdminGameDetailPage gameId={42} />);

    await waitFor(() => expect(screen.getByText('Lions')).toBeInTheDocument());
    expect(screen.getByText('Eagles')).toBeInTheDocument();
    expect(screen.getByText('game.detail.admin_notes')).toBeInTheDocument();
    expect(screen.getByText('Ref review pending')).toBeInTheDocument();
    // User id fallback when changedByName is absent
    expect(screen.getByText(/game\.detail\.user_id_fallback #9/)).toBeInTheDocument();
    // Stub admin controls exist but are disabled
    const overrideBtn = screen.getByRole('button', {
      name: /admin_override_score/,
    });
    expect(overrideBtn).toBeDisabled();
  });

  it('renders error state when fetch fails', async () => {
    mockGetDetail.mockRejectedValue(new Error('forbidden'));

    render(<AdminGameDetailPage gameId={42} />);

    await waitFor(() => expect(screen.getByText('forbidden')).toBeInTheDocument());
  });
});
