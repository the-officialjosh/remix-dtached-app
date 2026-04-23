import type { FilterField } from './PeopleFilters';
import type { PeopleSegment } from './segments';
import { PLAYER_STATUSES, POSITIONS } from './segments';
import { isOnline } from './presence';
import type { AdminPlayer, AdminUser, TeamStandings } from '../../../types';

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

/**
 * Predicate inputs for the row-level filtering side of the filter system.
 * Everything here is a plain value — the caller owns React state.
 */
export interface UserPredicateInput {
  search: string;
  userStatusFilter: string;
  presenceFilter: string;
}

export interface PlayerPredicateInput {
  search: string;
  statusFilter: string;
  positionFilter: string;
  teamFilter: string;
  verifiedFilter: string;
  presenceFilter: string;
  users: AdminUser[];
}

export function filterUsers(users: AdminUser[], input: UserPredicateInput): AdminUser[] {
  const { search, userStatusFilter, presenceFilter } = input;
  const q = search.trim().toLowerCase();
  return users.filter(u => {
    if (userStatusFilter === 'ACTIVE' && u.isActive === false) return false;
    if (userStatusFilter === 'SUSPENDED' && u.isActive !== false) return false;
    if (presenceFilter === 'ONLINE' && !isOnline(u.lastActiveAt)) return false;
    if (presenceFilter === 'OFFLINE' && isOnline(u.lastActiveAt)) return false;
    if (!q) return true;
    const hay = `${u.firstName ?? ''} ${u.lastName ?? ''} ${u.email ?? ''}`.toLowerCase();
    return hay.includes(q);
  });
}

export function filterPlayers(players: AdminPlayer[], input: PlayerPredicateInput): AdminPlayer[] {
  const { search, statusFilter, positionFilter, teamFilter, verifiedFilter, presenceFilter, users } = input;
  const q = search.trim().toLowerCase();
  return players.filter(p => {
    if (positionFilter && p.position !== positionFilter) return false;
    if (statusFilter && (p.status ?? '') !== statusFilter) return false;
    if (presenceFilter) {
      const linked = p.linkedUserId ? Number(p.linkedUserId) : NaN;
      const linkedUser = !Number.isNaN(linked) ? users.find(u => u.id === linked) : undefined;
      const online = isOnline(linkedUser?.lastActiveAt);
      if (presenceFilter === 'ONLINE' && !online) return false;
      if (presenceFilter === 'OFFLINE' && online) return false;
    }
    if (teamFilter && String(p.teamId ?? p.team?.id ?? '') !== teamFilter) return false;
    if (verifiedFilter === 'VERIFIED' && !p.isVerified) return false;
    if (verifiedFilter === 'UNVERIFIED' && p.isVerified) return false;
    if (!q) return true;
    const hay = `${p.firstName ?? ''} ${p.lastName ?? ''} ${p.name ?? ''} ${p.email ?? ''}`.toLowerCase();
    return hay.includes(q);
  });
}
