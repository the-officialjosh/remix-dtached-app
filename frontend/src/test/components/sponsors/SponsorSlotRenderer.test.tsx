import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

const useSponsorsForEventMock = vi.fn();

vi.mock('@/components/sponsors/useSponsorsForEvent', () => ({
  useSponsorsForEvent: (...args: unknown[]) => useSponsorsForEventMock(...args),
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

// Stub out each slot component with a simple identifier-bearing div so we can
// assert which component was chosen and what sponsors were passed to it.
vi.mock('@/components/sponsors/slots/HeroSlot', () => ({
  HeroSlot: ({ sponsors }: { sponsors: PublicSponsor[] }) => (
    <div data-testid="hero-slot">{sponsors.map((s) => s.name).join(',')}</div>
  ),
}));
vi.mock('@/components/sponsors/slots/ScheduleBannerSlot', () => ({
  ScheduleBannerSlot: ({ sponsors }: { sponsors: PublicSponsor[] }) => (
    <div data-testid="schedule-slot">{sponsors.length}</div>
  ),
}));
vi.mock('@/components/sponsors/slots/StandingsBannerSlot', () => ({
  StandingsBannerSlot: () => <div data-testid="standings-slot" />,
}));
vi.mock('@/components/sponsors/slots/LivestreamPanelSlot', () => ({
  LivestreamPanelSlot: () => <div data-testid="livestream-slot" />,
}));
vi.mock('@/components/sponsors/slots/RecapSectionSlot', () => ({
  RecapSectionSlot: () => <div data-testid="recap-slot" />,
}));
vi.mock('@/components/sponsors/slots/MediaGallerySlot', () => ({
  MediaGallerySlot: () => <div data-testid="media-slot" />,
}));
vi.mock('@/components/sponsors/slots/FooterSlot', () => ({
  FooterSlot: () => <div data-testid="footer-slot" />,
}));
vi.mock('@/components/sponsors/slots/TeamPageSlot', () => ({
  TeamPageSlot: () => <div data-testid="team-slot" />,
}));

import { SponsorSlotRenderer } from '@/components/sponsors/SponsorSlotRenderer';

const heroSponsor: PublicSponsor = {
  placementId: 1, name: 'HeroCo', logoUrl: null, websiteUrl: null, slot: 'HERO',
};
const footerSponsor: PublicSponsor = {
  placementId: 2, name: 'FootCo', logoUrl: null, websiteUrl: null, slot: 'FOOTER',
};

describe('SponsorSlotRenderer', () => {
  beforeEach(() => {
    useSponsorsForEventMock.mockReset();
  });

  it('renders nothing while loading', () => {
    useSponsorsForEventMock.mockReturnValue({ sponsors: [], loading: true, error: null });
    const { container } = render(<SponsorSlotRenderer slot="HERO" eventSlug="x" />);
    expect(container.firstChild).toBeNull();
  });

  it('renders nothing on error', () => {
    useSponsorsForEventMock.mockReturnValue({ sponsors: [], loading: false, error: new Error('nope') });
    const { container } = render(<SponsorSlotRenderer slot="HERO" eventSlug="x" />);
    expect(container.firstChild).toBeNull();
  });

  it('renders nothing when the sponsor list is empty', () => {
    useSponsorsForEventMock.mockReturnValue({ sponsors: [], loading: false, error: null });
    const { container } = render(<SponsorSlotRenderer slot="HERO" eventSlug="x" />);
    expect(container.firstChild).toBeNull();
  });

  it('renders nothing when sponsors exist but none match the requested slot', () => {
    useSponsorsForEventMock.mockReturnValue({ sponsors: [footerSponsor], loading: false, error: null });
    const { container } = render(<SponsorSlotRenderer slot="HERO" eventSlug="x" />);
    expect(container.firstChild).toBeNull();
  });

  it('renders the matching slot component with only matching sponsors', () => {
    useSponsorsForEventMock.mockReturnValue({
      sponsors: [heroSponsor, footerSponsor],
      loading: false,
      error: null,
    });
    render(<SponsorSlotRenderer slot="HERO" eventSlug="x" />);
    expect(screen.getByTestId('hero-slot').textContent).toBe('HeroCo');
    expect(screen.queryByTestId('footer-slot')).toBeNull();
  });

  it('passes className through to the wrapping <section>', () => {
    useSponsorsForEventMock.mockReturnValue({
      sponsors: [heroSponsor],
      loading: false,
      error: null,
    });
    const { container } = render(
      <SponsorSlotRenderer slot="HERO" eventSlug="x" className="my-test-class" />,
    );
    const section = container.querySelector('section');
    expect(section).not.toBeNull();
    expect(section!.className).toContain('my-test-class');
  });
});
