import type { TeamMembership } from './team';
import type { UserPlayerProfile } from './player';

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
  lastActiveAt?: string;
  photoUrl?: string;
  teamMemberships?: TeamMembership[];
  playerProfile?: UserPlayerProfile;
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
