import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';

const {
  mockUseLanguage,
  mockGetSchedule,
  mockPatch,
} = vi.hoisted(() => ({
  mockUseLanguage: vi.fn(),
  mockGetSchedule: vi.fn(),
  mockPatch: vi.fn(),
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: mockUseLanguage,
}));

vi.mock('@/lib/api', () => ({
  api: {
    schedule: {
      getSchedule: (...args: unknown[]) => mockGetSchedule(...args),
    },
    adminGames: {
      patch: (...args: unknown[]) => mockPatch(...args),
    },
  },
}));

import AdminGameSchedulePage from '@/components/pages/AdminGameSchedulePage';
import type { PublicScheduleResponse } from '@/lib/api/schedule';

const BASE_RESPONSE: PublicScheduleResponse = {
  eventId: 1,
  eventName: 'Summer Cup',
  days: [
    {
      date: '2026-06-27',
      games: [
        {
          id: 10,
          startTime: '2026-06-27T09:00:00',
          status: 'SCHEDULED',
          roundLabel: 'R1',
          gameNumber: 1,
          homeTeam: { id: 1, name: 'Alpha' },
          awayTeam: { id: 2, name: 'Bravo' },
          field: { id: 100, name: 'Field A' },
        },
        {
          id: 11,
          startTime: '2026-06-27T10:00:00',
          status: 'SCHEDULED',
          roundLabel: 'R1',
          gameNumber: 2,
          homeTeam: { id: 3, name: 'Charlie' },
          awayTeam: { id: 4, name: 'Delta' },
          field: { id: 200, name: 'Field B' },
        },
      ],
    },
  ],
};

describe('AdminGameSchedulePage (A.9 / #731)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockUseLanguage.mockReturnValue({ t: (key: string) => key, language: 'en' });
  });

  it('renders all games grouped by day', async () => {
    mockGetSchedule.mockResolvedValue(BASE_RESPONSE);
    render(<AdminGameSchedulePage eventId={1} />);
    await waitFor(() => {
      expect(screen.getByTestId('admin-game-card-10')).toBeTruthy();
      expect(screen.getByTestId('admin-game-card-11')).toBeTruthy();
    });
    expect(screen.getByText('Alpha')).toBeTruthy();
    expect(screen.getByText('Field B')).toBeTruthy();
  });

  it('PATCHes with fieldId + startTime when a card is dropped on another', async () => {
    mockGetSchedule.mockResolvedValue(BASE_RESPONSE);
    mockPatch.mockResolvedValue({});
    render(<AdminGameSchedulePage eventId={1} />);
    await waitFor(() => {
      expect(screen.getByTestId('admin-game-card-10')).toBeTruthy();
    });

    const source = screen.getByTestId('admin-game-card-10');
    const target = screen.getByTestId('admin-game-card-11');

    // Simulate the HTML5 DnD handshake. DataTransfer API isn't implemented in
    // JSDOM, so we provide a minimal polyfill on the event.
    const dataStore: Record<string, string> = {};
    const dt = {
      effectAllowed: '',
      dropEffect: '',
      setData: (k: string, v: string) => { dataStore[k] = v; },
      getData: (k: string) => dataStore[k] ?? '',
    };

    fireEvent.dragStart(source, { dataTransfer: dt });
    fireEvent.dragOver(target, { dataTransfer: dt });
    fireEvent.drop(target, { dataTransfer: dt });

    await waitFor(() => {
      expect(mockPatch).toHaveBeenCalledWith(10, {
        fieldId: 200,
        startTime: '2026-06-27T10:00:00',
      });
    });
  });

  it('rolls back and toasts on 409 schedule conflict', async () => {
    mockGetSchedule.mockResolvedValue(BASE_RESPONSE);
    const err = Object.assign(new Error('conflict'), { status: 409 });
    mockPatch.mockRejectedValue(err);
    render(<AdminGameSchedulePage eventId={1} />);
    await waitFor(() => {
      expect(screen.getByTestId('admin-game-card-10')).toBeTruthy();
    });

    const source = screen.getByTestId('admin-game-card-10');
    const target = screen.getByTestId('admin-game-card-11');
    const dataStore: Record<string, string> = {};
    const dt = {
      effectAllowed: '',
      dropEffect: '',
      setData: (k: string, v: string) => { dataStore[k] = v; },
      getData: (k: string) => dataStore[k] ?? '',
    };
    fireEvent.dragStart(source, { dataTransfer: dt });
    fireEvent.dragOver(target, { dataTransfer: dt });
    fireEvent.drop(target, { dataTransfer: dt });

    await waitFor(() => {
      expect(
        screen.getByText('admin.games.reschedule.conflict'),
      ).toBeTruthy();
    });
  });

  it('autosaves notes on blur', async () => {
    mockGetSchedule.mockResolvedValue(BASE_RESPONSE);
    mockPatch.mockResolvedValue({});
    render(<AdminGameSchedulePage eventId={1} />);
    await waitFor(() => {
      expect(screen.getByTestId('admin-game-card-10')).toBeTruthy();
    });

    const card = screen.getByTestId('admin-game-card-10');
    const textarea = card.querySelector('textarea')!;
    fireEvent.change(textarea, { target: { value: 'new note' } });
    fireEvent.blur(textarea);

    await waitFor(() => {
      expect(mockPatch).toHaveBeenCalledWith(10, { notes: 'new note' });
    });
  });

  it('submits via the reschedule modal', async () => {
    mockGetSchedule.mockResolvedValue(BASE_RESPONSE);
    mockPatch.mockResolvedValue({});
    render(<AdminGameSchedulePage eventId={1} />);
    await waitFor(() => {
      expect(screen.getByTestId('admin-game-card-10')).toBeTruthy();
    });

    const buttons = screen.getAllByText('admin.games.reschedule.open_modal');
    fireEvent.click(buttons[0]);

    const dialog = await screen.findByRole('dialog');
    const datetime = dialog.querySelector<HTMLInputElement>('input[type="datetime-local"]')!;
    fireEvent.change(datetime, { target: { value: '2026-06-28T12:00' } });

    const select = dialog.querySelector('select')!;
    fireEvent.change(select, { target: { value: '200' } });

    const save = screen.getByText('admin.games.reschedule.save');
    fireEvent.click(save);

    await waitFor(() => {
      expect(mockPatch).toHaveBeenCalledWith(10, {
        fieldId: 200,
        startTime: '2026-06-28T12:00:00',
      });
    });
  });
});
