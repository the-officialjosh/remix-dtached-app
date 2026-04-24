// Admin sponsor management types — mirrors backend SponsorResponse /
// SponsorCreateRequest / SponsorUpdateRequest DTOs under
// backend/src/main/java/com/dtached/sponsor/api/dto.
//
// `logoUrl`, `websiteUrl`, and `description` are optional on the server and
// come back as `null` when unset — the union keeps narrowing ergonomic.

export interface Sponsor {
  id: number;
  name: string;
  logoUrl?: string | null;
  websiteUrl?: string | null;
  description?: string | null;
  isActive: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface SponsorCreateInput {
  name: string;
  logoUrl?: string;
  websiteUrl?: string;
  description?: string;
  isActive: boolean;
}

export type SponsorUpdateInput = SponsorCreateInput;
