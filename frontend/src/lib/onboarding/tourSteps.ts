import type { TourStep } from './types';

/**
 * Role‑specific tour step definitions.
 * Each step references a CSS data‑attribute selector and translation keys.
 *
 * Steps targeting desktop-only elements (sidebar nav) include a `mobileSelector`
 * fallback that points to the MobileTabBar equivalent. The OnboardingOverlay
 * checks visibility of the primary selector first, then falls back to mobile.
 */

/** Stage 1 — Free Agent (no team yet) */
export const PLAYER_FREE_AGENT_STEPS: TourStep[] = [
  {
    id: 'pfa-header',
    targetSelector: '[data-tour="player-header"]',
    titleKey: 'onboarding.player_fa.header_title',
    descriptionKey: 'onboarding.player_fa.header_desc',
    placement: 'bottom',
  },
  {
    id: 'pfa-card',
    targetSelector: '[data-tour="player-card"]',
    titleKey: 'onboarding.player_fa.card_title',
    descriptionKey: 'onboarding.player_fa.card_desc',
    placement: 'top',
  },
  {
    id: 'pfa-join',
    targetSelector: '[data-tour="player-team"]',
    mobileSelector: '[data-tour="mobile-tab-team"]',
    titleKey: 'onboarding.player_fa.join_title',
    descriptionKey: 'onboarding.player_fa.join_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
  {
    id: 'pfa-payments',
    targetSelector: '[data-tour="player-payments"]',
    mobileSelector: '[data-tour="mobile-tab-payments"]',
    titleKey: 'onboarding.player_fa.payments_title',
    descriptionKey: 'onboarding.player_fa.payments_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
  {
    id: 'pfa-profile',
    targetSelector: '[data-tour="player-profile"]',
    mobileSelector: '[data-tour="mobile-tab-profile"]',
    titleKey: 'onboarding.player_fa.profile_title',
    descriptionKey: 'onboarding.player_fa.profile_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
  {
    id: 'pfa-security',
    targetSelector: '[data-tour="player-security"]',
    titleKey: 'onboarding.player_fa.security_title',
    descriptionKey: 'onboarding.player_fa.security_desc',
    placement: 'right',
  },
  {
    id: 'pfa-settings',
    targetSelector: '[data-tour="player-settings"]',
    mobileSelector: '[data-tour="mobile-tab-settings"]',
    titleKey: 'onboarding.player_fa.settings_title',
    descriptionKey: 'onboarding.player_fa.settings_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
];

/** Stage 2 — Team Member (after joining a team) */
export const PLAYER_TEAM_STEPS: TourStep[] = [
  {
    id: 'pt-welcome',
    targetSelector: '[data-tour="player-header"]',
    titleKey: 'onboarding.player_team.welcome_title',
    descriptionKey: 'onboarding.player_team.welcome_desc',
    placement: 'bottom',
  },
  {
    id: 'pt-switcher',
    targetSelector: '[data-tour="player-team-switcher"]',
    mobileSelector: '[data-tour="player-team-switcher-mobile"]',
    titleKey: 'onboarding.player_team.switcher_title',
    descriptionKey: 'onboarding.player_team.switcher_desc',
    placement: 'bottom',
  },
  {
    id: 'pt-team',
    targetSelector: '[data-tour="player-team"]',
    mobileSelector: '[data-tour="mobile-tab-team"]',
    titleKey: 'onboarding.player_team.team_title',
    descriptionKey: 'onboarding.player_team.team_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
  {
    id: 'pt-payments',
    targetSelector: '[data-tour="player-payments"]',
    mobileSelector: '[data-tour="mobile-tab-payments"]',
    titleKey: 'onboarding.player_team.payments_title',
    descriptionKey: 'onboarding.player_team.payments_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
  {
    id: 'pt-profile',
    targetSelector: '[data-tour="player-profile"]',
    mobileSelector: '[data-tour="mobile-tab-profile"]',
    titleKey: 'onboarding.player_team.profile_title',
    descriptionKey: 'onboarding.player_team.profile_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
  {
    id: 'pt-settings',
    targetSelector: '[data-tour="player-settings"]',
    mobileSelector: '[data-tour="mobile-tab-settings"]',
    titleKey: 'onboarding.player_team.settings_title',
    descriptionKey: 'onboarding.player_team.settings_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
];

export const COACH_STEPS: TourStep[] = [
  // 1  Overview – stats grid (visible on both mobile & desktop)
  {
    id: 'coach-stats',
    targetSelector: '[data-tour="coach-stats"]',
    titleKey: 'onboarding.coach.overview_title',
    descriptionKey: 'onboarding.coach.overview_desc',
    placement: 'bottom',
  },
  // 2  Team info row
  {
    id: 'coach-teaminfo',
    targetSelector: '[data-tour="coach-teaminfo"]',
    titleKey: 'onboarding.coach.teaminfo_title',
    descriptionKey: 'onboarding.coach.teaminfo_desc',
    placement: 'bottom',
  },
  // 3  Roster intelligence
  {
    id: 'coach-rosterintel',
    targetSelector: '[data-tour="coach-rosterintel"]',
    titleKey: 'onboarding.coach.rosterintel_title',
    descriptionKey: 'onboarding.coach.rosterintel_desc',
    placement: 'top',
  },
  // 5  Quick actions
  {
    id: 'coach-quickactions',
    targetSelector: '[data-tour="coach-quickactions"]',
    titleKey: 'onboarding.coach.quickactions_title',
    descriptionKey: 'onboarding.coach.quickactions_desc',
    placement: 'top',
  },
  // 6  Roster nav — desktop sidebar / mobile tab bar
  {
    id: 'coach-roster',
    targetSelector: '[data-tour="coach-roster-nav"]',
    mobileSelector: '[data-tour="mobile-tab-roster"]',
    titleKey: 'onboarding.coach.roster_title',
    descriptionKey: 'onboarding.coach.roster_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
  // 6  "More" menu — mobile only (auto-skips on desktop since element doesn't exist there)
  {
    id: 'coach-more',
    targetSelector: '[data-tour="mobile-tab-more"]',
    titleKey: 'onboarding.coach.more_title',
    descriptionKey: 'onboarding.coach.more_desc',
    placement: 'top',
  },
  // 7  Divisions nav — desktop only (auto-skips on mobile, covered by "More" step)
  {
    id: 'coach-divisions',
    targetSelector: '[data-tour="coach-divisions-nav"]',
    titleKey: 'onboarding.coach.divisions_title',
    descriptionKey: 'onboarding.coach.divisions_desc',
    placement: 'right',
  },
  // 8  Requests — desktop only
  {
    id: 'coach-requests',
    targetSelector: '[data-tour="coach-requests-nav"]',
    titleKey: 'onboarding.coach.requests_title',
    descriptionKey: 'onboarding.coach.requests_desc',
    placement: 'right',
  },
  // 9  Events nav — primary mobile tab + desktop sidebar
  {
    id: 'coach-events',
    targetSelector: '[data-tour="coach-events-nav"]',
    mobileSelector: '[data-tour="mobile-tab-events"]',
    titleKey: 'onboarding.coach.events_title',
    descriptionKey: 'onboarding.coach.events_desc',
    placement: 'right',
    mobilePlacement: 'top',
  },
  // 10  Payments — desktop only
  {
    id: 'coach-payments',
    targetSelector: '[data-tour="coach-payments-nav"]',
    titleKey: 'onboarding.coach.payments_title',
    descriptionKey: 'onboarding.coach.payments_desc',
    placement: 'right',
  },
  // 11  Settings — desktop only
  {
    id: 'coach-settings',
    targetSelector: '[data-tour="coach-settings-nav"]',
    titleKey: 'onboarding.coach.settings_title',
    descriptionKey: 'onboarding.coach.settings_desc',
    placement: 'right',
  },
];

export const STAFF_STEPS: TourStep[] = [
  {
    id: 'staff-overview',
    targetSelector: '[data-tour="staff-header"]',
    titleKey: 'onboarding.staff.overview_title',
    descriptionKey: 'onboarding.staff.overview_desc',
    placement: 'bottom',
  },
  {
    id: 'staff-players',
    targetSelector: '[data-tour="staff-players-nav"]',
    titleKey: 'onboarding.staff.players_title',
    descriptionKey: 'onboarding.staff.players_desc',
    placement: 'right',
  },
  {
    id: 'staff-teams',
    targetSelector: '[data-tour="staff-teams-nav"]',
    titleKey: 'onboarding.staff.teams_title',
    descriptionKey: 'onboarding.staff.teams_desc',
    placement: 'right',
  },
  {
    id: 'staff-permissions',
    targetSelector: '[data-tour="staff-permissions"]',
    titleKey: 'onboarding.staff.permissions_title',
    descriptionKey: 'onboarding.staff.permissions_desc',
    placement: 'bottom',
  },
];

export const ADMIN_STEPS: TourStep[] = [
  {
    id: 'admin-stats',
    targetSelector: '[data-tour="admin-stats-grid"]',
    titleKey: 'onboarding.admin.stats_title',
    descriptionKey: 'onboarding.admin.stats_desc',
    placement: 'bottom',
  },
  {
    id: 'admin-actions',
    targetSelector: '[data-tour="admin-action-items"]',
    titleKey: 'onboarding.admin.actions_title',
    descriptionKey: 'onboarding.admin.actions_desc',
    placement: 'bottom',
  },
  {
    id: 'admin-teams',
    targetSelector: '[data-tour="admin-teams-nav"]',
    titleKey: 'onboarding.admin.teams_title',
    descriptionKey: 'onboarding.admin.teams_desc',
    placement: 'right',
  },
  {
    id: 'admin-events',
    targetSelector: '[data-tour="admin-events-nav"]',
    titleKey: 'onboarding.admin.events_title',
    descriptionKey: 'onboarding.admin.events_desc',
    placement: 'right',
  },
  {
    id: 'admin-revenue',
    targetSelector: '[data-tour="admin-revenue-nav"]',
    titleKey: 'onboarding.admin.revenue_title',
    descriptionKey: 'onboarding.admin.revenue_desc',
    placement: 'right',
  },
  {
    id: 'admin-users',
    targetSelector: '[data-tour="admin-users-nav"]',
    titleKey: 'onboarding.admin.users_title',
    descriptionKey: 'onboarding.admin.users_desc',
    placement: 'right',
  },
  {
    id: 'admin-settings',
    targetSelector: '[data-tour="admin-settings-nav"]',
    titleKey: 'onboarding.admin.settings_title',
    descriptionKey: 'onboarding.admin.settings_desc',
    placement: 'right',
  },
];

/** Map role strings to their tour steps */
export function getStepsForRole(role: string): TourStep[] {
  switch (role?.toUpperCase()) {
    case 'PLAYER_FREE_AGENT':
    case 'PLAYER':
      return PLAYER_FREE_AGENT_STEPS;
    case 'PLAYER_TEAM':
      return PLAYER_TEAM_STEPS;
    case 'COACH': return COACH_STEPS;
    case 'TEAM_MANAGER': return COACH_STEPS;
    case 'STAFF': return STAFF_STEPS;
    case 'ADMIN': return ADMIN_STEPS;
    default: return PLAYER_FREE_AGENT_STEPS;
  }
}
