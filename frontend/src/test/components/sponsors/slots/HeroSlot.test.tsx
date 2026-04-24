import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key }),
}));

const reduceMotionRef = { current: false };
vi.mock('@/lib/useReducedMotion', () => ({
  useReducedMotion: () => reduceMotionRef.current,
}));

import { HeroSlot } from '@/components/sponsors/slots/HeroSlot';

function makeSponsors(n: number): PublicSponsor[] {
  return Array.from({ length: n }, (_, i) => ({
    placementId: i + 1,
    name: `Sponsor ${i + 1}`,
    logoUrl: null,
    websiteUrl: null,
    slot: 'HERO' as const,
  }));
}

describe('HeroSlot', () => {
  beforeEach(() => {
    reduceMotionRef.current = false;
    vi.useFakeTimers();
  });

  it('renders up to 3 sponsor logos at once (density cap)', () => {
    render(<HeroSlot sponsors={makeSponsors(3)} />);
    expect(screen.getByText('Sponsor 1')).toBeTruthy();
    expect(screen.getByText('Sponsor 2')).toBeTruthy();
    expect(screen.getByText('Sponsor 3')).toBeTruthy();
  });

  it('only shows the first 3 when more than 3 sponsors are provided', () => {
    render(<HeroSlot sponsors={makeSponsors(5)} />);
    expect(screen.getByText('Sponsor 1')).toBeTruthy();
    expect(screen.getByText('Sponsor 2')).toBeTruthy();
    expect(screen.getByText('Sponsor 3')).toBeTruthy();
    expect(screen.queryByText('Sponsor 4')).toBeNull();
    expect(screen.queryByText('Sponsor 5')).toBeNull();
  });

  it('renders the "Presented by" label via t()', () => {
    render(<HeroSlot sponsors={makeSponsors(1)} />);
    expect(screen.getByText('sponsors.presented_by')).toBeTruthy();
  });

  it('shows the first 3 statically when reduced-motion is enabled (no rotation)', () => {
    reduceMotionRef.current = true;
    render(<HeroSlot sponsors={makeSponsors(5)} />);
    expect(screen.getByText('Sponsor 1')).toBeTruthy();
    expect(screen.getByText('Sponsor 3')).toBeTruthy();
    expect(screen.queryByText('Sponsor 4')).toBeNull();
    // Nothing should rotate in — static window.
    vi.advanceTimersByTime(20_000);
    expect(screen.queryByText('Sponsor 4')).toBeNull();
  });
});
