import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

import { RecapSectionSlot } from '@/components/sponsors/slots/RecapSectionSlot';

function makeSponsors(n: number): PublicSponsor[] {
  return Array.from({ length: n }, (_, i) => ({
    placementId: i + 1,
    name: `Sponsor ${i + 1}`,
    logoUrl: null,
    websiteUrl: null,
    slot: 'RECAP_SECTION' as const,
  }));
}

describe('RecapSectionSlot', () => {
  it('renders nothing when no sponsors are provided', () => {
    const { container } = render(<RecapSectionSlot sponsors={[]} />);
    expect(container.firstChild).toBeNull();
  });

  it('caps visible logos at 3', () => {
    render(<RecapSectionSlot sponsors={makeSponsors(5)} />);
    for (let i = 1; i <= 3; i += 1) {
      expect(screen.getByText(`Sponsor ${i}`)).toBeTruthy();
    }
    expect(screen.queryByText('Sponsor 4')).toBeNull();
    expect(screen.queryByText('Sponsor 5')).toBeNull();
  });

  it('renders all sponsors when count is under the cap', () => {
    render(<RecapSectionSlot sponsors={makeSponsors(2)} />);
    expect(screen.getByText('Sponsor 1')).toBeTruthy();
    expect(screen.getByText('Sponsor 2')).toBeTruthy();
  });
});
