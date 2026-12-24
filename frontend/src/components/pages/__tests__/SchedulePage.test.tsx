import { describe, it, expect, vi, beforeEach } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';

const { mockUseLanguage, mockUseFeatureFlags, mockGetSchedule } = vi.hoisted(() => ({
  mockUseLanguage: vi.fn(),
  mockUseFeatureFlags: vi.fn(),
  mockGetSchedule: vi.fn(),
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: mockUseLanguage,
}));

vi.mock('@/lib/useFeatureFlags', () => ({
  useFeatureFlags: mockUseFeatureFlags,
}));

vi.mock('@/lib/useOnlineStatus', () => ({
  useOnlineStatus: () => true,
}));

vi.mock('@/lib/api', () => ({
  api: {
    schedule: {
      getSchedule: (...args: unknown[]) => mockGetSchedule(...args),
    },
  },
}));

vi.mock('motion/react', () => {
  const motionProxy = new Proxy({}, {
    get() {
      return ({ initial, animate, exit, transition, whileHover, whileTap, ...rest }: Record<string, unknown>) => <div {...rest} />;
    },
  });
  return { motion: motionProxy };
});

import SchedulePage from '@/components/pages/SchedulePage';
import type { PublicScheduleResponse } from '@/lib/api/schedule';

describe('SchedulePage (A.4 fetch mode)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockUseLanguage.mockReturnValue({ t: (key: string) => key, language: 'en' });
    mockUseFeatureFlags.mockReturnValue({});
  });

  it('shows the current tournament agenda and lets visitors switch events', async () => {
    mockUseFeatureFlags.mockReturnValue({ schedule: true });
    mockGetSchedule.mockImplementation(async (id: number) => ({
      eventId: id, eventName: 'Cup',
      days: [{ date: '2099-07-16', games: [], agenda: [
        { id, label: id === 2 ? 'Players arrive' : 'Closing awards', startTime: '2099-07-16T10:00:00' },
      ] }],
    }));
    render(<SchedulePage publishedEvents={[
      { id: 1, name: 'Past Cup', startDate: '2001-07-16', endDate: '2001-07-17' },
      { id: 2, name: 'Next Cup', startDate: '2099-07-16', endDate: '2099-07-17' },
    ]} />);
    expect(await screen.findByText('Players arrive')).toBeTruthy();
    fireEvent.change(screen.getByRole('combobox'), { target: { value: '1' } });
    expect(await screen.findByText('Closing awards')).toBeTruthy();
    expect(screen.queryByText('Players arrive')).toBeNull();
  });

  it('renders loading skeleton while fetching', () => {
    mockGetSchedule.mockReturnValue(new Promise(() => {}));
    render(<SchedulePage eventId={1} />);
    expect(screen.getByLabelText('common.loading')).toBeTruthy();
  });

  it('renders error banner with retry on fetch failure', async () => {
    mockGetSchedule.mockRejectedValue(new Error('boom'));
    render(<SchedulePage eventId={1} />);
    await waitFor(() => {
      expect(screen.getByText('boom')).toBeTruthy();
    });
    expect(screen.getByText('common.retry')).toBeTruthy();
  });

  it('renders empty state when the event has no games', async () => {
    const empty: PublicScheduleResponse = {
      eventId: 1,
      eventName: 'Summer Cup',
      days: [],
    };
    mockGetSchedule.mockResolvedValue(empty);
    render(<SchedulePage eventId={1} />);
    await waitFor(() => {
      expect(screen.getByText('schedule.empty')).toBeTruthy();
    });
  });

  it('renders roundLabel, gameNumber and truncated notes on the card (A.9 / #731)', async () => {
    const longNotes = 'a'.repeat(80);
    const response: PublicScheduleResponse = {
      eventId: 1,
      eventName: 'Summer Cup',
      days: [
        {
          date: '2026-06-27',
          games: [
            {
              id: 42,
              startTime: '2026-06-27T10:00:00',
              status: 'SCHEDULED',
              roundLabel: 'Quarterfinal',
              gameNumber: 3,
              notes: longNotes,
              homeTeam: { id: 10, name: 'Alpha' },
              awayTeam: { id: 11, name: 'Bravo' },
              field: { id: 100, name: 'Field A' },
              division: { id: 500, name: 'Elite' },
            },
          ],
        },
      ],
    };
    mockGetSchedule.mockResolvedValue(response);

    render(<SchedulePage eventId={1} />);
    await waitFor(() => {
      expect(screen.getAllByText('Quarterfinal').length).toBeGreaterThan(0);
    });
    // Game number renders with the translation-key prefix + raw number
    // (tests stub t() to echo the key).
    const gameNumberMatches = screen.getAllByText((_content, node) =>
      !!node?.textContent?.includes('schedule.game_number') &&
      !!node?.textContent?.includes('3'),
    );
    expect(gameNumberMatches.length).toBeGreaterThan(0);
    // Notes are truncated to <= 50 chars and suffixed with an ellipsis
    // character on the card.
    const notesEl = screen
      .getAllByText((_c, node) => !!node?.textContent?.includes('\u2026'))
      .find((el) => (el.textContent ?? '').startsWith('schedule.notes'));
    expect(notesEl).toBeTruthy();
    const trimmed = (notesEl?.textContent ?? '').replace('schedule.notes', '').trim();
    expect(trimmed.length).toBeLessThanOrEqual(51); // 50 chars + ellipsis
  });

  it('renders grouped days with teams, field, division, and status', async () => {
    const response: PublicScheduleResponse = {
      eventId: 1,
      eventName: 'Summer Cup',
      days: [
        {
          date: '2026-06-27',
          games: [
            {
              id: 1,
              startTime: '2026-06-27T09:00:00',
              status: 'LIVE',
              homeScore: 14,
              awayScore: 7,
              homeTeam: { id: 10, name: 'Alpha' },
              awayTeam: { id: 11, name: 'Bravo' },
              field: { id: 100, name: 'Field A' },
              division: { id: 500, name: 'Elite' },
            },
          ],
        },
      ],
    };
    mockGetSchedule.mockResolvedValue(response);

    render(<SchedulePage eventId={1} />);
    await waitFor(() => {
      // Team names appear (both mobile card + desktop row are rendered in JSDOM).
      expect(screen.getAllByText('Alpha').length).toBeGreaterThan(0);
      expect(screen.getAllByText('Bravo').length).toBeGreaterThan(0);
    });
    expect(screen.getAllByText('Field A').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Elite').length).toBeGreaterThan(0);
    expect(screen.getAllByText('schedule.status.live').length).toBeGreaterThan(0);
  });
});

describe('SchedulePage (legacy prop mode)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockUseLanguage.mockReturnValue({ t: (key: string) => key, language: 'en' });
    mockUseFeatureFlags.mockReturnValue({});
  });

  it('renders the coming-soon hero when no games provided', () => {
    render(<SchedulePage games={[]} tournamentType="7v7" />);
    expect(screen.getByText('schedule.coming_soon')).toBeTruthy();
    expect(screen.getByText('schedule.coming_soon_desc')).toBeTruthy();
  });
});
