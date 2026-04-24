import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { translations } from '@/lib/translations';

function testTranslate(key: string): string {
  const entry = translations[key];
  if (entry) return entry.en || key;
  const last = key.split('.').pop() ?? key;
  return last.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: testTranslate }),
}));

const getEventsMock = vi.fn();
const bulkScheduleMock = vi.fn();

vi.mock('@/lib/api', () => ({
  api: {
    admin: {
      getEvents: (...a: unknown[]) => getEventsMock(...a),
      bulkSchedule: (...a: unknown[]) => bulkScheduleMock(...a),
    },
  },
}));

import ScheduleManagement from '@/components/admin/schedule/ScheduleManagement';

beforeEach(() => {
  getEventsMock.mockReset();
  bulkScheduleMock.mockReset();
  getEventsMock.mockResolvedValue([{ id: 1, name: 'Spring Cup' }]);
});

describe('ScheduleManagement', () => {
  it('shows the empty-state message when no event is selected', async () => {
    render(<ScheduleManagement />);
    await waitFor(() => expect(getEventsMock).toHaveBeenCalled());
    expect(screen.getByText(/Select an event to get started/i)).toBeTruthy();
  });

  it('adds and removes rows', async () => {
    render(<ScheduleManagement />);
    await waitFor(() => expect(getEventsMock).toHaveBeenCalled());

    fireEvent.change(screen.getByLabelText(/Select an event/i), { target: { value: '1' } });

    expect(screen.getAllByTestId('schedule-row')).toHaveLength(1);

    fireEvent.click(screen.getByRole('button', { name: /^Add Row$/i }));
    expect(screen.getAllByTestId('schedule-row')).toHaveLength(2);

    // Remove the second row
    const removeButtons = screen.getAllByLabelText(/Remove/i);
    fireEvent.click(removeButtons[1]);
    expect(screen.getAllByTestId('schedule-row')).toHaveLength(1);
  });

  it('submits a bulk-schedule payload and renders conflicts', async () => {
    bulkScheduleMock.mockResolvedValue({
      created: [{ id: 42 }],
      updated: [],
      results: [
        { slotIndex: 0, gameId: 42, action: 'CREATED' },
      ],
      conflicts: [
        { gameAId: 42, gameBId: 99, fieldId: 1, overlapStart: '2026-05-01T10:30', overlapEnd: '2026-05-01T11:00' },
      ],
    });

    render(<ScheduleManagement />);
    await waitFor(() => expect(getEventsMock).toHaveBeenCalled());

    fireEvent.change(screen.getByLabelText(/Select an event/i), { target: { value: '1' } });

    // Fill in the row
    const rows = screen.getAllByTestId('schedule-row');
    const row = rows[0];
    fireEvent.change(row.querySelector('input[type="number"][aria-label="Field"]') as HTMLInputElement, {
      target: { value: '1' },
    });
    fireEvent.change(row.querySelector('input[type="datetime-local"]') as HTMLInputElement, {
      target: { value: '2026-05-01T10:00' },
    });
    fireEvent.change(row.querySelector('input[aria-label="Home"]') as HTMLInputElement, {
      target: { value: '10' },
    });
    fireEvent.change(row.querySelector('input[aria-label="Away"]') as HTMLInputElement, {
      target: { value: '20' },
    });

    fireEvent.click(screen.getByRole('button', { name: /Submit Bulk/i }));

    await waitFor(() => expect(bulkScheduleMock).toHaveBeenCalledTimes(1));
    const payload = bulkScheduleMock.mock.calls[0][0];
    expect(payload).toMatchObject({
      eventId: 1,
      defaultDurationMinutes: 60,
      games: [
        {
          fieldId: 1,
          startTime: '2026-05-01T10:00',
          homeTeamId: 10,
          awayTeamId: 20,
          durationMinutes: 60,
        },
      ],
    });

    // Conflict is rendered in the summary panel
    await waitFor(() =>
      expect(screen.getByTestId('schedule-conflicts-panel').textContent).toMatch(/#42 ↔ #99/),
    );
  });
});
