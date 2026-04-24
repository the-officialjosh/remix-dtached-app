import React, { useState, useEffect } from 'react';
// NOTE: Staff API returns different DTO shapes than main types — using inline casts
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import type { StaffEventScopeDTO } from '../../lib/api/admin';
import { timeAgo } from '../../lib/timeAgo';
import { formatRole, roleColor } from '../../lib/utils';
import type { Game, Player, Team, CoachApplication } from '../../types';

interface StaffStats {
  totalUsers?: number;
  totalTeams?: number;
  totalPlayers?: number;
  totalGames?: number;
  unverifiedPlayers?: number;
}

interface StaffRecentActivity {
  name?: string;
  email?: string;
  role?: string;
  createdAt?: string;
}
import {
  LayoutDashboard, Users, Trophy, UserCheck, Gamepad2, Shield, ShieldCheck,
  AlertTriangle, Search, Eye, TrendingUp, Activity, CheckCircle, XCircle,
  Clock, Clipboard, Lock, Menu, X, Settings, ArrowRight,
  type LucideIcon
} from 'lucide-react';
import SecuritySettings from '../shared/SecuritySettings';
import { MetricCard, SectionHeader, AlertBanner, ActivityFeed, QuickActionGrid, DashboardPanel } from '../shared/DashboardWidgets';
import { useToast } from '../../hooks/useToast';

type StaffTab = 'overview' | 'players' | 'teams' | 'games' | 'settings';


