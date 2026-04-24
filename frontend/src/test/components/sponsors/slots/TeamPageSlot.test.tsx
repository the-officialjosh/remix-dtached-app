import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

import { TeamPageSlot } from '@/components/sponsors/slots/TeamPageSlot';

const first: PublicSponsor = {
  placementId: 11, name: 'First', logoUrl: null,
  websiteUrl: 'https://first.example.com', slot: 'TEAM_PAGE',
};
const second: PublicSponsor = {
  placementId: 12, name: 'Second', logoUrl: null,
  websiteUrl: 'https://second.example.com', slot: 'TEAM_PAGE',
};

describe('TeamPageSlot', () => {
  it('renders nothing when no sponsors are provided', () => {
    const { container } = render(<TeamPageSlot sponsors={[]} />);
    expect(container.firstChild).toBeNull();
  });

  it('renders only the first sponsor when multiple are provided', () => {
    render(<TeamPageSlot sponsors={[first, second]} />);
    expect(screen.getAllByText('First').length).toBeGreaterThan(0);
    expect(screen.queryByText('Second')).toBeNull();
  });

  it('routes the visit-website link through the click-tracking URL', () => {
    render(<TeamPageSlot sponsors={[first]} />);
    const trackingLinks = screen
      .getAllByRole('link')
      .map((a) => a.getAttribute('href'))
      .filter((href) => href === '/api/public/sponsors/placements/11/click');
    expect(trackingLinks.length).toBeGreaterThanOrEqual(1);
  });

  it('omits the visit-website link when websiteUrl is missing', () => {
    const noSite: PublicSponsor = { ...first, websiteUrl: null };
    render(<TeamPageSlot sponsors={[noSite]} />);
    expect(screen.queryByText('sponsors.visit_website')).toBeNull();
  });
});
