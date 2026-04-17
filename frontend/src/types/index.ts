// ══════════════════════════════════════════════════════════
// Domain types — re-exported from domain-specific modules.
// Consumers keep `import { ... } from '../types'` unchanged.
// ══════════════════════════════════════════════════════════

export type { Player, UserPlayerProfile, AdminPlayer } from './player';
export type {
  Team,
  TeamStandings,
  TeamStaffMember,
  TeamMembership,
  TeamJoinRequest,
  FreeAgent,
  RosterMovement,
} from './team';
export type { Game, Field, Division } from './game';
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
export { isTeamRegistration, isIndividualRegistration, isTeamAssignedRegistration } from './event';
export type { Payment, PaymentTier, PaymentSummary } from './payment';
export type { AdminUser, OnboardRequest, CoachApplication, ProvisionResult } from './user';
export type { Notification } from './notification';
export type { Media, MediaItem, MediaAlbum } from './media';
export type { EmailPreview, BulkEmailResult, EmailHistoryEntry } from './email';
export type { SupportTicket } from './support';