export default function StaffDashboard() {
  const { user, token } = useAuth();
  const { t } = useLanguage();
  const [tab, setTab] = useState<StaffTab>('overview');
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [stats, setStats] = useState<StaffStats | null>(null);
  const [players, setPlayers] = useState<Player[]>([]);
  const [teams, setTeams] = useState<Team[]>([]);
  const [games, setGames] = useState<Game[]>([]);
  const [coachApps, setCoachApps] = useState<CoachApplication[]>([]);
  const [recentActivity, setRecentActivity] = useState<StaffRecentActivity[]>([]);
  const [eventScopes, setEventScopes] = useState<StaffEventScopeDTO[]>([]);
  const [errorKey, setErrorKey] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const { showToast, ToastOverlay } = useToast();

  const NAV_GROUPS = [
    {
      label: '',
      items: [{ key: 'overview' as StaffTab, label: t('staff.overview'), icon: LayoutDashboard }],
    },
    {
      label: t('staff.nav_data') || 'Data',
      items: [
        { key: 'players' as StaffTab, label: t('staff.players'), icon: UserCheck },
        { key: 'teams' as StaffTab, label: t('staff.teams'), icon: Trophy },
        { key: 'games' as StaffTab, label: t('staff.games'), icon: Gamepad2 },
      ],
    },
    {
      label: t('staff.nav_account'),
      items: [
        { key: 'settings' as StaffTab, label: t('staff.settings'), icon: Settings },
      ],
    },
  ];

  const filteredPlayers = players.filter(p =>
    !search || `${p.firstName} ${p.lastName} ${p.email} ${p.teamName || ''}`.toLowerCase().includes(search.toLowerCase())
  );
  const filteredTeams = teams.filter(tm =>
    !search || `${tm.name} ${tm.abbreviation || ''} ${tm.division || ''}`.toLowerCase().includes(search.toLowerCase())
  );

  const pendingApps = coachApps.filter(a => a.status === 'APPLIED');





  // ─── Permission Matrix Data ───
  const permissions = [
    { action: t('staff.perm.view_stats'), allowed: true },
    { action: t('staff.perm.view_all'), allowed: true },
    { action: t('staff.perm.verify_player'), allowed: true },
    { action: t('staff.perm.view_coach_apps'), allowed: true },
    { action: t('staff.perm.view_registrations'), allowed: true },
    { action: t('staff.perm.update_livestream'), allowed: true },
    { action: t('staff.perm.upload_media'), allowed: true },
    { action: t('staff.perm.create_teams'), allowed: false },
    { action: t('staff.perm.approve_coaches'), allowed: false },
    { action: t('staff.perm.edit_players'), allowed: false },
    { action: t('staff.perm.manage_roles'), allowed: false },
    { action: t('staff.perm.access_settings'), allowed: false },
    { action: t('staff.perm.manage_events'), allowed: false },
    { action: t('staff.perm.delete_resources'), allowed: false },
  ];

  // Surface 401/403 with a localized banner so staff know when their session
  // has expired or their role lost access — previously swallowed into a silent
  // console.warn which left the dashboard looking eerily empty. Non-auth
  // failures collapse to a generic "load failed" key. 401 wins over 403 wins
  // over generic; we don't clobber a stricter message with a looser one.
  const handleLoadFailure = (err: { status?: number; message?: string }, label: string) => {
    console.warn(`Failed to load ${label}:`, err?.message);
    if (err?.status === 401) setErrorKey('staff.error.unauthorized');
    else if (err?.status === 403) {
      setErrorKey(prev => prev === 'staff.error.unauthorized' ? prev : 'staff.error.forbidden');
    } else {
      setErrorKey(prev => prev ?? 'staff.error.load_failed');
    }
  };

  useEffect(() => {
    if (!token) return;
    setErrorKey(null);
    api.staff.getDashboard().then(setStats).catch(err => handleLoadFailure(err, 'staff dashboard'));
    api.staff.getCoachApplications().then(setCoachApps).catch(err => handleLoadFailure(err, 'coach applications'));
    api.staff.getRecentActivity().then(setRecentActivity).catch(err => handleLoadFailure(err, 'recent activity'));
    api.staff.getMyScopes().then(setEventScopes).catch(err => handleLoadFailure(err, 'event scopes'));
  }, [token]);

  useEffect(() => {
    if (!token) return;
    if (tab === 'players' && players.length === 0) {
      api.staff.getPlayers().then(setPlayers).catch(err => handleLoadFailure(err, 'players'));
    }
    if (tab === 'teams' && teams.length === 0) {
      api.staff.getTeams().then(setTeams).catch(err => handleLoadFailure(err, 'teams'));
    }
    if (tab === 'games' && games.length === 0) {
      api.staff.getGames().then(setGames).catch(err => handleLoadFailure(err, 'games'));
    }
  }, [tab, token]);

  const verifyPlayer = async (id: number) => {
    try {
      await api.staff.verifyPlayer(id);
      setPlayers(prev => prev.map(p => p.id === id ? { ...p, isVerified: true } : p));
      showToast(t('staff.player_verified'));
      if (stats) setStats({ ...stats, unverifiedPlayers: Math.max(0, (stats.unverifiedPlayers ?? 1) - 1) });
    } catch { /* silent */ }
  };

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* Header */}
      <div data-tour="staff-header" className="flex items-center justify-between flex-wrap gap-4 bg-zinc-900 border border-zinc-800 p-6 rounded-3xl">
        <div className="flex items-center gap-4">
          <h2 className="text-4xl font-black text-white tracking-tighter italic uppercase">{t('staff.console')}</h2>
          <span className="px-3 py-1 bg-cyan-500/10 text-cyan-400 rounded-full text-[10px] font-black uppercase tracking-widest border border-cyan-500/20 inline-flex items-center gap-1">
            <Shield className="w-3 h-3" /> {formatRole(user?.role)}
          </span>
        </div>
        <div className="flex items-center gap-3">
          <p className="text-xs text-zinc-500">{t('staff.limited_access')}</p>
          <button onClick={() => setSidebarOpen(true)} className="lg:hidden w-10 h-10 flex items-center justify-center bg-zinc-800 rounded-xl border border-zinc-700 text-zinc-400 hover:text-white">
            <Menu className="w-5 h-5" />
          </button>
        </div>
      </div>

      {/* Auth / load-failure banner — localized via staff.error.* keys. */}
      {errorKey && (
        <AlertBanner
          icon={errorKey === 'staff.error.forbidden' ? Lock : AlertTriangle}
          text={t(errorKey)}
          accentColor={errorKey === 'staff.error.load_failed' ? 'amber' : 'red'}
        />
      )}

      {/* Sidebar + Content */}
      <div className="flex gap-6">
        {/* Mobile overlay */}
        {sidebarOpen && (
          <div className="fixed inset-0 bg-black/60 z-40 lg:hidden" onClick={() => setSidebarOpen(false)} />
        )}

        {/* Sidebar */}
        <aside className={`fixed top-0 left-0 bottom-0 z-50 w-56 bg-zinc-950 border-r border-zinc-800/50 flex flex-col py-4 transition-transform duration-200 lg:sticky lg:top-0 lg:z-auto lg:h-[calc(100vh-73px)] lg:bg-zinc-900 lg:border lg:border-zinc-800 lg:rounded-3xl ${sidebarOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'}`}>
          <button onClick={() => setSidebarOpen(false)} className="lg:hidden absolute top-3 right-3 w-8 h-8 flex items-center justify-center rounded-lg bg-zinc-800 text-zinc-400 hover:text-white">
            <X className="w-4 h-4" />
          </button>
          <nav className="flex-1 overflow-y-auto px-3 space-y-5 mt-2">
            {NAV_GROUPS.map((group, gi) => (
              <div key={gi}>
                {group.label && (
                  <p className="text-[9px] font-black text-zinc-600 uppercase tracking-[0.2em] px-3 mb-2">{group.label}</p>
                )}
                <div className="space-y-0.5">
                  {group.items.map((item) => {
                    const active = tab === item.key;
                    return (
                      <button
                        key={item.key}
                        data-tour={`staff-${item.key}-nav`}
                        onClick={() => { setTab(item.key); setSearch(''); setSidebarOpen(false); }}
                        className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-bold transition-all ${active ? 'bg-cyan-500/10 text-cyan-400 border border-cyan-500/20' : 'text-zinc-500 hover:text-white hover:bg-zinc-800/50 border border-transparent'}`}
                      >
                        <item.icon className="w-4 h-4 shrink-0" />
                        <span className="flex-1 text-left truncate">{item.label}</span>
                      </button>
                    );
                  })}
                </div>
              </div>
            ))}
          </nav>
        </aside>

        {/* Content */}
        <div className="flex-1 min-w-0">

      {/* ═══ OVERVIEW ═══ */}
      {tab === 'overview' && (
        <div className="space-y-6">
          {stats ? (
            <>
              {/* Stats Grid */}
              <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }}
                className="grid grid-cols-2 lg:grid-cols-4 gap-3"
              >
                <MetricCard label={t('admin.total_users')} value={stats.totalUsers} icon={Users} accentColor="blue" onClick={() => setTab('players')} delay={0} />
                <MetricCard label={t('admin.total_teams')} value={stats.totalTeams} icon={Trophy} accentColor="yellow" onClick={() => setTab('teams')} delay={0.05} />
                <MetricCard label={t('admin.total_players')} value={stats.totalPlayers} icon={UserCheck} accentColor="green" onClick={() => setTab('players')} delay={0.1} />
                <MetricCard label={t('admin.games')} value={stats.totalGames} icon={Gamepad2} accentColor="pink" onClick={() => setTab('games')} delay={0.15} />
              </motion.div>

              {/* Attention items */}
              {(stats.unverifiedPlayers > 0 || pendingApps.length > 0) && (
                <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.1 }} className="flex flex-wrap gap-2">
                  {stats.unverifiedPlayers > 0 && (
                    <button
                      onClick={() => setTab('players')}
                      className="flex items-center gap-2.5 px-4 py-2.5 rounded-xl border transition-all hover:scale-[1.02] border-amber-500/20 bg-amber-500/5"
                    >
                      <AlertTriangle className="w-4 h-4 text-amber-400" />
                      <span className="text-white text-sm font-black">{stats.unverifiedPlayers}</span>
                      <span className="text-zinc-400 text-xs">{t('staff.unverified_players')}</span>
                      <ArrowRight className="w-3 h-3 text-zinc-600 ml-1" />
                    </button>
                  )}
                  {pendingApps.length > 0 && (
                    <div className="flex items-center gap-2.5 px-4 py-2.5 rounded-xl border border-cyan-500/20 bg-cyan-500/5">
                      <Clock className="w-4 h-4 text-cyan-400" />
                      <span className="text-white text-sm font-black">{pendingApps.length}</span>
                      <span className="text-zinc-400 text-xs">{t('staff.pending_coach_apps')}</span>
                    </div>
                  )}
                </motion.div>
              )}

              {/* Verification Queue */}
              {stats.unverifiedPlayers > 0 && players.length > 0 && (
                <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.14 }}>
                  <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
                    <div className="flex items-center justify-between mb-4">
                      <div className="flex items-center gap-2">
                        <ShieldCheck className="w-4 h-4 text-amber-400" />
                        <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">{t('staff.unverified_players')}</h4>
                      </div>
                      <button onClick={() => setTab('players')} className="text-[10px] text-yellow-500 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1">{t('common.view_all')} <ArrowRight className="w-3 h-3" /></button>
                    </div>
                    <div className="space-y-0.5">
                      {players.filter((p) => !p.isVerified).slice(0, 5).map((p) => (
                        <div key={p.id} className="flex items-center justify-between py-2.5 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
                          <div className="flex items-center gap-3 min-w-0">
                            <div className="w-8 h-8 rounded-full bg-zinc-800/80 flex items-center justify-center shrink-0 text-[10px] font-black text-zinc-500 border border-zinc-700/50">
                              {(p.firstName || '?')[0].toUpperCase()}
                            </div>
                            <div className="min-w-0">
                              <p className="text-xs text-white font-bold truncate">{p.firstName} {p.lastName}</p>
                              <p className="text-[10px] text-zinc-600 truncate">{p.teamName || 'No team'}{p.position ? ` · ${p.position}` : ''}</p>
                            </div>
                          </div>
                          <button
                            onClick={(e) => { e.stopPropagation(); verifyPlayer(p.id); }}
                            className="px-3 py-1.5 bg-cyan-500/10 border border-cyan-500/30 text-cyan-400 rounded-lg text-[9px] font-bold uppercase hover:bg-cyan-500/20 transition-all"
                          >
                            {t('common.verify')}
                          </button>
                        </div>
                      ))}
                    </div>
                  </div>
                </motion.div>
              )}
            </>
          ) : (
            <div className="flex items-center justify-center py-20">
              <div className="w-8 h-8 border-2 border-cyan-500/20 border-t-cyan-500 rounded-full animate-spin" />
            </div>
          )}

          {/* Two-column: Recent Activity + Coach Apps */}
          <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.18 }}
            className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            {/* Recent Activity */}
            <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
              <div className="flex items-center gap-2 mb-4">
                <UserCheck className="w-4 h-4 text-green-400" />
                <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">{t('staff.recent_registrations')}</h4>
              </div>
              {recentActivity.length === 0 ? (
                <p className="text-zinc-600 text-xs text-center py-8">{t('staff.no_recent')}</p>
              ) : (
                <div className="space-y-0.5">
                  {recentActivity.slice(0, 6).map((item: { name?: string; email?: string; role?: string; createdAt?: string }, i: number) => (
                    <div key={i} className="flex items-center justify-between py-2.5 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
                      <div className="flex items-center gap-3 min-w-0">
                        <div className="w-8 h-8 rounded-full bg-zinc-800/80 flex items-center justify-center shrink-0 text-[10px] font-black text-zinc-500 border border-zinc-700/50">
                          {(item.name || '?')[0].toUpperCase()}
                        </div>
                        <div className="min-w-0">
                          <p className="text-xs text-white font-bold truncate">{item.name}</p>
                          <p className="text-[10px] text-zinc-600 truncate">{item.email}</p>
                        </div>
                      </div>
                      <div className="flex items-center gap-2 shrink-0">
                        <span className={`px-1.5 py-0.5 rounded text-[8px] font-black uppercase ${roleColor(item.role || '')}`}>{item.role}</span>
                        <span className="text-[9px] text-zinc-700">{timeAgo(item.createdAt)}</span>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* Coach Applications */}
            <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
              <div className="flex items-center gap-2 mb-4">
                <Clipboard className="w-4 h-4 text-cyan-400" />
                <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">{t('staff.coach_applications')}</h4>
              </div>
              {coachApps.length === 0 ? (
                <p className="text-zinc-600 text-xs text-center py-8">{t('staff.no_applications')}</p>
              ) : (
                <div className="space-y-0.5">
                  {coachApps.slice(0, 6).map((app: { id: number; fullName?: string; email?: string; teamName?: string; status?: string; createdAt?: string }) => (
                    <div key={app.id} className="flex items-center justify-between py-2.5 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
                      <div className="flex items-center gap-3 min-w-0">
                        <div className="w-8 h-8 rounded-full bg-zinc-800/80 flex items-center justify-center shrink-0 text-[10px] font-black text-cyan-500/60 border border-cyan-500/20">
                          {(app.fullName || app.email || '?')[0].toUpperCase()}
                        </div>
                        <div className="min-w-0">
                          <p className="text-xs text-white font-bold truncate">{app.fullName}</p>
                          <p className="text-[10px] text-zinc-600 truncate">{app.email}{app.teamName ? ` · ${app.teamName}` : ''}</p>
                        </div>
                      </div>
                      <div className="flex items-center gap-2 shrink-0">
                        <span className={`px-1.5 py-0.5 rounded text-[8px] font-black uppercase ${app.status === 'APPLIED' ? 'bg-amber-500/10 text-amber-400' : app.status === 'APPROVED' ? 'bg-green-500/10 text-green-400' : 'bg-red-500/10 text-red-400'}`}>
                          {app.status}
                        </span>
                        <span className="text-[9px] text-zinc-700">{timeAgo(app.createdAt)}</span>
                      </div>
                    </div>
                  ))}
                </div>
              )}
              <p className="text-[9px] text-zinc-600 mt-3">{t('staff.approval_admin')}</p>
            </div>
          </motion.div>

          {/* Per-event scopes — V84 grants, rendered even when empty so staff
              know the mechanism exists. ADMIN role bypasses the DB check
              server-side, so admins see "empty" here unless explicitly granted. */}
          <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.20 }}>
            <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
              <div className="flex items-center gap-2 mb-4">
                <Shield className="w-4 h-4 text-cyan-400" />
                <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">{t('staff.my_event_scopes')}</h4>
              </div>
              {eventScopes.length === 0 ? (
                <p className="text-zinc-600 text-xs text-center py-6">{t('staff.no_event_scopes')}</p>
              ) : (
                <div className="space-y-2">
                  {eventScopes.map((evt) => (
                    <div key={evt.eventId} className="flex items-center justify-between py-2 px-3 rounded-lg bg-zinc-800/30 gap-3">
                      <p className="text-xs text-white font-bold truncate">{evt.eventName}</p>
                      <div className="flex flex-wrap gap-1.5 justify-end">
                        {evt.scopes.map((s) => (
                          <span key={s} className="px-2 py-0.5 rounded text-[9px] font-black uppercase bg-cyan-500/10 text-cyan-400 border border-cyan-500/20">
                            {t(`staff.scope.${s}`)}
                          </span>
                        ))}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </motion.div>

          {/* Access Level — compact two-column instead of full permission matrix */}
          <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.22 }}>
            <div data-tour="staff-permissions" className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
              <div className="flex items-center gap-2 mb-4">
                <ShieldCheck className="w-4 h-4 text-cyan-400" />
                <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">{t('staff.permission_model')}</h4>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-1">
                {permissions.map((p, i) => (
                  <div key={i} className="flex items-center gap-2.5 py-1.5 px-3 rounded-lg hover:bg-zinc-800/30 transition-colors">
                    {p.allowed ? (
                      <CheckCircle className="w-3.5 h-3.5 text-green-400 shrink-0" />
                    ) : (
                      <Lock className="w-3.5 h-3.5 text-zinc-600 shrink-0" />
                    )}
                    <span className={`text-xs ${p.allowed ? 'text-zinc-300' : 'text-zinc-600'}`}>{p.action}</span>
                  </div>
                ))}
              </div>
            </div>
          </motion.div>
        </div>
      )}

      {/* ═══ PLAYERS ═══ */}
      {tab === 'players' && (
        <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 space-y-5">
          <div className="flex items-center justify-between flex-wrap gap-3">
            <h3 className="text-sm font-black text-white uppercase tracking-widest">{t('staff.all_players')}</h3>
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-zinc-500 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                value={search} onChange={e => setSearch(e.target.value)}
                placeholder={t('staff.search_players')}
                className="bg-zinc-800 border border-zinc-700 rounded-xl pl-9 pr-4 py-2 text-xs text-white focus:border-cyan-500/50 focus:outline-none w-60"
              />
            </div>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-xs">
              <thead>
                <tr className="border-b border-zinc-800 text-zinc-500 uppercase tracking-widest">
                  <th className="text-left py-3 px-2 font-bold">{t('common.name')}</th>
                  <th className="text-left py-3 px-2 font-bold">{t('staff.team')}</th>
                  <th className="text-left py-3 px-2 font-bold">{t('staff.col_division')}</th>
                  <th className="text-left py-3 px-2 font-bold">{t('player.position')}</th>
                  <th className="text-left py-3 px-2 font-bold">#</th>
                  <th className="text-left py-3 px-2 font-bold">{t('common.verified')}</th>
                  <th className="text-right py-3 px-2 font-bold">{t('staff.action')}</th>
                </tr>
              </thead>
              <tbody>
                {filteredPlayers.map((p: Player) => (
                  <tr key={p.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                    <td className="py-3 px-2 text-white font-medium">{p.firstName} {p.lastName}</td>
                    <td className="py-3 px-2 text-zinc-400">{p.teamName || '—'}</td>
                    <td className="py-3 px-2 text-zinc-400">{p.divisionName || p.division || '—'}</td>
                    <td className="py-3 px-2 text-zinc-400">{p.position || '—'}</td>
                    <td className="py-3 px-2 text-zinc-400">{p.number || '—'}</td>
                    <td className="py-3 px-2">
                      <span className={`px-2 py-0.5 rounded text-[9px] font-black uppercase ${p.isVerified ? 'bg-green-500/10 text-green-400' : 'bg-amber-500/10 text-amber-400'}`}>
                        {p.isVerified ? t('common.yes') : t('common.no')}
                      </span>
                    </td>
                    <td className="py-3 px-2 text-right">
                      {!p.isVerified && (
                        <button
                          onClick={() => verifyPlayer(p.id)}
                          className="px-3 py-1 bg-cyan-500/10 border border-cyan-500/30 text-cyan-400 rounded-lg text-[9px] font-bold uppercase hover:bg-cyan-500/20 transition-all"
                        >
                          {t('common.verify')}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
                {filteredPlayers.length === 0 && (
                  <tr><td colSpan={7} className="py-8 text-center text-zinc-600">{t('staff.no_players')}</td></tr>
                )}
              </tbody>
            </table>
          </div>
          <p className="text-[10px] text-zinc-600">{filteredPlayers.length} player{filteredPlayers.length !== 1 ? 's' : ''}</p>
        </div>
      )}

      {/* ═══ TEAMS ═══ */}
      {tab === 'teams' && (
        <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 space-y-5">
          <div className="flex items-center justify-between flex-wrap gap-3">
            <h3 className="text-sm font-black text-white uppercase tracking-widest">{t('staff.all_teams')}</h3>
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-zinc-500 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                value={search} onChange={e => setSearch(e.target.value)}
                placeholder={t('staff.search_teams')}
                className="bg-zinc-800 border border-zinc-700 rounded-xl pl-9 pr-4 py-2 text-xs text-white focus:border-cyan-500/50 focus:outline-none w-60"
              />
            </div>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {filteredTeams.map((tm: Team) => (
              <div key={tm.id} className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-4 space-y-3">
                <div className="flex items-center gap-3">
                  {tm.logoUrl ? (
                    <img src={tm.logoUrl} alt={tm.name} className="w-10 h-10 rounded-xl object-cover" />
                  ) : (
                    <div className="w-10 h-10 rounded-xl bg-zinc-700 flex items-center justify-center">
                      <Trophy className="w-5 h-5 text-zinc-500" />
                    </div>
                  )}
                  <div>
                    <p className="text-sm font-bold text-white">{tm.name}</p>
                    {tm.abbreviation && <p className="text-[10px] text-zinc-500 font-mono">{tm.abbreviation}</p>}
                  </div>
                </div>
                <div className="flex items-center gap-3 text-[10px] text-zinc-500">
                  <span>{tm.division || t('staff.no_division')}</span>
                  <span className="text-zinc-700">•</span>
                  <span>{tm.playerCount} {t('staff.players').toLowerCase()}</span>
                  <span className="text-zinc-700">•</span>
                  <span className={`px-1.5 py-0.5 rounded font-bold uppercase ${tm.status === 'APPROVED' ? 'bg-green-500/10 text-green-400' : tm.status === 'PENDING' ? 'bg-amber-500/10 text-amber-400' : 'bg-zinc-700 text-zinc-400'}`}>
                    {tm.status || t('common.active')}
                  </span>
                </div>
              </div>
            ))}
            {filteredTeams.length === 0 && (
              <p className="text-zinc-600 text-xs col-span-full text-center py-8">{t('staff.no_teams')}</p>
            )}
          </div>
        </div>
      )}

      {/* ═══ GAMES ═══ */}
      {tab === 'games' && (
        <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 space-y-5">
          <h3 className="text-sm font-black text-white uppercase tracking-widest">{t('staff.all_games')}</h3>
          <div className="overflow-x-auto">
            <table className="w-full text-xs">
              <thead>
                <tr className="border-b border-zinc-800 text-zinc-500 uppercase tracking-widest">
                  <th className="text-left py-3 px-2 font-bold">{t('staff.home')}</th>
                  <th className="text-center py-3 px-2 font-bold">{t('staff.score')}</th>
                  <th className="text-left py-3 px-2 font-bold">{t('staff.away')}</th>
                  <th className="text-left py-3 px-2 font-bold">{t('common.status')}</th>
                  <th className="text-left py-3 px-2 font-bold">{t('staff.date')}</th>
                </tr>
              </thead>
              <tbody>
                {games.map((g: Game) => (
                  <tr key={g.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                    <td className="py-3 px-2 text-white font-medium">{g.homeTeam || '—'}</td>
                    <td className="py-3 px-2 text-center text-white font-black">{g.homeScore ?? 0} - {g.awayScore ?? 0}</td>
                    <td className="py-3 px-2 text-white font-medium">{g.awayTeam || '—'}</td>
                    <td className="py-3 px-2">
                      <span className={`px-2 py-0.5 rounded text-[9px] font-black uppercase ${g.status === 'FINAL' ? 'bg-green-500/10 text-green-400' : g.status === 'LIVE' ? 'bg-red-500/10 text-red-400' : 'bg-zinc-700 text-zinc-400'}`}>
                        {g.status || 'Scheduled'}
                      </span>
                    </td>
                    <td className="py-3 px-2 text-zinc-400">{g.gameDate ? new Date(g.gameDate).toLocaleDateString() : '—'}</td>
                  </tr>
                ))}
                {games.length === 0 && (
                  <tr><td colSpan={5} className="py-8 text-center text-zinc-600">{t('staff.no_games')}</td></tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      )
      }

      {/* ═══ SETTINGS ═══ */}
      {tab === 'settings' && (
        <div className="space-y-6">
          <SecuritySettings />
        </div>
      )}
        </div>
      </div>
    </div>
  );
}
