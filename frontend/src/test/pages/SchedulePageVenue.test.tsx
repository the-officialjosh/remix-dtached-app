import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

/**
 * A.8 follow-up (#918) — SchedulePage shows the field-condition badge on
 * each game card when the API returns a structured field with a condition,
 * and omits it gracefully when the field is unset.
 */

const { mockGetSchedule } = vi.hoisted(() => ({
  mockGetSchedule: vi.fn(),
}));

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

vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  return { useLanguage: () => ({ t: stableT, language: 'en' }) };
});

vi.mock('@/lib/useFeatureFlags', () => ({
  useFeatureFlags: () => ({ schedule: true }),
}));

vi.mock('@/lib/useOnlineStatus', () => ({
  useOnlineStatus: () => true,
}));

vi.mock('@/components/shared/LiveScoreStrip', () => ({
  default: () => null,
}));

vi.mock('@/lib/api', () => ({
  api: {
    schedule: { getSchedule: mockGetSchedule },
  },
}));

import SchedulePage from '@/components/pages/SchedulePage';

const baseGame = {
  id: 1,
  startTime: '2026-06-27T09:00:00',
  status: 'SCHEDULED',
  homeScore: 0,
  awayScore: 0,
  homeTeam: { id: 10, name: 'Sharks' },
  awayTeam: { id: 11, name: 'Wolves' },
  division: { id: 5, name: 'Elite' },
};

describe('SchedulePage — field condition badge (#918)', () => {
  beforeEach(() => {
    mockGetSchedule.mockReset();
  });

  it('renders the condition badge when game.field.condition is present', async () => {
    mockGetSchedule.mockResolvedValue({
      eventId: 1,
      eventName: 'Summer Cup',
      days: [
        {
          date: '2026-06-27',
          games: [
            {
              ...baseGame,
              field: { id: 100, name: 'North A', condition: 'GOOD' },
            },
          ],
        },
      ],
    });

    render(<SchedulePage eventId={1} />);

    await waitFor(() => expect(screen.getAllByText('North A').length).toBeGreaterThan(0));
    // Badge label is rendered via t('events.field.condition.good') stub
    expect(screen.getAllByText('events.field.condition.good').length).toBeGreaterThan(0);
  });

  it('omits the condition badge when the field has no condition', async () => {
    mockGetSchedule.mockResolvedValue({
      eventId: 1,
      eventName: 'Summer Cup',
      days: [
        {
          date: '2026-06-27',
          games: [
            {
              ...baseGame,
              field: { id: 100, name: 'North A' },
            },
          ],
        },
      ],
    });

    render(<SchedulePage eventId={1} />);

    await waitFor(() => expect(screen.getAllByText('North A').length).toBeGreaterThan(0));
    expect(screen.queryByText('events.field.condition.good')).toBeNull();
    expect(screen.queryByText('events.field.condition.excellent')).toBeNull();
  });
});
