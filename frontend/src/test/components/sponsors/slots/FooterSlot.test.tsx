import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

import { FooterSlot } from '@/components/sponsors/slots/FooterSlot';

function makeSponsors(n: number): PublicSponsor[] {
  return Array.from({ length: n }, (_, i) => ({
    placementId: i + 1,
    name: `Sponsor ${i + 1}`,
    logoUrl: null,
    websiteUrl: null,
    slot: 'FOOTER' as const,
  }));
}

describe('FooterSlot', () => {
  it('renders nothing when no sponsors are provided', () => {
    const { container } = render(<FooterSlot sponsors={[]} />);
    expect(container.firstChild).toBeNull();
  });

  it('renders all sponsors when count is under the 6-cap', () => {
    render(<FooterSlot sponsors={makeSponsors(4)} />);
    for (let i = 1; i <= 4; i += 1) {
      expect(screen.getByText(`Sponsor ${i}`)).toBeTruthy();
    }
  });

  it('caps visible logos at 6 (no rotation)', () => {
    render(<FooterSlot sponsors={makeSponsors(8)} />);
    for (let i = 1; i <= 6; i += 1) {
      expect(screen.getByText(`Sponsor ${i}`)).toBeTruthy();
    }
    expect(screen.queryByText('Sponsor 7')).toBeNull();
    expect(screen.queryByText('Sponsor 8')).toBeNull();
  });

  it('renders the "Our Partners" label via t()', () => {
    render(<FooterSlot sponsors={makeSponsors(1)} />);
    expect(screen.getByText('sponsors.our_partners')).toBeTruthy();
  });
});
