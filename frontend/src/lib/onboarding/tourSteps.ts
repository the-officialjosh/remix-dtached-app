import type { TourStep } from './types';

/**
 * Role-specific tour step definitions.
 * Each step references a CSS data-attribute selector and translation keys.
 */

export const PLAYER_STEPS: TourStep[] = [
  {
    id: 'player-welcome',
    targetSelector: '[data-tour="player-header"]',
    titleKey: 'onboarding.player.welcome_title',
    descriptionKey: 'onboarding.player.welcome_desc',
    placement: 'bottom',
  },
  {
    id: 'player-team',
    targetSelector: '[data-tour="player-team"]',
    titleKey: 'onboarding.player.team_title',
    descriptionKey: 'onboarding.player.team_desc',
    placement: 'bottom',
  },
  {
    id: 'player-events',
    targetSelector: '[data-tour="player-events"]',
    titleKey: 'onboarding.player.events_title',
    descriptionKey: 'onboarding.player.events_desc',
    placement: 'bottom',
  },
  {
    id: 'player-card',
    targetSelector: '[data-tour="player-card"]',
    titleKey: 'onboarding.player.card_title',
    descriptionKey: 'onboarding.player.card_desc',
    placement: 'left',
  },
  {
    id: 'player-settings',
    targetSelector: '[data-tour="player-settings"]',
    titleKey: 'onboarding.player.settings_title',
    descriptionKey: 'onboarding.player.settings_desc',
    placement: 'top',
  },
];

export const COACH_STEPS: TourStep[] = [
  {
    id: 'coach-sidebar',
    targetSelector: '[data-tour="coach-sidebar"]',
    titleKey: 'onboarding.coach.sidebar_title',
    descriptionKey: 'onboarding.coach.sidebar_desc',
    placement: 'right',
  },
  {
    id: 'coach-overview',
    targetSelector: '[data-tour="coach-overview"]',
    titleKey: 'onboarding.coach.overview_title',
    descriptionKey: 'onboarding.coach.overview_desc',
    placement: 'bottom',
    navigateTo: 'overview',
  },
  {
    id: 'coach-team',
    targetSelector: '[data-tour="coach-team-nav"]',
    titleKey: 'onboarding.coach.team_title',
    descriptionKey: 'onboarding.coach.team_desc',
    placement: 'right',
  },
  {
    id: 'coach-roster',
    targetSelector: '[data-tour="coach-roster-nav"]',
    titleKey: 'onboarding.coach.roster_title',
    descriptionKey: 'onboarding.coach.roster_desc',
    placement: 'right',
  },
  {
    id: 'coach-requests',
    targetSelector: '[data-tour="coach-requests-nav"]',
    titleKey: 'onboarding.coach.requests_title',
    descriptionKey: 'onboarding.coach.requests_desc',
    placement: 'right',
  },
  {
    id: 'coach-events',
    targetSelector: '[data-tour="coach-events-nav"]',
    titleKey: 'onboarding.coach.events_title',
    descriptionKey: 'onboarding.coach.events_desc',
    placement: 'right',
  },
  {
    id: 'coach-payments',
    targetSelector: '[data-tour="coach-payments-nav"]',
    titleKey: 'onboarding.coach.payments_title',
    descriptionKey: 'onboarding.coach.payments_desc',
    placement: 'right',
  },
  {
    id: 'coach-notifications',
    targetSelector: '[data-tour="coach-notifications"]',
    titleKey: 'onboarding.coach.notifications_title',
    descriptionKey: 'onboarding.coach.notifications_desc',
    placement: 'bottom',
  },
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
    case 'PLAYER': return PLAYER_STEPS;
    case 'COACH': return COACH_STEPS;
    case 'TEAM_MANAGER': return COACH_STEPS; // Same tour as coach
    case 'STAFF': return STAFF_STEPS;
    case 'ADMIN': return ADMIN_STEPS;
    default: return PLAYER_STEPS;
  }
}
