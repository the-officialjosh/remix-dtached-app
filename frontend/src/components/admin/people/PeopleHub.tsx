import React, { useEffect, useMemo, useState } from 'react';
import { Users2, Download, Mail, UserPlus } from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../../lib/LanguageContext';
import { useToast } from '../../../hooks/useToast';
import { useAuth } from '../../../lib/AuthContext';
import { api } from '../../../lib/api';
import { TabBar } from '../../shared/TabBar';
import { PeopleTable } from './PeopleTable';
import { PeopleFilters } from './PeopleFilters';
import { PersonDetailDrawer, type PersonTabKey } from './PersonDetailDrawer';
import StaffPromotePanel from './StaffPromotePanel';
import AddPlayerModal from './AddPlayerModal';
import { usePresenceTick } from './usePresenceTick';
import { type PeopleSegment, SEGMENTS, ROLE_FOR_SEGMENT } from './segments';
import { readSegmentFromUrl, writeSegmentToUrl } from './urlSegment';
import { getColumnsForSegment } from './peopleColumns';
import { getFiltersForSegment, filterPlayers, filterUsers } from './peopleFilterConfig';
import type { AdminUser, AdminPlayer, TeamStandings } from '../../../types';

export type { PeopleSegment } from './segments';

interface PeopleHubProps {
  teams: TeamStandings[];
  onUpdate: () => void;
}

