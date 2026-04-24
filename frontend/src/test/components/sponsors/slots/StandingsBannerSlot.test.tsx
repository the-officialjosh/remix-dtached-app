import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

// Return the raw "more" key with a {count} placeholder so the component's
// `.replace('{count}', …)` interpolation produces assertable text.
vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({
    t: (key: string) => (key === 'sponsors.more' ? '+{count} more' : key),
  }),
}));

import { StandingsBannerSlot } from '@/components/sponsors/slots/StandingsBannerSlot';

function makeSponsors(n: number): PublicSponsor[] {
  return Array.from({ length: n }, (_, i) => ({
    placementId: i + 1,
    name: `Sponsor ${i + 1}`,
    logoUrl: null,
    websiteUrl: null,
    slot: 'STANDINGS_BANNER' as const,
  }));
}

describe('StandingsBannerSlot', () => {
  it('renders nothing when no sponsors are provided', () => {
    const { container } = render(<StandingsBannerSlot sponsors={[]} />);
    expect(container.firstChild).toBeNull();
  });

  it('caps the visible logos at 2', () => {
    render(<StandingsBannerSlot sponsors={makeSponsors(2)} />);
    expect(screen.getByText('Sponsor 1')).toBeTruthy();
    expect(screen.getByText('Sponsor 2')).toBeTruthy();
  });

  it('shows "+N more" inline text when more than 2 sponsors exist', () => {
    render(<StandingsBannerSlot sponsors={makeSponsors(4)} />);
    expect(screen.getByText('Sponsor 1')).toBeTruthy();
    expect(screen.getByText('Sponsor 2')).toBeTruthy();
    expect(screen.queryByText('Sponsor 3')).toBeNull();
    expect(screen.getByText('+2 more')).toBeTruthy();
  });
});
