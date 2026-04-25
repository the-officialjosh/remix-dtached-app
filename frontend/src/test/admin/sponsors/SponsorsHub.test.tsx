import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import type { Sponsor } from '@/types/sponsor';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

const getSponsors = vi.fn();
const deleteSponsor = vi.fn();
const getEvents = vi.fn();
const getSponsorPlacements = vi.fn();
const deleteSponsorPlacement = vi.fn();

vi.mock('@/lib/api', () => ({
  api: {
    admin: {
      getSponsors: (...args: unknown[]) => getSponsors(...args),
      deleteSponsor: (...args: unknown[]) => deleteSponsor(...args),
      getEvents: (...args: unknown[]) => getEvents(...args),
      getSponsorPlacements: (...args: unknown[]) => getSponsorPlacements(...args),
      deleteSponsorPlacement: (...args: unknown[]) => deleteSponsorPlacement(...args),
    },
  },
}));

// The form modal pulls in file-upload/fetch plumbing we don't want to exercise
// here — replace it with a simple data-testid stub that records its props.
vi.mock('@/components/admin/sponsors/SponsorFormModal', () => ({
  default: ({ open, sponsor }: { open: boolean; sponsor: Sponsor | null }) =>
    open ? (
      <div
        data-testid="sponsor-form-modal"
        data-mode={sponsor ? 'edit' : 'create'}
        data-sponsor-name={sponsor?.name ?? ''}
      />
    ) : null,
}));

// The placements panel is tested separately — neutralize it here so switching
// tabs doesn't fire unrelated fetches.
vi.mock('@/components/admin/sponsors/SponsorPlacementsPanel', () => ({
  default: () => <div data-testid="placements-panel" />,
}));

import SponsorsHub from '@/components/admin/sponsors/SponsorsHub';

const sampleSponsors: Sponsor[] = [
  {
    id: 1, name: 'Alpha Partner', logoUrl: null, websiteUrl: null,
    description: null, isActive: true,
    createdAt: '2024-01-01T00:00:00Z', updatedAt: '2024-01-01T00:00:00Z',
  },
  {
    id: 2, name: 'Beta Corp', logoUrl: null, websiteUrl: null,
    description: null, isActive: false,
    createdAt: '2024-01-02T00:00:00Z', updatedAt: '2024-01-02T00:00:00Z',
  },
];

beforeEach(() => {
  getSponsors.mockReset();
  deleteSponsor.mockReset();
  getEvents.mockReset();
  getSponsorPlacements.mockReset();
  deleteSponsorPlacement.mockReset();
  getSponsors.mockResolvedValue(sampleSponsors);
});

describe('SponsorsHub', () => {
  it('shows the loading spinner while the sponsor list loads', async () => {
    let resolveFn: (v: Sponsor[]) => void = () => {};
    getSponsors.mockReturnValue(
      new Promise<Sponsor[]>((resolve) => {
        resolveFn = resolve;
      }),
    );

    render(<SponsorsHub />);
    expect(screen.getByText('admin.sponsors.loading')).toBeTruthy();

    // Release the pending promise so React can settle before the test ends.
    resolveFn([]);
    await waitFor(() => expect(screen.queryByText('admin.sponsors.loading')).toBeNull());
  });

  it('renders the empty state when no sponsors exist', async () => {
    getSponsors.mockResolvedValue([]);
    render(<SponsorsHub />);
    await waitFor(() => expect(screen.getByText('admin.sponsors.empty')).toBeTruthy());
  });

  it('renders sponsor rows with their names after the list loads', async () => {
    render(<SponsorsHub />);
    expect(await screen.findByText('Alpha Partner')).toBeTruthy();
    expect(screen.getByText('Beta Corp')).toBeTruthy();
  });

  it('opens the form modal in create mode when "New Sponsor" is clicked', async () => {
    render(<SponsorsHub />);
    await waitFor(() => expect(getSponsors).toHaveBeenCalled());

    fireEvent.click(screen.getByText('admin.sponsors.new'));

    const modal = await screen.findByTestId('sponsor-form-modal');
    expect(modal.getAttribute('data-mode')).toBe('create');
  });

  it('opens the form modal in edit mode with the selected sponsor when a row Edit is clicked', async () => {
    render(<SponsorsHub />);
    await waitFor(() => expect(screen.getByText('Alpha Partner')).toBeTruthy());

    const editButtons = screen.getAllByLabelText('admin.sponsors.actions.edit');
    fireEvent.click(editButtons[0]);

    const modal = await screen.findByTestId('sponsor-form-modal');
    expect(modal.getAttribute('data-mode')).toBe('edit');
    expect(modal.getAttribute('data-sponsor-name')).toBe('Alpha Partner');
  });

  it('calls window.confirm before deleting and invokes deleteSponsor when confirmed', async () => {
    const confirmSpy = vi.spyOn(window, 'confirm').mockReturnValue(true);
    deleteSponsor.mockResolvedValue(undefined);

    render(<SponsorsHub />);
    await waitFor(() => expect(screen.getByText('Alpha Partner')).toBeTruthy());

    const deleteButtons = screen.getAllByLabelText('admin.sponsors.actions.delete');
    fireEvent.click(deleteButtons[0]);

    expect(confirmSpy).toHaveBeenCalled();
    await waitFor(() => expect(deleteSponsor).toHaveBeenCalledWith(1));
    confirmSpy.mockRestore();
  });

  it('does not delete when window.confirm is dismissed', async () => {
    const confirmSpy = vi.spyOn(window, 'confirm').mockReturnValue(false);

    render(<SponsorsHub />);
    await waitFor(() => expect(screen.getByText('Alpha Partner')).toBeTruthy());

    const deleteButtons = screen.getAllByLabelText('admin.sponsors.actions.delete');
    fireEvent.click(deleteButtons[0]);

    expect(confirmSpy).toHaveBeenCalled();
    expect(deleteSponsor).not.toHaveBeenCalled();
    confirmSpy.mockRestore();
  });
});
