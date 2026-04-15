// ══════════════════════════════════════════════════════════
// Dev-only seed for the landing page Events section.
//
// When the DB returns no published events, the redesigned landing
// page hides the Events section entirely — which makes local preview
// development awkward. `withDevEventsFallback` returns realistic mock
// data ONLY in dev (`import.meta.env.DEV`); in production it returns
// the real list unchanged. Vite replaces `import.meta.env.DEV` at
// build time, so the mock data tree-shakes out of the prod bundle.
// ══════════════════════════════════════════════════════════

import type { TournamentEvent } from '../../types';

export const mockEvents: TournamentEvent[] = [
  {
    id: -1,
    name: 'Dtached Summer Showcase 2026',
    nameFr: 'Vitrine estivale Dtached 2026',
    description:
      'Two-day 7v7 flag football showcase featuring top divisions across Quebec and Ontario.',
    descriptionFr:
      'Vitrine de flag football 7c7 sur deux jours mettant en vedette les meilleures divisions du Québec et de l’Ontario.',
    location: 'Complexe sportif Claude-Robillard',
    address: '1000 Av. Émile-Journault',
    city: 'Montreal',
    provinceState: 'QC',
    startDate: '2026-06-27',
    endDate: '2026-06-28',
    registrationDeadline: '2026-06-15',
    format: '7v7',
    status: 'PUBLISHED',
    maxTeams: 32,
    bannerUrl: '',
    eventType: 'TOURNAMENT',
    divisions: [
      { id: -101, name: 'U16 Boys', nameFr: 'U16 Garçons', ageGroup: 'U16' },
      { id: -102, name: 'U18 Boys', nameFr: 'U18 Garçons', ageGroup: 'U18' },
      { id: -103, name: 'Open Women', nameFr: 'Femmes Ouvert', ageGroup: 'Open' },
    ],
    fields: [
      { id: -201, name: 'Field 1', location: 'Complexe Claude-Robillard', surfaceType: 'Turf' },
      { id: -202, name: 'Field 2', location: 'Complexe Claude-Robillard', surfaceType: 'Turf' },
    ],
    packages: [
      {
        id: -301,
        name: 'Team Entry',
        nameFr: 'Inscription d’équipe',
        priceCents: 75000,
        scope: 'TEAM',
        active: true,
        isDefault: true,
      },
    ],
    registeredTeams: 18,
    registeredPlayers: 162,
  },
  {
    id: -2,
    name: 'Dtached Fall Combine 2026',
    nameFr: 'Combine d’automne Dtached 2026',
    description:
      'Individual skills combine: 40-yard dash, route running, and live 7v7 evaluations for prospects.',
    descriptionFr:
      'Combine individuel : sprint de 40 verges, courses de tracés et évaluations en 7c7 en direct pour les espoirs.',
    location: 'Stade Hébert',
    address: '6068 Rue Lemay',
    city: 'Montreal',
    provinceState: 'QC',
    startDate: '2026-10-10',
    endDate: '2026-10-11',
    registrationDeadline: '2026-09-25',
    format: '7v7',
    status: 'PUBLISHED',
    maxTeams: 0,
    bannerUrl: '',
    eventType: 'COMBINE',
    divisions: [
      { id: -111, name: 'Open Men', nameFr: 'Hommes Ouvert', ageGroup: 'Open' },
      { id: -112, name: 'Open Women', nameFr: 'Femmes Ouvert', ageGroup: 'Open' },
    ],
    fields: [
      { id: -211, name: 'Main Field', location: 'Stade Hébert', surfaceType: 'Turf' },
    ],
    packages: [
      {
        id: -311,
        name: 'Player Entry',
        nameFr: 'Inscription joueur',
        priceCents: 6500,
        scope: 'PLAYER',
        active: true,
        isDefault: true,
      },
    ],
    registeredTeams: 0,
    registeredPlayers: 47,
  },
];

/**
 * Returns mock events when running in dev with no real events,
 * otherwise returns the real list unchanged.
 *
 * The `import.meta.env.DEV` check is a Vite compile-time constant —
 * in production builds it evaluates to `false` and the whole branch
 * (including `mockEvents`) is dropped by tree-shaking.
 */
export function withDevEventsFallback(realEvents: TournamentEvent[]): TournamentEvent[] {
  if (import.meta.env.DEV && realEvents.length === 0) {
    return mockEvents;
  }
  return realEvents;
}
