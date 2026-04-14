// ══════════════════════════════════════════════════════════
// Domain types — camelCase only, matching backend DTOs/entities
// Backend: Spring Boot + Jackson → always camelCase
// ══════════════════════════════════════════════════════════

// ── Public / Leaderboard ──────────────────────────────────

/** Matches PlayerDTO.java */
export interface Player {
  id: number;
  name: string;
  teamName: string;
  number: number;
  position: string;
  teamPosition?: string;
  photo?: string;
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
  isVerified?: number;
  registrationStatus?: string;
  pendingTeamName?: string;
  pendingCategory?: string;
  jerseyConfirmed?: number;
  playerTag?: string;
  player_tag?: string;
  playerPhotoUrl?: string;
  videoUrl?: string;
  bio?: string;
  schoolClub?: string;
  openToOffers?: boolean;
  freeAgentVisible?: boolean;
  firstName?: string;
  lastName?: string;
  divisionName?: string;
  division_name?: string;
  division?: string;
  province?: string;
  jerseyNumber?: number;
  photoUrl?: string;
  linked_user_id?: string;
  team_position?: string;
  emergencyContact?: string;
  emergencyPhone?: string;
  waiverStatus?: string;
  preferredCategory?: string;
}

/** Matches TeamStaffMemberDTO.java */
export interface TeamStaffMember {
  id: number;
  userId?: number;
  firstName?: string;
  lastName?: string;
  email?: string;
  role: string;
  photoUrl?: string;
}

/** Matches TeamDTO.java */
export interface Team {
  id: number;
  name: string;
  type: '7v7' | 'Flag';
  division: string;
  logo?: string;
  coachName?: string;
  coachPhoto?: string;
  gp: number;
  wins: number;
  losses: number;
  ties: number;
  pts: number;
  pf: number;
  pa: number;
  pd: number;
  l5: string;
  city?: string;
  provinceState?: string;
  bio?: string;
  teamTag?: string;
  rosterLocked?: boolean;
  logoUrl?: string;
  abbreviation?: string;
  status?: string;
  bannerUrl?: string;
  playerCount?: number;
  roster?: Player[];
  staffMembers?: TeamStaffMember[];
}

/**
 * Legacy alias — many components still import TeamStandings.
 * TODO: rename all usages to Team, then remove this alias.
 */
export type TeamStandings = Team;

/** Matches GameDTO.java */
export interface Game {
  id: number;
  homeTeam: string;
  awayTeam: string;
  homeTeamId: number;
  awayTeamId: number;
  field: string;
  type: '7v7' | 'Flag';
  startTime: string;
  status: string;
  homeScore: number;
  awayScore: number;
  gameDate?: string;
  possessionTeamId?: number;
  currentDown?: number;
  distance?: string;
  yardLine?: string;
  streamUrl?: string;
}

/** Matches MediaDTO.java */
export interface Media {
  id: number;
  playerId?: number;
  teamId?: number;
  url: string;
  type: 'photo' | 'video';
  isPremium: boolean;
}

// ── Admin-specific types ──────────────────────────────────

/** Matches UserProfileDTO.java + raw User entity shape from /admin/users */
export interface AdminUser {
  id: number;
  email: string;
  firstName?: string;
  lastName?: string;
  role: string;
  accountType?: string;
  isActive?: boolean;
  emailConfirmed?: boolean;
  mustResetPassword?: boolean;
  userTag?: string;
  createdAt?: string;
  photoUrl?: string;
  teamMemberships?: TeamMembership[];
  playerProfile?: UserPlayerProfile;
}

export interface TeamMembership {
  teamId: number;
  teamName: string;
  role: string;
}

export interface UserPlayerProfile {
  position?: string;
  status?: string;
  isVerified?: boolean;
  teamName?: string;
  divisionName?: string;
  division?: string;
}

/** Matches TeamOnboardingRequest entity (raw) from /admin/onboarding-requests */
export interface OnboardRequest {
  id: number;
  teamName: string;
  coachEmail?: string;
  coachFirstName?: string;
  coachLastName?: string;
  coachPhone?: string;
  status: string;
  city?: string;
  provinceState?: string;
  type?: string;
  division?: string;
  notes?: string;
  adminNotes?: string;
  rejectionNotes?: string;
  createdAt?: string;
}

