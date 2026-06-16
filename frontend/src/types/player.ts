/** Matches PlayerDTO.java */
export interface Player {
  id: number;
  name: string;
  teamName: string;
  number: number;
  position: string;
  teamPosition?: string;
  height?: string;
  weight?: string;
  city?: string;
  provinceState?: string;
  instagram?: string;
  dob?: string;
  gender?: string;
  totalYards: number;
  totalCatches: number;
  totalInterceptions: number;
  totalTouchdowns: number;
  totalPassYards?: number;
  totalPassAttempts?: number;
  totalPassCompletions?: number;
  totalSacks?: number;
  linkedUserId?: string;
  isVerified?: number | boolean;
  email?: string;
  registrationStatus?: string;
  pendingTeamName?: string;
  pendingCategory?: string;
  jerseyConfirmed?: number;
  playerTag?: string;
  player_tag?: string;
  /** Display-only HMAC serial rendered on the 3D card. Safe to share publicly. */
  cardSerial?: string;
  videoUrl?: string;
  bio?: string;
  schoolClub?: string;
  openToOffers?: boolean;
  freeAgentVisible?: boolean;
  firstName?: string;
  lastName?: string;
  divisionName?: string;
  /** All divisions the player holds an ACTIVE assignment to (#962). Filter rosters
   *  against this set; `divisionName` is only the first/primary entry. */
  divisionNames?: string[];
  division_name?: string;
  division?: string;
  province?: string;
  jerseyNumber?: number;
  photoUrl?: string;
  /**
   * Action-shot photo for the 3D player card (issue #933). Independent
   * from {@link photoUrl} (1:1 headshot) — the card uses a taller aspect.
   * Falls back to `photoUrl` in the renderer when null.
   */
  cardPhotoUrl?: string;
  linked_user_id?: string;
  team_position?: string;
  emergencyContact?: string;
  emergencyPhone?: string;
  waiverStatus?: string;
  preferredDivision?: 'U14' | 'U16' | 'U18' | 'ELITE';
  teamLogoUrl?: string;
  totalGames?: number;
  activeCardTier?: number;
  maxUnlockedCardTier?: number;
}

export interface UserPlayerProfile {
  position?: string;
  status?: string;
  isVerified?: boolean;
  teamName?: string;
  divisionName?: string;
  division?: string;
}

/**
 * Player entity shape when returned raw from /admin/players.
 * Extends Player with entity-level fields not in PlayerDTO.
 * NOTE: Backend should use PlayerDTO mapper for this endpoint (flagged).
 */
export interface AdminPlayer extends Player {
  firstName?: string;
  lastName?: string;
  middleName?: string;
  team?: { id: number; name: string };
  teamId?: number;
  photoUrl?: string;
  membershipStatus?: string;
  jerseySize?: string;
  playerCard?: { cardNumber?: string; status?: string; paymentStatus?: string };
  divisionName?: string;
  status?: string;
}
