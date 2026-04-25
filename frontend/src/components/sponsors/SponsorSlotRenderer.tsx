import { useMemo } from 'react';
import type { ComponentType } from 'react';
import type { PublicSponsor, SponsorSlot } from '../../types/sponsorPlacement';
import { useSponsorsForEvent } from './useSponsorsForEvent';
import { HeroSlot } from './slots/HeroSlot';
import { ScheduleBannerSlot } from './slots/ScheduleBannerSlot';
import { StandingsBannerSlot } from './slots/StandingsBannerSlot';
import { LivestreamPanelSlot } from './slots/LivestreamPanelSlot';
import { RecapSectionSlot } from './slots/RecapSectionSlot';
import { MediaGallerySlot } from './slots/MediaGallerySlot';
import { FooterSlot } from './slots/FooterSlot';
import { TeamPageSlot } from './slots/TeamPageSlot';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

interface SponsorSlotRendererProps {
  slot: SponsorSlot;
  eventSlug: string;
  className?: string;
}

/**
 * Map of slot enum → concrete variant component. Using a Record over a switch
 * keeps this exhaustive — TypeScript will error if a new `SponsorSlot` is
 * added without a corresponding entry here.
 */
const SLOT_COMPONENTS: Record<SponsorSlot, ComponentType<SponsorSlotProps>> = {
  HERO: HeroSlot,
  SCHEDULE_BANNER: ScheduleBannerSlot,
  STANDINGS_BANNER: StandingsBannerSlot,
  LIVESTREAM_PANEL: LivestreamPanelSlot,
  RECAP_SECTION: RecapSectionSlot,
  MEDIA_GALLERY: MediaGallerySlot,
  FOOTER: FooterSlot,
  TEAM_PAGE: TeamPageSlot,
};

/**
 * Top-level entry point for rendering a sponsor slot on a public event page.
 *
 * Fetches the event's sponsor placements once via {@link useSponsorsForEvent}
 * (shared 5-minute cache means multiple slot renderers on the same page
 * coalesce to one network request), filters to the requested `slot`, and
 * delegates to the matching variant component.
 *
 * Returns `null` on loading/error/empty states so the host layout stays clean.
 * J.5 polish work and J.6 server-side active-date filtering build on top of
 * this without changing the renderer's shape.
 */
export function SponsorSlotRenderer({
  slot,
  eventSlug,
  className,
}: SponsorSlotRendererProps) {
  const { sponsors, loading, error } = useSponsorsForEvent(eventSlug);

  const filtered = useMemo(
    () => sponsors.filter((sponsor) => sponsor.slot === slot),
    [sponsors, slot],
  );

  if (loading || error) return null;
  if (filtered.length === 0) return null;

  const Component = SLOT_COMPONENTS[slot];

  return (
    <section className={className}>
      <Component sponsors={filtered} />
    </section>
  );
}
