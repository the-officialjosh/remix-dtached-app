// Mirrors backend SponsorSlotConfigResponse and SponsorSlotConfigUpdateRequest
// (J.5 / #842). One row per SponsorSlot enum value.
import type { SponsorSlot } from './sponsorPlacement';

export interface SponsorSlotConfig {
  slot: SponsorSlot;
  maxPlacements: number;
}

export interface SponsorSlotConfigUpdateInput {
  maxPlacements: number;
}
