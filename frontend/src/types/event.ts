import type { Division, Field } from './game';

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

export type RegistrationKind = 'TEAM' | 'INDIVIDUAL' | 'TEAM_ASSIGNED';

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
