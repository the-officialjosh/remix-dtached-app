export interface Player {
  id: number;
  name: string;
  team_name: string;
  number: number;
  position: string;
  photo?: string;
  height?: string;
  weight?: string;
  city?: string;
  province_state?: string;
  instagram?: string;
  total_yards: number;
  total_catches: number;
  total_interceptions: number;
  total_touchdowns: number;
  total_pass_yards?: number;
  total_pass_attempts?: number;
  total_pass_completions?: number;
  total_sacks?: number;
  linked_user_id?: string;
  dob?: string;
  gender?: string;
  is_verified?: number;
  registration_status?: string;
  pending_team_name?: string;
  pending_category?: string;
  jersey_confirmed?: number;
  bio?: string;
  school_club?: string;
  open_to_offers?: boolean;
  emergency_contact?: string;
  emergency_phone?: string;
}

export interface TeamStandings {
  id: number;
  name: string;
  type: '7v7' | 'Flag';
  division: 'Elite' | '16U' | '14U';
  logo?: string;
  coach_name?: string;
  coach_photo?: string;
  roster?: Player[];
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
  province_state?: string;
  bio?: string;
  banner_url?: string;
  social_links?: string;
  achievements?: string;
}

export interface Game {
  id: number;
  home_team: string;
  away_team: string;
  home_team_id: number;
  away_team_id: number;
  field: string;
  type: '7v7' | 'Flag';
  start_time: string;
  status: 'scheduled' | 'live' | 'finished';
  home_score: number;
  away_score: number;
  possession_team_id?: number;
  current_down?: number;
  distance?: string;
  yard_line?: string;
  stream_url?: string;
}

export interface Media {
  id: number;
  player_id?: number;
  team_id?: number;
  url: string;
  type: 'photo' | 'video';
  is_premium: boolean;
}

// ── Admin-specific interfaces ─────────────────────────────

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

export interface AdminUser {
  id: number;
  email: string;
  firstName?: string;
  lastName?: string;
  first_name?: string;
  last_name?: string;
  role: string;
  accountType?: string;
  isActive?: boolean;
  is_active?: boolean;
  emailConfirmed?: boolean;
  email_confirmed?: boolean;
  mustResetPassword?: boolean;
  userTag?: string;
  createdAt?: string;
  teamMemberships?: TeamMembership[];
  playerProfile?: UserPlayerProfile;
}

export interface AdminTeam {
  id: number;
  name: string;
  type?: string;
  division?: string;
  status?: string;
  city?: string;
  provinceState?: string;
  province_state?: string;
  inviteCode?: string;
  invite_code?: string;
  teamTag?: string;
  bio?: string;
  banner_url?: string;
  rosterCount?: number;
  roster?: AdminPlayer[];
  staffMembers?: TeamStaffMember[];
  coachName?: string;
  coach_name?: string;
}

export interface OnboardRequest {
  id: number;
  teamName: string;
  coachEmail?: string;
  status: string;
  city?: string;
  provinceState?: string;
  type?: string;
  division?: string;
  notes?: string;
  rejectionNotes?: string;
  adminNotes?: string;
  createdAt?: string;
  coachFirstName?: string;
  coachLastName?: string;
  coachPhone?: string;
}

export interface CoachApplication {
  id: number;
  userId: number;
  userEmail?: string;
  userName?: string;
  email?: string;
  fullName?: string;
  firstName?: string;
  lastName?: string;
  status: string;
  experience?: string;
  notes?: string;
  rejectionNotes?: string;
  adminNotes?: string;
  createdAt?: string;
  teamName?: string;
  city?: string;
  phone?: string;
  leagueOrOrg?: string;
  socialOrWebsite?: string;
}

export interface TeamStaffMember {
  id: number;
  userId?: number;
  email?: string;
  firstName?: string;
  lastName?: string;
  first_name?: string;
  last_name?: string;
  role: string;
  divisionScopes?: string[];
}

export interface ProvisionResult {
  teamId: number;
  teamTag: string;
  staffTag: string;
  inviteCode: string;
}

export interface AdminPlayer {
  id: number;
  firstName?: string;
  lastName?: string;
  first_name?: string;
  last_name?: string;
  name?: string;
  position?: string;
  number?: number;
  status?: string;
  membershipStatus?: string;
  teamName?: string;
  team_name?: string;
  teamId?: number;
  team_id?: number;
  team?: { id: number; name: string };
  isVerified?: boolean;
  is_verified?: number;
  photo?: string;
  photoUrl?: string;
  photo_url?: string;
  city?: string;
  provinceState?: string;
  province_state?: string;
  dob?: string;
  gender?: string;
  height?: string;
  weight?: string;
  jerseySize?: string;
  playerTag?: string;
  playerCard?: { cardNumber?: string; status?: string; paymentStatus?: string };
  divisionName?: string;
  totalYards?: number;
  totalCatches?: number;
  totalInterceptions?: number;
  totalTouchdowns?: number;
  totalPassYards?: number;
  totalPassAttempts?: number;
  totalPassCompletions?: number;
  totalSacks?: number;
  total_yards?: number;
  total_catches?: number;
  total_interceptions?: number;
  total_touchdowns?: number;
  total_pass_yards?: number;
  total_pass_attempts?: number;
  total_pass_completions?: number;
  total_sacks?: number;
}
