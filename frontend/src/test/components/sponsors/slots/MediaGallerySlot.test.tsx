import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

import { MediaGallerySlot } from '@/components/sponsors/slots/MediaGallerySlot';

describe('MediaGallerySlot', () => {
  it('renders nothing when no sponsors are provided', () => {
    const { container } = render(<MediaGallerySlot sponsors={[]} />);
    expect(container.firstChild).toBeNull();
  });

  it('renders only the first sponsor when multiple are provided', () => {
    const sponsors: PublicSponsor[] = [
      { placementId: 1, name: 'First', logoUrl: null, websiteUrl: null, slot: 'MEDIA_GALLERY' },
      { placementId: 2, name: 'Second', logoUrl: null, websiteUrl: null, slot: 'MEDIA_GALLERY' },
    ];
    render(<MediaGallerySlot sponsors={sponsors} />);
    expect(screen.getByText('First')).toBeTruthy();
    expect(screen.queryByText('Second')).toBeNull();
  });

  it('renders the "Sponsored by" label via t()', () => {
    const sponsors: PublicSponsor[] = [
      { placementId: 1, name: 'First', logoUrl: null, websiteUrl: null, slot: 'MEDIA_GALLERY' },
    ];
    render(<MediaGallerySlot sponsors={sponsors} />);
    expect(screen.getByText('sponsors.sponsored_by')).toBeTruthy();
  });
});