/** Matches CoachApplication entity (raw) from /admin/coach-applications */
export interface CoachApplication {
  id: number;
  userId?: number;
  fullName?: string;
  firstName?: string;
  lastName?: string;
  email?: string;
  phone?: string;
  teamName?: string;
  city?: string;
  leagueOrOrg?: string;
  socialOrWebsite?: string;
  status: string;
  experience?: string;
  notes?: string;
  adminNotes?: string;
  rejectionNotes?: string;
  createdAt?: string;
}

/** Matches OnboardingResultDTO.java */
export interface ProvisionResult {
  teamId: number;
  teamName: string;
  teamTag: string;
  divisionInviteCode: string;
  coachEmail?: string;
  coachTempPassword?: string;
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

// ─── Payment domain ───

export interface PaymentTier {
  id: number;
  name: string;
  description?: string;
  priceCents: number;
  price_cents?: number; // backend may return either
  active?: boolean;
}

export interface Payment {
  id: number;
  paymentType?: string;
  payment_type?: string; // raw entity fallback
  description?: string;
  amountCents?: number;
  amount_cents?: number; // raw entity fallback
  status?: string;
  stripeSessionId?: string;
  createdAt?: string;
  created_at?: string; // raw entity fallback
}

export interface PaymentSummary {
  rosterCount: number;
  verifiedRosterCount: number;
  unverifiedRosterCount: number;
  verifiedPlayerIds: number[];
  payments: Payment[];
}

export interface EventRegistration {
  id: number;
  eventId?: number;
  event_id?: number; // raw entity fallback
  eventName?: string;
  teamId?: number;
  teamName?: string;
  divisionId?: number;
  purchasedSlots?: number;
  paidSlots?: number;
  unpaidSlots?: number;
  packageId?: number;
  packageName?: string;
  packagePrice?: number;
  status?: string;
  paymentStatus?: string;
  /** @deprecated use `kind` from the sealed RegistrationView discriminated union instead. */
  registeredVia?: string;
  divisionName?: string;
  userName?: string;
  assignedPlayers?: number[];
  assignedPlayerIds?: number[];
  createdAt?: string;
  registeredAt?: string;
  /**
   * Discriminator from the backend's sealed {@code RegistrationView}.
   * Frontend consumers that need to distinguish team-owned vs individual vs
   * team-assigned entries should switch on this field.
   */
  kind?: RegistrationKind;
  // Individual-only fields (present on IndividualRegistrationView)
  userId?: number;
  jerseySize?: string;
  shortsSize?: string;
  category?: string;
  hasTeam?: boolean;
  videoUrl?: string;
  rosterLocked?: boolean;
  notes?: string;
}

// ─── Registration discriminated union (matches backend sealed RegistrationView) ───

export type RegistrationKind = 'TEAM' | 'INDIVIDUAL' | 'TEAM_ASSIGNED';

interface BaseRegistrationView {
  id: number;
  eventId: number;
  eventName: string;
  status: string;
  paymentStatus: string;
  registeredAt: string | null;
  kind: RegistrationKind;
}

export interface TeamRegistrationView extends BaseRegistrationView {
  kind: 'TEAM';
  teamId: number | null;
  teamName: string | null;
  divisionId: number | null;
  divisionName: string | null;
  packageId: number | null;
  packageName: string | null;
  rosterLocked: boolean | null;
  purchasedSlots: number | null;
  paidSlots: number | null;
  packagePrice: number | null;
  assignedPlayerIds: number[];
}

export interface IndividualRegistrationView extends BaseRegistrationView {
  kind: 'INDIVIDUAL';
  userId: number | null;
  userName: string | null;
  divisionId: number | null;
  divisionName: string | null;
  packageId: number | null;
  packageName: string | null;
  jerseySize: string | null;
  shortsSize: string | null;
  teamName: string | null;
  category: string | null;
  hasTeam: boolean | null;
  videoUrl: string | null;
  notes: string | null;
}

export interface TeamAssignedRegistrationView extends BaseRegistrationView {
  kind: 'TEAM_ASSIGNED';
  teamId: number | null;
  teamName: string | null;
  divisionId: number | null;
  divisionName: string | null;
}

export type RegistrationView =
  | TeamRegistrationView
  | IndividualRegistrationView
  | TeamAssignedRegistrationView;

// Type guards for narrowing
export const isTeamRegistration = (v: RegistrationView): v is TeamRegistrationView =>
  v.kind === 'TEAM';
export const isIndividualRegistration = (v: RegistrationView): v is IndividualRegistrationView =>
  v.kind === 'INDIVIDUAL';
export const isTeamAssignedRegistration = (v: RegistrationView): v is TeamAssignedRegistrationView =>
  v.kind === 'TEAM_ASSIGNED';

// ─── Event domain ───

export interface Division {
  id: number;
  name: string;
  nameFr?: string;
  description?: string;
  maxTeams?: number;
  ageGroup?: string;
}

export interface Field {
  id: number;
  name: string;
  location?: string;
  capacity?: number;
  surfaceType?: string;
}

export interface EventPackage {
  id: number;
  name: string;
  nameFr?: string;
  description?: string;
  descriptionFr?: string;
  price?: number;
  priceCents?: number;
  includes?: string;
  scope?: 'TEAM' | 'PLAYER';
  maxSlots?: number;
  active?: boolean;
  isDefault?: boolean;
}

export interface TournamentEvent {
  id: number;
  name: string;
  nameFr?: string;
  description?: string;
  descriptionFr?: string;
  location?: string;
  address?: string;
  city?: string;
  provinceState?: string;
  startDate: string;
  endDate: string;
  registrationDeadline?: string;
  format?: string;
  status?: string;
  maxTeams?: number;
  bannerUrl?: string;
  createdAt?: string;
  eventType?: string;
  divisions?: Division[];
  fields?: Field[];
  packages?: EventPackage[];
  registrations?: EventRegistration[];
  playerRegistrations?: EventRegistration[];
  registeredTeams?: number;
  registeredPlayers?: number;
}

// ─── Roster & team requests ───

export interface TeamJoinRequest {
  id: number;
  playerId?: number;
  playerName?: string;
  userName?: string;
  userEmail?: string;
  firstName?: string;
  lastName?: string;
  position?: string;
  message?: string;
  status?: string;
  requestType?: string;
  team?: { id?: number; name?: string };
  player?: {
    firstName?: string;
    lastName?: string;
    playerTag?: string;
    position?: string;
    photoUrl?: string;
    city?: string;
  };
  divisions?: string[];
  createdAt?: string;
}

export interface FreeAgent {
  id: number;
  firstName?: string;
  lastName?: string;
  name?: string;
  position?: string;
  city?: string;
  provinceState?: string;
  height?: string;
  weight?: string;
  photoUrl?: string;
  divisionName?: string;
  isVerified?: number | boolean;
}

export interface RosterMovement {
  id: number;
  playerId?: number;
  playerName?: string;
  teamId?: number;
  teamName?: string;
  movementType: string;
  source?: string;
  performedByUserId?: number;
  performedByName?: string;
  previousTeamId?: number;
  previousTeamName?: string;
  notes?: string;
  createdAt?: string;
}

// ─── Notifications ───

export interface Notification {
  id: number;
  title?: string;
  message?: string;
  type?: string;
  isRead?: boolean;
  createdAt?: string;
}

// ─── Support ───

export interface SupportTicket {
  id: number;
  email: string;
  fullName?: string;
  phone?: string;
  subject?: string;
  notes?: string;
  name?: string;
  teamName?: string;
  status?: string;
  category?: string;
  createdAt?: string;
  resolved?: boolean;
}

// ─── Media Gallery ───

export interface MediaItem {
  id: number;
  url: string;
  type: string;
  caption?: string;
  eventId?: number;
  eventName?: string;
  playerId?: number;
  teamId?: number;
  isPremium?: boolean;
  uploadedAt?: string;
}

export interface MediaAlbum {
  eventId: number;
  eventName: string;
  eventBannerUrl?: string;
  mediaCount: number;
  photos: MediaItem[];
}

// ─── Email Center (Admin) ───

export interface EmailPreview {
  type: string;
  recipientCount: number;
  recipients: { userId: number; email: string; name: string }[];
}

export interface BulkEmailResult {
  batchId: string;
  totalRecipients: number;
  successCount: number;
  failureCount: number;
  failedEmails: string[];
}

export interface EmailHistoryEntry {
  id: number;
  batchId: string;
  emailType: string;
  recipientEmail: string;
  recipientName: string;
  subject: string;
  status: string;
  errorMessage?: string;
  createdAt: string;
}
