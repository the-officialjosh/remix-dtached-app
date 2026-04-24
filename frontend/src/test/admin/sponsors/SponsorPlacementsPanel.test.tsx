import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import type { Sponsor } from '@/types/sponsor';
import type { SponsorPlacement } from '@/types/sponsorPlacement';
import type { TournamentEvent } from '@/types/event';

// Keep `t` at a stable module-level reference so useCallback/useEffect deps
// don't invalidate on every render (which triggers an infinite fetch loop
// in components that list `t` in a dependency array).
const t = (key: string) => key;
vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t }),
}));

const getEvents = vi.fn();
const getSponsorPlacements = vi.fn();

vi.mock('@/lib/api', () => ({
  api: {
    admin: {
      getEvents: (...args: unknown[]) => getEvents(...args),
      getSponsorPlacements: (...args: unknown[]) => getSponsorPlacements(...args),
      deleteSponsorPlacement: () => Promise.resolve(),
    },
  },
}));

// Neutralize the form modal so we can observe its open state without
// dragging its upload/file-fetching internals into the test.
vi.mock('@/components/admin/sponsors/SponsorPlacementFormModal', () => ({
  default: ({ open, placement }: { open: boolean; placement: SponsorPlacement | null }) =>
    open ? (
      <div
        data-testid="placement-form-modal"
        data-mode={placement ? 'edit' : 'create'}
      />
    ) : null,
}));

import SponsorPlacementsPanel from '@/components/admin/sponsors/SponsorPlacementsPanel';

const sampleEvents: TournamentEvent[] = [
  { id: 10, name: 'Summer Cup', startDate: '2024-06-01', endDate: '2024-06-03' },
  { id: 11, name: 'Winter Cup', startDate: '2024-12-01', endDate: '2024-12-03' },
];

const samplePlacements: SponsorPlacement[] = [
  {
    id: 100,
    eventId: 10,
    sponsorId: 1,
    sponsorName: 'Alpha Partner',
    sponsorLogoUrl: null,
    sponsorWebsiteUrl: null,
    slot: 'HERO',
    activeFrom: null,
    activeTo: null,
    clickCount: 42,
    createdAt: '2024-01-01T00:00:00Z',
    updatedAt: '2024-01-01T00:00:00Z',
  },
];

const sampleSponsors: Sponsor[] = [
  {
    id: 1, name: 'Alpha Partner', logoUrl: null, websiteUrl: null,
    description: null, isActive: true,
    createdAt: '2024-01-01T00:00:00Z', updatedAt: '2024-01-01T00:00:00Z',
  },
];

beforeEach(() => {
  getEvents.mockReset();
  getSponsorPlacements.mockReset();
  getEvents.mockResolvedValue(sampleEvents);
  getSponsorPlacements.mockResolvedValue(samplePlacements);
});

describe('SponsorPlacementsPanel', () => {
  it('populates the event selector with the admin events list', async () => {
    render(<SponsorPlacementsPanel sponsors={sampleSponsors} />);
    await waitFor(() => expect(getEvents).toHaveBeenCalled());
    const select = (await screen.findByLabelText(
      'admin.placements.select_event_label',
    )) as HTMLSelectElement;
    await waitFor(() => {
      const optionTexts = Array.from(select.querySelectorAll('option')).map((o) => o.textContent);
      expect(optionTexts).toContain('Summer Cup');
      expect(optionTexts).toContain('Winter Cup');
    });
  });

  it('loads placements for the selected event and shows them in the table', async () => {
    render(<SponsorPlacementsPanel sponsors={sampleSponsors} />);
    await waitFor(() => expect(getSponsorPlacements).toHaveBeenCalledWith(10));
    // Desktop table + mobile stacked card both render in jsdom (no CSS),
    // so a single row yields two "Alpha Partner" nodes.
    const nameNodes = await screen.findAllByText('Alpha Partner');
    expect(nameNodes.length).toBeGreaterThan(0);
    // Slot label is rendered from the `admin.placements.slot.<SLOT>` key.
    const heroLabels = await screen.findAllByText('admin.placements.slot.HERO');
    expect(heroLabels.length).toBeGreaterThan(0);
  });

  it('opens the assign-sponsor modal in create mode', async () => {
    render(<SponsorPlacementsPanel sponsors={sampleSponsors} />);
    await waitFor(() => expect(getSponsorPlacements).toHaveBeenCalled());

    fireEvent.click(screen.getByText('admin.placements.assign'));

    const modal = await screen.findByTestId('placement-form-modal');
    expect(modal.getAttribute('data-mode')).toBe('create');
  });

  it('refetches placements when the event selection changes', async () => {
    render(<SponsorPlacementsPanel sponsors={sampleSponsors} />);
    await waitFor(() => expect(getSponsorPlacements).toHaveBeenCalledWith(10));

    const select = screen.getByLabelText('admin.placements.select_event_label') as HTMLSelectElement;
    fireEvent.change(select, { target: { value: '11' } });

    await waitFor(() => expect(getSponsorPlacements).toHaveBeenCalledWith(11));
  });
});
