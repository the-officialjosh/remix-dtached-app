// Admin sponsor placement types — mirrors backend SponsorPlacementResponse /
// SponsorPlacementCreateRequest / SponsorPlacementUpdateRequest DTOs under
// backend/src/main/java/com/dtached/sponsor/api/dto.
//
// `SponsorSlot` is a TypeScript union here. J.4 may convert it to a const
// object when rendering concerns surface — keep the union as the source of
// truth until then.

export type SponsorSlot =
  | 'HERO'
  | 'SCHEDULE_BANNER'
  | 'STANDINGS_BANNER'
  | 'LIVESTREAM_PANEL'
  | 'RECAP_SECTION'
  | 'MEDIA_GALLERY'
  | 'FOOTER'
  | 'TEAM_PAGE';

export const SPONSOR_SLOTS: SponsorSlot[] = [
  'HERO',
  'SCHEDULE_BANNER',
  'STANDINGS_BANNER',
  'LIVESTREAM_PANEL',
  'RECAP_SECTION',
  'MEDIA_GALLERY',
  'FOOTER',
  'TEAM_PAGE',
];

export interface SponsorPlacement {
  id: number;
  eventId: number;
  sponsorId: number;
  sponsorName: string;
  sponsorLogoUrl?: string | null;
  sponsorWebsiteUrl?: string | null;
  slot: SponsorSlot;
  activeFrom?: string | null;
  activeTo?: string | null;
  clickCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface SponsorPlacementCreateInput {
  sponsorId: number;
  eventId: number;
  slot: SponsorSlot;
  activeFrom?: string | null;
  activeTo?: string | null;
}

export type SponsorPlacementUpdateInput = Partial<SponsorPlacementCreateInput>;

/** Public-surface DTO returned by /api/public/events/{slug}/sponsors. */
export interface PublicSponsor {
  placementId: number;
  name: string;
  logoUrl?: string | null;
  websiteUrl?: string | null;
  slot: SponsorSlot;
}
