import type { Player } from './player';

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
  /** Populated only when loaded via `coach.getMyTeams()` — the viewer's staff role on this team. */
  role?: string;
}

/**
 * Legacy alias — many components still import TeamStandings.
 * TODO: rename all usages to Team, then remove this alias.
 */
export type TeamStandings = Team;

export interface TeamMembership {
  teamId: number;
  teamName: string;
  role: string;
}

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

export interface PendingInvite {
  inviteId: number;
  teamName: string;
  teamId: number;
  targetAccountType: string;
  createdAt: string;
  invitedBy: string;
  divisions: string[];
}

export interface TeamDivision {
  id: number;
  name: string;
  nameFr?: string;
  status: string;
  playerInviteCode?: string;
  coachInviteCode?: string;
  playerCodeMaxUses?: number;
  playerCodeUseCount?: number;
}

export interface DivisionCoach {
  staffId: number;
  name: string;
  role: string;
}
