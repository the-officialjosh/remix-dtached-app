// ══════════════════════════════════════════════════════════
// Domain types — re-exported from domain-specific modules.
// Consumers keep `import { ... } from '../types'` unchanged.
// ══════════════════════════════════════════════════════════

export type { Player, UserPlayerProfile, AdminPlayer } from './player';
export type {
  Team,
  TeamStandings,
  TeamStaffMember,
  PendingInvite,
  TeamDivision,
  DivisionCoach,
  TeamMembership,
  TeamJoinRequest,
  FreeAgent,
  RosterMovement,
} from './team';
export type { Game, Field, Division, PublicGame, StatDef } from './game';
export type {
  TournamentEvent,
  EventPackage,
  EventRegistration,
  RegistrationKind,
  TeamRegistrationView,
  IndividualRegistrationView,
  TeamAssignedRegistrationView,
  RegistrationView,
} from './event';
export type { Payment, PaymentTier, PaymentSummary } from './payment';
export type { AdminUser, OnboardRequest, CoachApplication, ProvisionResult } from './user';
export type { Notification } from './notification';
export type { Media, MediaItem, MediaAlbum, AdminMediaItem } from './media';
export type { EmailPreview, BulkEmailResult, EmailHistoryEntry } from './email';
export type { SupportTicket } from './support';
export type { Sponsor, SponsorCreateInput, SponsorUpdateInput } from './sponsor';
export type {
  SponsorSlot,
  SponsorPlacement,
  SponsorPlacementCreateInput,
  SponsorPlacementUpdateInput,
  PublicSponsor,
} from './sponsorPlacement';
export { SPONSOR_SLOTS } from './sponsorPlacement';
