import type { FilterField } from './PeopleFilters';
import type { PeopleSegment } from './segments';
import { PLAYER_STATUSES, POSITIONS } from './segments';
import type { TeamStandings } from '../../../types';

/**
 * Per-segment filter-field configs for the People hub.
 *
 * The fields are just descriptors of existing state (value + setter pairs),
 * so the factory takes a context carrying every filter's current value and
 * its setter. This keeps state ownership in PeopleHub while moving the
 * declarative shape out of the orchestrator.
 */

export interface FilterContext {
  t: (k: string) => string;
  teams: TeamStandings[];
  // Player-segment filters
  statusFilter: string;
  setStatusFilter: (v: string) => void;
  positionFilter: string;
  setPositionFilter: (v: string) => void;
  teamFilter: string;
  setTeamFilter: (v: string) => void;
  verifiedFilter: string;
  setVerifiedFilter: (v: string) => void;
  // User-segment filter
  userStatusFilter: string;
  setUserStatusFilter: (v: string) => void;
  // Shared presence filter
  presenceFilter: string;
  setPresenceFilter: (v: string) => void;
}

function buildPresenceField(ctx: FilterContext): FilterField {
  const { t, presenceFilter, setPresenceFilter } = ctx;
  return {
    type: 'select',
    key: 'presence',
    label: t('admin.people.col.status'),
    value: presenceFilter,
    onChange: setPresenceFilter,
    options: [
      { value: '', label: t('admin.people.filter_all_presence') },
      { value: 'ONLINE', label: t('admin.people.online') },
      { value: 'OFFLINE', label: t('admin.people.offline') },
    ],
  };
}

function buildPlayerFilters(ctx: FilterContext): FilterField[] {
  const {
    t,
    teams,
    statusFilter,
    setStatusFilter,
    positionFilter,
    setPositionFilter,
    teamFilter,
    setTeamFilter,
    verifiedFilter,
    setVerifiedFilter,
  } = ctx;
  return [
    buildPresenceField(ctx),
    {
      type: 'select',
      key: 'status',
      label: t('admin.players.status') || 'Status',
      value: statusFilter,
      onChange: setStatusFilter,
      options: [
        { value: '', label: t('filter.all_statuses') },
        ...PLAYER_STATUSES.map(s => ({ value: s, label: s.replace(/_/g, ' ') })),
      ],
    },
    {
      type: 'select',
      key: 'position',
      label: t('admin.people.col.position'),
      value: positionFilter,
      onChange: setPositionFilter,
      options: [
        { value: '', label: t('filter.all_positions') },
        ...POSITIONS.map(p => ({ value: p, label: p })),
      ],
    },
    {
      type: 'select',
      key: 'team',
      label: t('admin.people.col.team'),
      value: teamFilter,
      onChange: setTeamFilter,
      options: [
        { value: '', label: t('filter.all_teams') },
        ...teams.map(team => ({ value: String(team.id), label: team.name })),
      ],
    },
    {
      type: 'select',
      key: 'verified',
      label: t('admin.people.col.verified'),
      value: verifiedFilter,
      onChange: setVerifiedFilter,
      options: [
        { value: '', label: t('filter.all_verification') },
        { value: 'VERIFIED', label: t('common.verified') },
        { value: 'UNVERIFIED', label: t('common.unverified') },
      ],
    },
  ];
}

function buildUserStatusFilter(ctx: FilterContext): FilterField {
  const { t, userStatusFilter, setUserStatusFilter } = ctx;
  return {
    type: 'select',
    key: 'status',
    label: t('admin.people.col.status'),
    value: userStatusFilter,
    onChange: setUserStatusFilter,
    options: [
      { value: '', label: t('filter.all_statuses') },
      { value: 'ACTIVE', label: t('admin.users.active') },
      { value: 'SUSPENDED', label: t('admin.users.suspended') },
    ],
  };
}

export function getFiltersForSegment(
  segment: PeopleSegment,
  ctx: FilterContext,
): FilterField[] {
  if (segment === 'players') {
    return buildPlayerFilters(ctx);
  }
  if (segment === 'coaches') {
    return [buildPresenceField(ctx)];
  }
  return [buildUserStatusFilter(ctx)];
}
