import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import type { Venue, VenueField } from '@/types/venue';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

const venuesList = vi.fn();
const fieldsList = vi.fn();
const fieldsDelete = vi.fn();
const fieldsBulk = vi.fn();

vi.mock('@/lib/api', () => ({
  api: {
    adminVenues: { list: (...a: unknown[]) => venuesList(...a) },
    adminFields: {
      listByVenue: (...a: unknown[]) => fieldsList(...a),
      delete: (...a: unknown[]) => fieldsDelete(...a),
      bulkCondition: (...a: unknown[]) => fieldsBulk(...a),
    },
  },
}));

import AdminFieldListPage from '@/components/admin/fields/AdminFieldListPage';

const venues: Venue[] = [
  { id: 1, name: 'North Park', location: 'A', capacity: 100, amenities: null,
    fieldCount: 2, createdAt: 't', updatedAt: 't' },
];

const fields: VenueField[] = [
  { id: 10, venueId: 1, name: 'Field A', fieldNumber: 1, fieldCondition: 'GOOD',
    weatherTempCelsius: 20, weatherHumidityPct: 60, lastConditionUpdateAt: null,
    capacity: null, surfaceType: 'GRASS', status: 'AVAILABLE',
    createdAt: 't', updatedAt: 't' },
];

describe('AdminFieldListPage', () => {
  beforeEach(() => {
    venuesList.mockReset();
    fieldsList.mockReset();
  });

  it('loads venues, then fields for the first venue, and renders them', async () => {
    venuesList.mockResolvedValue(venues);
    fieldsList.mockResolvedValue(fields);
    render(<AdminFieldListPage />);
    await waitFor(() => expect(screen.getByText(/Field A/)).toBeInTheDocument());
    expect(fieldsList).toHaveBeenCalledWith(1);
    // condition label rendered (translation key passes through in tests).
    expect(screen.getByText('admin.fields.condition.GOOD')).toBeInTheDocument();
  });
});
