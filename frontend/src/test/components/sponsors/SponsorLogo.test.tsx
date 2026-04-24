import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

import { SponsorLogo } from '@/components/sponsors/SponsorLogo';

function buildSponsor(overrides: Partial<PublicSponsor> = {}): PublicSponsor {
  return {
    placementId: 42,
    name: 'Acme Corp',
    logoUrl: 'https://cdn.example.com/acme.png',
    websiteUrl: 'https://acme.example.com',
    slot: 'HERO',
    ...overrides,
  };
}

describe('SponsorLogo', () => {
  it('renders the <img> with the sponsor name as alt text', () => {
    render(<SponsorLogo sponsor={buildSponsor()} />);
    const img = screen.getByAltText('Acme Corp') as HTMLImageElement;
    expect(img).toBeTruthy();
    expect(img.getAttribute('src')).toBe('https://cdn.example.com/acme.png');
  });

  it('sets loading="lazy" on the image', () => {
    render(<SponsorLogo sponsor={buildSponsor()} />);
    const img = screen.getByAltText('Acme Corp') as HTMLImageElement;
    expect(img.getAttribute('loading')).toBe('lazy');
  });

  it('wraps the logo in an anchor pointing at the tracking URL when websiteUrl is present', () => {
    render(<SponsorLogo sponsor={buildSponsor()} />);
    const img = screen.getByAltText('Acme Corp');
    const anchor = img.closest('a');
    expect(anchor).not.toBeNull();
    expect(anchor!.getAttribute('href')).toBe('/api/public/sponsors/placements/42/click');
    expect(anchor!.getAttribute('target')).toBe('_blank');
    expect(anchor!.getAttribute('rel')).toBe('noopener noreferrer');
  });

  it('does not render an anchor when websiteUrl is missing', () => {
    render(<SponsorLogo sponsor={buildSponsor({ websiteUrl: null })} />);
    const img = screen.getByAltText('Acme Corp');
    expect(img.closest('a')).toBeNull();
  });

  it('falls back to the sponsor name as text when the image onError fires', () => {
    render(<SponsorLogo sponsor={buildSponsor()} />);
    const img = screen.getByAltText('Acme Corp');
    fireEvent.error(img);
    // After fallback, the image is gone and a span with the sponsor name is shown.
    expect(screen.queryByAltText('Acme Corp')).toBeNull();
    expect(screen.getByText('Acme Corp')).toBeTruthy();
  });

  it('renders the sponsor name as text (no image) when logoUrl is missing', () => {
    render(<SponsorLogo sponsor={buildSponsor({ logoUrl: null })} />);
    expect(screen.queryByAltText('Acme Corp')).toBeNull();
    expect(screen.getByText('Acme Corp')).toBeTruthy();
  });
});
