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

import { ScheduleBannerSlot } from '@/components/sponsors/slots/ScheduleBannerSlot';

function makeSponsors(n: number): PublicSponsor[] {
  return Array.from({ length: n }, (_, i) => ({
    placementId: i + 1,
    name: `Sponsor ${i + 1}`,
    logoUrl: null,
    websiteUrl: null,
    slot: 'SCHEDULE_BANNER' as const,
  }));
}

describe('ScheduleBannerSlot', () => {
  it('renders nothing when no sponsors are provided', () => {
    const { container } = render(<ScheduleBannerSlot sponsors={[]} />);
    expect(container.firstChild).toBeNull();
  });

  it('caps the visible logos at 2', () => {
    render(<ScheduleBannerSlot sponsors={makeSponsors(2)} />);
    expect(screen.getByText('Sponsor 1')).toBeTruthy();
    expect(screen.getByText('Sponsor 2')).toBeTruthy();
  });

  it('shows "+N more" inline text when more than 2 sponsors exist', () => {
    render(<ScheduleBannerSlot sponsors={makeSponsors(5)} />);
    expect(screen.getByText('Sponsor 1')).toBeTruthy();
    expect(screen.getByText('Sponsor 2')).toBeTruthy();
    expect(screen.queryByText('Sponsor 3')).toBeNull();
    // The translation key is `sponsors.more`; we mock t() as identity so the
    // raw template is rendered with the {count} replacement applied.
    expect(screen.getByText('+3 more')).toBeTruthy();
  });

  it('does not render "+N more" when the list fits under the cap', () => {
    render(<ScheduleBannerSlot sponsors={makeSponsors(2)} />);
    expect(screen.queryByText(/more$/)).toBeNull();
  });
});
