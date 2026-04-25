import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

/**
 * A.8 follow-up (#918) — GameDetailPage renders the "Venue & Field" section
 * (amenities + weather + condition badge) when the API returns a structured
 * fieldDetail, and skips the section gracefully otherwise.
 */

const { mockGetPublic, mockFetch } = vi.hoisted(() => ({
  mockGetPublic: vi.fn(),
  mockFetch: vi.fn(),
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

describe('GameDetailPage — Venue & Field section (#918)', () => {
  beforeEach(() => {
    mockGetPublic.mockReset();
    mockFetch.mockReset();
    vi.stubGlobal('fetch', mockFetch);
  });

  it('renders venue, amenities, condition badge, and weather when fieldDetail is present', async () => {
    mockFetch.mockResolvedValue(
      jsonResponse({
        id: 7,
        homeTeam: 'Sharks',
        awayTeam: 'Wolves',
        homeScore: 0,
        awayScore: 0,
        status: 'SCHEDULED',
        field: 'North A',
        startTime: '2026-06-27T09:00:00',
        fieldDetail: {
          id: 200,
          name: 'North A',
          fieldNumber: 1,
          condition: 'GOOD',
          weatherTempCelsius: 24,
          weatherHumidityPct: 65,
          lastConditionUpdateAt: '2026-06-27T08:30:00',
          venue: {
            id: 900,
            name: 'North Complex',
            location: '123 Sportsplex Ave',
            capacity: 2500,
            amenities: { parking: true, lights: true, shade: false },
          },
        },
        statusHistory: [],
      }),
    );

    render(<GameDetailPage gameId={7} />);

    await waitFor(() => expect(screen.getByText('events.venue.heading')).toBeInTheDocument());
    expect(screen.getByText('North Complex')).toBeInTheDocument();
    expect(screen.getByText('123 Sportsplex Ave')).toBeInTheDocument();
    // Capacity row labels via t() stub
    expect(screen.getByText('events.venue.capacity')).toBeInTheDocument();
    // Enabled amenities show, disabled (shade=false) does not
    expect(screen.getByText('events.amenities.parking')).toBeInTheDocument();
    expect(screen.getByText('events.amenities.lights')).toBeInTheDocument();
    expect(screen.queryByText('events.amenities.shade')).toBeNull();
    // Condition badge
    expect(screen.getByText('events.field.condition.good')).toBeInTheDocument();
    // Weather summary text contains both numbers
    expect(screen.getByText(/24°C/)).toBeInTheDocument();
    expect(screen.getByText(/65%/)).toBeInTheDocument();
  });

  it('omits the Venue & Field section when fieldDetail is missing', async () => {
    mockFetch.mockResolvedValue(
      jsonResponse({
        id: 7,
        homeTeam: 'Sharks',
        awayTeam: 'Wolves',
        homeScore: 0,
        awayScore: 0,
        status: 'SCHEDULED',
        field: 'Side Pitch',
        startTime: '2026-06-27T09:00:00',
        statusHistory: [],
      }),
    );

    render(<GameDetailPage gameId={7} />);

    await waitFor(() => expect(screen.getByText('Sharks')).toBeInTheDocument());
    expect(screen.queryByText('events.venue.heading')).toBeNull();
  });
});
