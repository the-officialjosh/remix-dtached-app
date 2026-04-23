export type PeopleSegment = 'all' | 'players' | 'coaches' | 'staff' | 'admins';

export const SEGMENTS: PeopleSegment[] = ['all', 'players', 'coaches', 'staff', 'admins'];

export const ROLE_FOR_SEGMENT: Record<Exclude<PeopleSegment, 'all' | 'players'>, string> = {
  coaches: 'COACH',
  staff: 'STAFF',
  admins: 'ADMIN',
};

export const POSITIONS = ['QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'ATH'];
export const PLAYER_STATUSES = [
  'ON_TEAM',
  'FREE_AGENT',
  'PENDING_TRANSFER',
  'PENDING_MATCH',
  'INACTIVE',
];
