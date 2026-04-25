import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

/**
 * Behavioural tests for the C.8 / #772 live score strip. Verifies that
 * only LIVE / HALFTIME games are rendered and that an all-scheduled
 * payload renders nothing (the strip hides itself rather than show an
 * empty state).
 */
const { mockGetSchedule } = vi.hoisted(() => ({
  mockGetSchedule: vi.fn(),
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (k: string) => k, language: 'en' }),
}));

vi.mock('@/lib/api', () => ({
  api: {
    schedule: { getSchedule: mockGetSchedule },
  },
}));

import LiveScoreStrip from '@/components/shared/LiveScoreStrip';

describe('LiveScoreStrip', () => {
  beforeEach(() => {
    mockGetSchedule.mockReset();
  });

  it('renders only LIVE / HALFTIME games with their scores', async () => {
    mockGetSchedule.mockResolvedValue({
      eventId: 1,
      eventName: 'Test',
      days: [
        {
          date: '2026-04-24',
          games: [
            {
              id: 1,
              startTime: '2026-04-24T10:00:00',
              status: 'LIVE',
              homeScore: 14,
              awayScore: 7,
              homeTeam: { id: 1, name: 'Sharks', slug: 's' },
              awayTeam: { id: 2, name: 'Wolves', slug: 'w' },
            },
            {
              id: 2,
              startTime: '2026-04-24T11:00:00',
              status: 'SCHEDULED',
              homeTeam: { id: 3, name: 'Bears', slug: 'b' },
              awayTeam: { id: 4, name: 'Eagles', slug: 'e' },
            },
            {
              id: 3,
              startTime: '2026-04-24T09:00:00',
              status: 'HALFTIME',
              homeScore: 3,
              awayScore: 0,
              homeTeam: { id: 5, name: 'Pumas', slug: 'p' },
              awayTeam: { id: 6, name: 'Lions', slug: 'l' },
            },
            {
              id: 4,
              startTime: '2026-04-24T08:00:00',
              status: 'FINAL',
              homeScore: 21,
              awayScore: 14,
              homeTeam: { id: 7, name: 'Hawks', slug: 'h' },
              awayTeam: { id: 8, name: 'Crows', slug: 'c' },
            },
          ],
        },
      ],
    });

    render(<LiveScoreStrip eventId={1} />);

    await waitFor(() => expect(screen.getByText('Sharks')).toBeInTheDocument());
    expect(screen.getByText('Wolves')).toBeInTheDocument();
    expect(screen.getByText('Pumas')).toBeInTheDocument();
    expect(screen.getByText('Lions')).toBeInTheDocument();
    expect(screen.queryByText('Bears')).toBeNull();
    expect(screen.queryByText('Hawks')).toBeNull();
    expect(screen.getByText('14')).toBeInTheDocument();
    expect(screen.getByText('schedule.live_strip.title')).toBeInTheDocument();
  });

  it('renders nothing when no games are live', async () => {
    mockGetSchedule.mockResolvedValue({
      eventId: 1,
      eventName: 'Test',
      days: [
        {
          date: '2026-04-24',
          games: [
            {
              id: 1,
              startTime: '2026-04-24T11:00:00',
              status: 'SCHEDULED',
              homeTeam: { id: 1, name: 'Bears', slug: 'b' },
              awayTeam: { id: 2, name: 'Eagles', slug: 'e' },
            },
          ],
        },
      ],
    });

    const { container } = render(<LiveScoreStrip eventId={1} />);
    await waitFor(() => expect(mockGetSchedule).toHaveBeenCalled());
    expect(container.querySelector('section')).toBeNull();
  });
});
