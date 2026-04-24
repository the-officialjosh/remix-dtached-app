import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

// Force reduced motion so the rotation window stays on the first sponsor for
// deterministic assertions.
vi.mock('@/lib/useReducedMotion', () => ({
  useReducedMotion: () => true,
}));

import { LivestreamPanelSlot } from '@/components/sponsors/slots/LivestreamPanelSlot';

function makeSponsor(i: number, overrides: Partial<PublicSponsor> = {}): PublicSponsor {
  return {
    placementId: i,
    name: `Sponsor ${i}`,
    logoUrl: null,
    websiteUrl: `https://sponsor-${i}.example.com`,
    slot: 'LIVESTREAM_PANEL',
    ...overrides,
  };
}

describe('LivestreamPanelSlot', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  it('renders nothing when no sponsors are provided', () => {
    const { container } = render(<LivestreamPanelSlot sponsors={[]} />);
    expect(container.firstChild).toBeNull();
  });

  it('renders a single sponsor at a time (window of 1)', () => {
    render(<LivestreamPanelSlot sponsors={[makeSponsor(1), makeSponsor(2), makeSponsor(3)]} />);
    // Because reduced motion is mocked on, the hook freezes the window at the
    // first sponsor — so Sponsor 1 is visible and Sponsor 2/3 are not.
    expect(screen.getAllByText('Sponsor 1').length).toBeGreaterThan(0);
    expect(screen.queryByText('Sponsor 2')).toBeNull();
    expect(screen.queryByText('Sponsor 3')).toBeNull();
  });

  it('renders a "Visit website" anchor pointing at the tracking URL when the sponsor has a websiteUrl', () => {
    render(<LivestreamPanelSlot sponsors={[makeSponsor(7)]} />);
    const links = screen.getAllByRole('link');
    // The second anchor is the explicit "Visit website" link (the first wraps
    // the logo image itself).
    const trackingHrefs = links.map((a) => a.getAttribute('href'));
    expect(trackingHrefs.filter((h) => h === '/api/public/sponsors/placements/7/click').length).toBeGreaterThanOrEqual(1);
  });

  it('omits the "Visit website" anchor when the sponsor has no websiteUrl', () => {
    render(<LivestreamPanelSlot sponsors={[makeSponsor(9, { websiteUrl: null })]} />);
    // No "visit website" translation key is rendered as text.
    expect(screen.queryByText('sponsors.visit_website')).toBeNull();
  });
});
