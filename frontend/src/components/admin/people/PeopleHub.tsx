import React, { useEffect, useMemo, useState } from 'react';
import { Users2, Download, UserCircle, CheckCircle2, XCircle } from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../../lib/LanguageContext';
import { useAuth } from '../../../lib/AuthContext';
import { api } from '../../../lib/api';
import { timeAgo } from '../../../lib/timeAgo';
import { formatRole } from '../../../lib/utils';
import { TabBar } from '../../shared/TabBar';
import { PeopleTable, type PeopleColumn } from './PeopleTable';
import { PeopleFilters, type FilterField } from './PeopleFilters';
import { PersonDetailDrawer, type PersonTabKey } from './PersonDetailDrawer';
import type { AdminUser, AdminPlayer, TeamStandings } from '../../../types';

export type PeopleSegment = 'all' | 'players' | 'coaches' | 'staff' | 'admins';

const SEGMENTS: PeopleSegment[] = ['all', 'players', 'coaches', 'staff', 'admins'];

const ROLE_FOR_SEGMENT: Record<Exclude<PeopleSegment, 'all' | 'players'>, string> = {
  coaches: 'COACH',
  staff: 'STAFF',
  admins: 'ADMIN',
};

const POSITIONS = ['QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'ATH'];
const PLAYER_STATUSES = ['ON_TEAM', 'FREE_AGENT', 'PENDING_TRANSFER', 'PENDING_MATCH', 'INACTIVE'];

const ONLINE_THRESHOLD_MS = 2 * 60 * 1000;

function parseServerTimestamp(value?: string | null): number | null {
  if (!value) return null;
  const normalized = value.endsWith('Z') || value.includes('+') || value.includes('-', 10)
    ? value
    : value + 'Z';
  const ts = new Date(normalized).getTime();
  return Number.isNaN(ts) ? null : ts;
}

function isOnline(lastActiveAt?: string | null): boolean {
  const ts = parseServerTimestamp(lastActiveAt);
  if (ts === null) return false;
  return Date.now() - ts < ONLINE_THRESHOLD_MS;
}

function renderPresence(lastActiveAt: string | null | undefined, t: (k: string) => string): React.ReactElement {
  if (!lastActiveAt) {
    return (
      <span className="flex items-center gap-1.5">
        <span className="w-2 h-2 rounded-full bg-zinc-700" />
        <span className="text-xs font-bold text-zinc-500">{t('admin.people.never_active')}</span>
      </span>
    );
  }
  if (isOnline(lastActiveAt)) {
    return (
      <span className="flex items-center gap-1.5">
        <span className="w-2 h-2 rounded-full bg-green-400" />
        <span className="text-xs font-bold text-green-400">{t('admin.people.online')}</span>
      </span>
    );
  }
  return (
    <span className="flex items-center gap-1.5">
      <span className="w-2 h-2 rounded-full bg-zinc-500" />
      <span className="text-xs font-semibold text-zinc-400">{timeAgo(lastActiveAt)}</span>
    </span>
  );
}

interface PersonAvatarProps {
  src?: string | null;
  name?: string;
  tone?: 'neutral' | 'player';
}

function PersonAvatar({ src, name, tone = 'neutral' }: PersonAvatarProps) {
  const toneClass = tone === 'player'
    ? 'bg-blue-500/15 text-blue-400'
    : 'bg-zinc-800 text-zinc-400';
  if (src) {
    return (
      <img
        src={src}
        alt={name || ''}
        loading="lazy"
        onError={e => { (e.currentTarget as HTMLImageElement).style.display = 'none'; }}
        className="w-8 h-8 rounded-xl object-cover bg-zinc-900"
      />
    );
  }
  return (
    <div className={`w-8 h-8 rounded-xl flex items-center justify-center ${toneClass}`}>
      <UserCircle className="w-4 h-4" />
    </div>
  );
}

const roleBorderColor = (role?: string) => {
  switch (role) {
    case 'ADMIN': return 'border-l-red-500/60';
    case 'STAFF': return 'border-l-purple-500/60';
    case 'COACH': return 'border-l-yellow-500/60';
    case 'TEAM_MANAGER': return 'border-l-orange-500/60';
    case 'PLAYER': return 'border-l-blue-500/60';
    default: return 'border-l-transparent';
  }
};

function readSegmentFromUrl(): PeopleSegment {
  const params = new URLSearchParams(window.location.search);
  const segment = params.get('segment') as PeopleSegment | null;
  return segment && SEGMENTS.includes(segment) ? segment : 'all';
}

function writeSegmentToUrl(segment: PeopleSegment) {
  const params = new URLSearchParams(window.location.search);
  params.set('segment', segment);
  window.history.replaceState({}, '', `?${params.toString()}`);
}

interface PeopleHubProps {
  teams: TeamStandings[];
  onUpdate: () => void;
}

export default function PeopleHub({ teams, onUpdate }: PeopleHubProps) {
  const { t } = useLanguage();
  const { token } = useAuth();

  const [segment, setSegment] = useState<PeopleSegment>(() => readSegmentFromUrl());
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [players, setPlayers] = useState<AdminPlayer[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [positionFilter, setPositionFilter] = useState('');
  const [teamFilter, setTeamFilter] = useState('');
  const [verifiedFilter, setVerifiedFilter] = useState('');
  const [userStatusFilter, setUserStatusFilter] = useState('');
  const [presenceFilter, setPresenceFilter] = useState('');

  // Force a re-render every 30s so "2m ago" → "3m ago" ticks along without a refetch.
  const [, setTick] = useState(0);
  useEffect(() => {
    const id = window.setInterval(() => setTick(n => n + 1), 30_000);
    return () => window.clearInterval(id);
  }, []);

  const [selectedUser, setSelectedUser] = useState<AdminUser | null>(null);
  const [selectedPlayer, setSelectedPlayer] = useState<AdminPlayer | null>(null);
  const [initialDrawerTab, setInitialDrawerTab] = useState<PersonTabKey | undefined>();

  const isPlayerSegment = segment === 'players';

  const loadUsers = () => {
    const role = segment === 'all'
      ? undefined
      : segment === 'players'
        ? 'PLAYER'
        : ROLE_FOR_SEGMENT[segment as Exclude<PeopleSegment, 'all' | 'players'>];
    return api.admin.getUsers({ role })
      .then((data: AdminUser[]) => setUsers(data))
      .catch((err) => { console.warn('Failed to load users:', err.message); setUsers([]); });
  };

  const loadPlayers = () => {
    return api.admin.getPlayers()
      .then((data: AdminPlayer[]) => setPlayers(data))
      .catch((err) => { console.warn('Failed to load players:', err.message); setPlayers([]); });
  };

  useEffect(() => {
    if (!token) return;
    setLoading(true);
    const work = isPlayerSegment
      ? Promise.all([loadPlayers(), loadUsers()])
      : Promise.all([loadUsers(), loadPlayers()]);
    work.finally(() => setLoading(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token, segment]);

  useEffect(() => {
    const onPopState = () => setSegment(readSegmentFromUrl());
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  const handleSegmentChange = (next: string) => {
    const seg = next as PeopleSegment;
    if (!SEGMENTS.includes(seg)) return;
    setSegment(seg);
    writeSegmentToUrl(seg);
  };

  // Index players by linked user id for fast lookup across segments.
  const playersByUserId = useMemo(() => {
    const map = new Map<number, AdminPlayer>();
    for (const p of players) {
      const linked = p.linkedUserId ? Number(p.linkedUserId) : undefined;
      if (linked && !Number.isNaN(linked)) map.set(linked, p);
    }
    return map;
  }, [players]);

  // Derived rows for the active segment.
  const filteredUsers = useMemo(() => {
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
  }, [users, search, userStatusFilter, presenceFilter]);

  const filteredPlayers = useMemo(() => {
    const q = search.trim().toLowerCase();
    return players.filter(p => {
      if (positionFilter && p.position !== positionFilter) return false;
      if (statusFilter) {
        const status = p.status ?? p.membershipStatus ?? p.registrationStatus ?? '';
        if (status !== statusFilter) return false;
      }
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
  }, [players, users, search, positionFilter, statusFilter, presenceFilter, teamFilter, verifiedFilter]);

  // Segment tab config.
  const segmentTabs = SEGMENTS.map(key => ({ key, label: t(`admin.people.segments.${key}`) }));

  // Filter schema per segment.
  const presenceField: FilterField = {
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

  const filterFields: FilterField[] = useMemo(() => {
    if (isPlayerSegment) {
      return [
        presenceField,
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
    if (segment === 'coaches') {
      return [presenceField];
    }
    return [
      {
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
      },
    ];
  }, [isPlayerSegment, segment, statusFilter, positionFilter, teamFilter, verifiedFilter, userStatusFilter, presenceFilter, teams, t]);

  // Column schemas.
  const userColumns: PeopleColumn<AdminUser>[] = [
    {
      key: 'name',
      header: t('admin.people.col.name'),
      render: u => {
        const linkedPlayer = playersByUserId.get(u.id);
        const src = u.photoUrl || linkedPlayer?.playerPhotoUrl || linkedPlayer?.photoUrl || linkedPlayer?.photo;
        const tone = u.role === 'PLAYER' ? 'player' : 'neutral';
        return (
          <div className="flex items-center gap-2.5">
            <PersonAvatar src={src} name={`${u.firstName ?? ''} ${u.lastName ?? ''}`.trim()} tone={tone} />
            <div className="min-w-0">
              <div className="text-sm font-bold text-white truncate">{u.firstName} {u.lastName}</div>
              <div className="text-[11px] text-zinc-500 truncate">{u.email}</div>
            </div>
          </div>
        );
      },
    },
    {
      key: 'role',
      header: t('admin.people.col.role'),
      render: u => <span className="text-xs text-zinc-300 font-semibold">{formatRole(u.role)}</span>,
    },
    {
      key: 'status',
      header: t('admin.people.col.status'),
      render: u => {
        // Show presence (online / "2h ago") for players and coaches; keep
        // account status (active / suspended) for admin/staff/team-manager.
        if (u.role === 'PLAYER' || u.role === 'COACH') {
          return renderPresence(u.lastActiveAt, t);
        }
        return (
          <span className="flex items-center gap-1.5">
            <span className={`w-2 h-2 rounded-full ${u.isActive !== false ? 'bg-green-400' : 'bg-red-400'}`} />
            <span className={`text-xs font-bold ${u.isActive !== false ? 'text-green-400' : 'text-red-400'}`}>
              {u.isActive !== false ? t('admin.users.active') : t('admin.users.suspended')}
            </span>
          </span>
        );
      },
    },
    {
      key: 'joined',
      header: t('admin.people.col.joined'),
      render: u => <span className="text-xs text-zinc-400">{u.createdAt ? timeAgo(u.createdAt) : '\u2014'}</span>,
    },
  ];

  const playerColumns: PeopleColumn<AdminPlayer>[] = [
    {
      key: 'name',
      header: t('admin.people.col.name'),
      render: p => {
        const src = p.playerPhotoUrl || p.photoUrl || p.photo;
        const name = `${p.firstName || p.name || ''} ${p.lastName || ''}`.trim();
        return (
          <div className="flex items-center gap-2.5">
            <PersonAvatar src={src} name={name} tone="player" />
            <div className="min-w-0">
              <div className="text-sm font-bold text-white truncate">{p.firstName || p.name} {p.lastName || ''}</div>
              <div className="text-[11px] text-zinc-500 truncate">{p.email || ''}</div>
            </div>
          </div>
        );
      },
    },
    {
      key: 'presence',
      header: t('admin.people.col.status'),
      render: p => {
        const linked = p.linkedUserId ? Number(p.linkedUserId) : NaN;
        const linkedUser = !Number.isNaN(linked) ? users.find(u => u.id === linked) : undefined;
        return renderPresence(linkedUser?.lastActiveAt, t);
      },
    },
    {
      key: 'position',
      header: t('admin.people.col.position'),
      render: p => <span className="text-xs font-semibold text-zinc-300">{p.position || '\u2014'}</span>,
    },
    {
      key: 'number',
      header: t('admin.people.col.number'),
      align: 'center',
      render: p => <span className="text-xs font-bold text-yellow-500">{p.number ?? '\u2014'}</span>,
    },
    {
      key: 'team',
      header: t('admin.people.col.team'),
      render: p => <span className="text-xs text-zinc-300">{p.team?.name || p.teamName || '\u2014'}</span>,
    },
    {
      key: 'verified',
      header: t('admin.people.col.verified'),
      align: 'center',
      render: p => p.isVerified
        ? <CheckCircle2 className="inline w-4 h-4 text-green-400" aria-label={t('common.verified')} />
        : <XCircle className="inline w-4 h-4 text-zinc-600" aria-label={t('common.unverified')} />,
    },
  ];

  const handleUserRowClick = (u: AdminUser) => {
    setSelectedUser(u);
    const linked = playersByUserId.get(u.id);
    setSelectedPlayer(linked ?? null);
    setInitialDrawerTab(linked ? 'player' : 'account');
  };

  const handlePlayerRowClick = (p: AdminPlayer) => {
    setSelectedPlayer(p);
    const linkedUserId = p.linkedUserId ? Number(p.linkedUserId) : NaN;
    const matched = !Number.isNaN(linkedUserId) ? users.find(u => u.id === linkedUserId) : undefined;
    if (matched) {
      setSelectedUser(matched);
      setInitialDrawerTab('player');
    } else {
      // Fall back to a minimal AdminUser so the drawer can still render the Player tab.
      setSelectedUser({
        id: !Number.isNaN(linkedUserId) ? linkedUserId : p.id,
        email: p.email || '',
        firstName: p.firstName || p.name,
        lastName: p.lastName,
        role: 'PLAYER',
        isActive: true,
      });
      setInitialDrawerTab('player');
    }
  };

  const closeDrawer = () => {
    setSelectedUser(null);
    setSelectedPlayer(null);
  };

  const refreshAll = () => {
    setLoading(true);
    Promise.all([loadUsers(), loadPlayers()]).finally(() => setLoading(false));
  };

  const handleUserChange = (updated: AdminUser) => {
    setSelectedUser(updated);
    setUsers(prev => prev.map(u => u.id === updated.id ? updated : u));
  };

  const handleUserDeleted = () => {
    if (selectedUser) setUsers(prev => prev.filter(u => u.id !== selectedUser.id));
    closeDrawer();
    onUpdate();
  };

  const handlePlayerChange = (updated: AdminPlayer) => {
    setSelectedPlayer(updated);
    setPlayers(prev => prev.map(p => p.id === updated.id ? updated : p));
  };

  const handlePlayerDeleted = () => {
    if (selectedPlayer) setPlayers(prev => prev.filter(p => p.id !== selectedPlayer.id));
    closeDrawer();
    onUpdate();
  };

  const rowCount = isPlayerSegment ? filteredPlayers.length : filteredUsers.length;

  return (
    <div className="space-y-5">
      {/* Header */}
      <motion.div
        initial={{ opacity: 0, y: -10 }}
        animate={{ opacity: 1, y: 0 }}
        className="flex justify-between items-center flex-wrap gap-4"
      >
        <div className="flex items-center gap-3">
          <div className="p-2.5 bg-yellow-500/10 rounded-xl border border-yellow-500/20">
            <Users2 className="w-5 h-5 text-yellow-500" />
          </div>
          <div>
            <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">{t('admin.people.title')}</h3>
            <p className="text-[11px] text-zinc-500 mt-0.5">{t('admin.people.subtitle')}</p>
          </div>
        </div>
        {isPlayerSegment && (
          <div className="flex items-center gap-2">
            <button
              onClick={() => api.admin.exportPlayers()}
              className="group flex items-center gap-1.5 px-3.5 py-2 text-xs font-bold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 hover:border-zinc-700 rounded-xl transition-all"
            >
              <Download className="w-3.5 h-3.5 text-zinc-500 group-hover:text-zinc-300 transition-colors" />
              {t('admin.players.export_csv')}
            </button>
            <div className="w-px h-6 bg-zinc-800/40" />
            <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest">
              {rowCount} {t('admin.people.count_suffix')}
            </span>
          </div>
        )}
      </motion.div>

      {/* Segmented tabs */}
      <TabBar
        tabs={segmentTabs}
        active={segment}
        onChange={handleSegmentChange}
        variant="pills"
        layoutId="people-segment-tab"
      />

      {/* Filters */}
      <PeopleFilters
        searchValue={search}
        onSearchChange={setSearch}
        fields={filterFields}
        onRefresh={refreshAll}
      />

      {/* Table */}
      {isPlayerSegment ? (
        <PeopleTable
          rows={filteredPlayers}
          columns={playerColumns}
          getRowKey={p => p.id}
          onRowClick={handlePlayerRowClick}
          rowAccentClass={() => roleBorderColor('PLAYER')}
          loading={loading}
          countLabel={`${filteredPlayers.length} ${t('admin.people.count_suffix')}`}
        />
      ) : (
        <PeopleTable
          rows={filteredUsers}
          columns={userColumns}
          getRowKey={u => u.id}
          onRowClick={handleUserRowClick}
          rowAccentClass={u => roleBorderColor(u.role)}
          loading={loading}
          countLabel={`${filteredUsers.length} ${t('admin.people.count_suffix')}`}
        />
      )}

      {/* Drawer */}
      <PersonDetailDrawer
        user={selectedUser}
        player={selectedPlayer}
        teams={teams}
        onClose={closeDrawer}
        onUserChange={handleUserChange}
        onUserDeleted={handleUserDeleted}
        onPlayerChange={handlePlayerChange}
        onPlayerDeleted={handlePlayerDeleted}
        initialTab={initialDrawerTab}
      />
    </div>
  );
}
