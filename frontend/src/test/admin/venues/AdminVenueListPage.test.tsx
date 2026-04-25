import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import type { Venue } from '@/types/venue';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

const list = vi.fn();
const del = vi.fn();

vi.mock('@/lib/api', () => ({
  api: {
    adminVenues: {
      list: (...args: unknown[]) => list(...args),
      delete: (...args: unknown[]) => del(...args),
    },
  },
}));

import AdminVenueListPage from '@/components/admin/venues/AdminVenueListPage';

const sample: Venue[] = [
  {
    id: 1,
    name: 'North Park',
    location: '123 Main St',
    capacity: 500,
    amenities: { parking: true },
    fieldCount: 3,
    createdAt: '2026-04-24T00:00:00Z',
    updatedAt: '2026-04-24T00:00:00Z',
  },
];

describe('AdminVenueListPage', () => {
  beforeEach(() => {
    list.mockReset();
    del.mockReset();
  });

  it('renders venues from the API', async () => {
    list.mockResolvedValue(sample);
    render(<AdminVenueListPage />);
    await waitFor(() => expect(screen.getByText('North Park')).toBeInTheDocument());
    expect(screen.getByText('123 Main St')).toBeInTheDocument();
  });

  it('shows empty state when no venues', async () => {
    list.mockResolvedValue([]);
    render(<AdminVenueListPage />);
    await waitFor(() => expect(screen.getByText('admin.venues.empty')).toBeInTheDocument());
  });
});
