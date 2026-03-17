import type { TourStep } from './types';

/**
 * Role‑specific tour step definitions.
 * Each step references a CSS data‑attribute selector and translation keys.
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
    titleKey: 'onboarding.player_fa.join_title',
    descriptionKey: 'onboarding.player_fa.join_desc',
    placement: 'right',
  },
  {
    id: 'pfa-events',
    targetSelector: '[data-tour="player-events"]',
    titleKey: 'onboarding.player_fa.events_title',
    descriptionKey: 'onboarding.player_fa.events_desc',
    placement: 'right',
  },
  {
    id: 'pfa-payments',
    targetSelector: '[data-tour="player-payments"]',
    titleKey: 'onboarding.player_fa.payments_title',
    descriptionKey: 'onboarding.player_fa.payments_desc',
    placement: 'right',
  },
  {
    id: 'pfa-settings',
    targetSelector: '[data-tour="player-settings"]',
    titleKey: 'onboarding.player_fa.settings_title',
    descriptionKey: 'onboarding.player_fa.settings_desc',
    placement: 'right',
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
    titleKey: 'onboarding.player_team.switcher_title',
    descriptionKey: 'onboarding.player_team.switcher_desc',
    placement: 'bottom',
  },
  {
    id: 'pt-team',
    targetSelector: '[data-tour="player-team"]',
    titleKey: 'onboarding.player_team.team_title',
    descriptionKey: 'onboarding.player_team.team_desc',
    placement: 'right',
  },
  {
    id: 'pt-events',
    targetSelector: '[data-tour="player-events"]',
    titleKey: 'onboarding.player_team.events_title',
    descriptionKey: 'onboarding.player_team.events_desc',
    placement: 'right',
  },
  {
    id: 'pt-notifications',
    targetSelector: '[data-tour="player-notifications"]',
    titleKey: 'onboarding.player_team.notifications_title',
    descriptionKey: 'onboarding.player_team.notifications_desc',
    placement: 'right',
  },
  {
    id: 'pt-settings',
    targetSelector: '[data-tour="player-settings"]',
    titleKey: 'onboarding.player_team.settings_title',
    descriptionKey: 'onboarding.player_team.settings_desc',
    placement: 'right',
  },
];

export const COACH_STEPS: TourStep[] = [
  // 1  Invite hero — THE main focus for new teams
  {
    id: 'coach-invite-hero',
    targetSelector: '[data-tour="coach-invite-hero"]',
    titleKey: 'onboarding.coach.invite_hero_title',
    descriptionKey: 'onboarding.coach.invite_hero_desc',
    placement: 'bottom',
  },
  // 2  Sidebar nav
  {
    id: 'coach-sidebar',
    targetSelector: '[data-tour="coach-sidebar"]',
    titleKey: 'onboarding.coach.sidebar_title',
    descriptionKey: 'onboarding.coach.sidebar_desc',
    placement: 'right',
  },
  // 3  Overview – stats grid
  {
    id: 'coach-stats',
    targetSelector: '[data-tour="coach-stats"]',
    titleKey: 'onboarding.coach.overview_title',
    descriptionKey: 'onboarding.coach.overview_desc',
    placement: 'bottom',
  },
  // 4  Team info row
  {
    id: 'coach-teaminfo',
    targetSelector: '[data-tour="coach-teaminfo"]',
    titleKey: 'onboarding.coach.teaminfo_title',
    descriptionKey: 'onboarding.coach.teaminfo_desc',
    placement: 'bottom',
  },
  // 5  Alerts
  {
    id: 'coach-alerts',
    targetSelector: '[data-tour="coach-alerts"]',
    titleKey: 'onboarding.coach.alerts_title',
    descriptionKey: 'onboarding.coach.alerts_desc',
    placement: 'bottom',
  },
  // 6  Roster intelligence
  {
    id: 'coach-rosterintel',
    targetSelector: '[data-tour="coach-rosterintel"]',
    titleKey: 'onboarding.coach.rosterintel_title',
    descriptionKey: 'onboarding.coach.rosterintel_desc',
    placement: 'top',
  },
  // 7  Quick actions
  {
    id: 'coach-quickactions',
    targetSelector: '[data-tour="coach-quickactions"]',
    titleKey: 'onboarding.coach.quickactions_title',
    descriptionKey: 'onboarding.coach.quickactions_desc',
    placement: 'top',
  },
  // 8  Roster nav
  {
    id: 'coach-roster',
    targetSelector: '[data-tour="coach-roster-nav"]',
    titleKey: 'onboarding.coach.roster_title',
    descriptionKey: 'onboarding.coach.roster_desc',
    placement: 'right',
  },
  // 9  Divisions nav — now emphasizes coach display + player reassignment
  {
    id: 'coach-divisions',
    targetSelector: '[data-tour="coach-divisions-nav"]',
    titleKey: 'onboarding.coach.divisions_title',
    descriptionKey: 'onboarding.coach.divisions_desc',
    placement: 'right',
  },
  // 10  Requests nav
  {
    id: 'coach-requests',
    targetSelector: '[data-tour="coach-requests-nav"]',
    titleKey: 'onboarding.coach.requests_title',
    descriptionKey: 'onboarding.coach.requests_desc',
    placement: 'right',
  },
  // 11  Events nav
  {
    id: 'coach-events',
    targetSelector: '[data-tour="coach-events-nav"]',
    titleKey: 'onboarding.coach.events_title',
    descriptionKey: 'onboarding.coach.events_desc',
    placement: 'right',
  },
  // 12  Payments nav
  {
    id: 'coach-payments',
    targetSelector: '[data-tour="coach-payments-nav"]',
    titleKey: 'onboarding.coach.payments_title',
    descriptionKey: 'onboarding.coach.payments_desc',
    placement: 'right',
  },
  // 13  Notifications
  {
    id: 'coach-notifications',
    targetSelector: '[data-tour="coach-notifications"]',
    titleKey: 'onboarding.coach.notifications_title',
    descriptionKey: 'onboarding.coach.notifications_desc',
    placement: 'bottom',
  },
  // 14  Settings nav — now mentions division toggles + staff assignments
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
    id: 'admin-overview',
    targetSelector: '[data-tour="admin-header"]',
    titleKey: 'onboarding.admin.overview_title',
    descriptionKey: 'onboarding.admin.overview_desc',
    placement: 'bottom',
  },
  {
    id: 'admin-users',
    targetSelector: '[data-tour="admin-users-nav"]',
    titleKey: 'onboarding.admin.users_title',
    descriptionKey: 'onboarding.admin.users_desc',
    placement: 'right',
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
    id: 'admin-requests',
    targetSelector: '[data-tour="admin-requests-nav"]',
    titleKey: 'onboarding.admin.requests_title',
    descriptionKey: 'onboarding.admin.requests_desc',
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