export default function PeopleHub({ teams, onUpdate }: PeopleHubProps) {
  const { t } = useLanguage();
  const { token } = useAuth();
  const { showToast, ToastOverlay } = useToast();
  const [emailingSheet, setEmailingSheet] = useState(false);
  const [showAdd, setShowAdd] = useState(false);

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

  // Tick every 30s so "2m ago" → "3m ago" updates without a refetch.
  usePresenceTick();

  const [selectedUser, setSelectedUser] = useState<AdminUser | null>(null);
  const [selectedPlayer, setSelectedPlayer] = useState<AdminPlayer | null>(null);
  const [initialDrawerTab, setInitialDrawerTab] = useState<PersonTabKey | undefined>();

  const isPlayerSegment = segment === 'players';
  const canEmailExport = segment === 'players' || segment === 'coaches' || segment === 'all';

  // Email a contact sheet for the current segment (players / coaches / all) to the admin inbox.
  const emailContactSheet = async () => {
    setEmailingSheet(true);
    try {
      const res = await api.admin.emailPeopleContactSheet(segment);
      if (res.sent) {
        showToast(t('admin.players.toast_export_emailed'));
      } else {
        showToast(t('admin.players.toast_export_disabled'), 'error');
      }
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.players.toast_export_failed'), 'error');
    } finally {
      setEmailingSheet(false);
    }
  };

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
  const filteredUsers = useMemo(
    () => filterUsers(users, { search, userStatusFilter, presenceFilter }),
    [users, search, userStatusFilter, presenceFilter],
  );

  const filteredPlayers = useMemo(
    () => filterPlayers(players, {
      search, statusFilter, positionFilter, teamFilter, verifiedFilter, presenceFilter, users,
    }),
    [players, users, search, positionFilter, statusFilter, presenceFilter, teamFilter, verifiedFilter],
  );

  // Segment tab config.
  const segmentTabs = SEGMENTS.map(key => ({ key, label: t(`admin.people.segments.${key}`) }));

  // Per-segment filter + column configs (extracted from this orchestrator).
  const filterFields = useMemo(
    () => getFiltersForSegment(segment, {
      t,
      teams,
      statusFilter, setStatusFilter,
      positionFilter, setPositionFilter,
      teamFilter, setTeamFilter,
      verifiedFilter, setVerifiedFilter,
      userStatusFilter, setUserStatusFilter,
      presenceFilter, setPresenceFilter,
    }),
    [segment, t, teams, statusFilter, positionFilter, teamFilter, verifiedFilter, userStatusFilter, presenceFilter],
  );

  const columnConfig = useMemo(
    () => getColumnsForSegment(
      segment,
      { t, playersByUserId },
      { t, users },
    ),
    [segment, t, playersByUserId, users],
  );

  const handleUserRowClick = (u: AdminUser) => {
    setSelectedUser(u);
    // Only attach a Player tab when the clicked user is themselves a player.
    // Player.user on the backend is the *owner* of the row — for kids that's
    // the guardian. Looking up by user id alone incorrectly surfaces a child's
    // profile under a coach/parent user. See #719.
    const linked = u.role === 'PLAYER' ? playersByUserId.get(u.id) : undefined;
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

  // Role-based left-border accent — blue for players, yellow for coaches. Helps
  // scan the mixed-role All segment at a glance without the pill/chip strips
  // the user has rejected. See #735.
  const userRowAccent = (u: AdminUser): string | undefined => {
    if (u.role === 'PLAYER') return 'border-l-[3px] border-l-blue-500';
    if (u.role === 'COACH') return 'border-l-[3px] border-l-yellow-500';
    return undefined;
  };
  const playerRowAccent = (): string => 'border-l-[3px] border-l-blue-500';

  return (
    <div className="space-y-5">
      {ToastOverlay}
      <AddPlayerModal
        open={showAdd}
        onClose={() => setShowAdd(false)}
        onCreated={() => { setShowAdd(false); loadPlayers(); showToast(t('admin.add_player.created')); }}
      />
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
        <div className="flex items-center gap-2 flex-wrap">
          <button
            onClick={() => setShowAdd(true)}
            className="group flex items-center gap-1.5 px-3.5 py-2 text-xs font-black text-zinc-950 bg-yellow-500 hover:bg-yellow-400 rounded-xl transition-all"
          >
            <UserPlus className="w-3.5 h-3.5" />
            {t('admin.add_player.button')}
          </button>
          {canEmailExport && (
            <>
            {isPlayerSegment && (
              <button
                onClick={() => api.admin.exportPlayers()}
                className="group flex items-center gap-1.5 px-3.5 py-2 text-xs font-bold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 hover:border-zinc-700 rounded-xl transition-all"
              >
                <Download className="w-3.5 h-3.5 text-zinc-500 group-hover:text-zinc-300 transition-colors" />
                {t('admin.players.export_csv')}
              </button>
            )}
            <button
              onClick={emailContactSheet}
              disabled={emailingSheet}
              className="group flex items-center gap-1.5 px-3.5 py-2 text-xs font-bold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 hover:border-zinc-700 rounded-xl transition-all disabled:opacity-50 disabled:cursor-not-allowed"
            >
              <Mail className="w-3.5 h-3.5 text-zinc-500 group-hover:text-zinc-300 transition-colors" />
              {emailingSheet ? t('admin.players.export_sending') : t('admin.players.export_email')}
            </button>
            {isPlayerSegment && (
              <>
                <div className="w-px h-6 bg-zinc-800/40" />
                <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest">
                  {rowCount} {t('admin.people.count_suffix')}
                </span>
              </>
            )}
            </>
          )}
        </div>
      </motion.div>

      {/* Segmented tabs */}
      <TabBar
        tabs={segmentTabs}
        active={segment}
        onChange={handleSegmentChange}
        variant="pills"
        layoutId="people-segment-tab"
      />

      {/* Staff promotion panel — only surfaced on the staff segment. */}
      {segment === 'staff' && <StaffPromotePanel users={users} onPromoted={refreshAll} />}

      {/* Filters */}
      <PeopleFilters
        searchValue={search}
        onSearchChange={setSearch}
        fields={filterFields}
        onRefresh={refreshAll}
      />

      {/* Table */}
      {columnConfig.kind === 'player' ? (
        <PeopleTable
          rows={filteredPlayers}
          columns={columnConfig.columns}
          getRowKey={p => p.id}
          onRowClick={handlePlayerRowClick}
          loading={loading}
          countLabel={`${filteredPlayers.length} ${t('admin.people.count_suffix')}`}
          getRowAccent={playerRowAccent}
        />
      ) : (
        <PeopleTable
          rows={filteredUsers}
          columns={columnConfig.columns}
          getRowKey={u => u.id}
          onRowClick={handleUserRowClick}
          loading={loading}
          countLabel={`${filteredUsers.length} ${t('admin.people.count_suffix')}`}
          getRowAccent={userRowAccent}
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
