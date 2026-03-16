import React, { useState, useEffect } from 'react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API } from '../../lib/api';
import { timeAgo } from '../../lib/timeAgo';
import { formatRole } from '../../lib/utils';
import {
  LayoutDashboard, Users, Trophy, UserCheck, Gamepad2, Shield, ShieldCheck,
  AlertTriangle, Search, Eye, TrendingUp, Activity, CheckCircle, XCircle,
  Clock, Clipboard, Lock, Menu, X, Settings
} from 'lucide-react';
import SecuritySettings from '../shared/SecuritySettings';

type StaffTab = 'overview' | 'players' | 'teams' | 'games' | 'settings';

/* ─── Stat Card ─── */
function StatCard({ label, value, icon: Icon, color, onClick }: {
  label: string; value: number | string; icon: any; color: string; onClick?: () => void;
}) {
  return (
    <button
      onClick={onClick}
      className={`bg-zinc-900 border border-zinc-800 rounded-2xl p-5 text-left transition-all ${onClick ? 'hover:border-zinc-700 cursor-pointer' : 'cursor-default'}`}
    >
      <div className="flex items-center justify-between mb-3">
        <div className="w-10 h-10 rounded-xl flex items-center justify-center bg-zinc-800/80">
          <Icon className={`w-5 h-5 ${color}`} />
        </div>
      </div>
      <p className="text-3xl font-black text-white tracking-tight">{value ?? 0}</p>
      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{label}</p>
    </button>
  );
}

export default function StaffDashboard() {
  const { user, token } = useAuth();
  const { t } = useLanguage();
  const [tab, setTab] = useState<StaffTab>('overview');
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [stats, setStats] = useState<any>(null);
  const [players, setPlayers] = useState<any[]>([]);
  const [teams, setTeams] = useState<any[]>([]);
  const [games, setGames] = useState<any[]>([]);
  const [coachApps, setCoachApps] = useState<any[]>([]);
  const [recentActivity, setRecentActivity] = useState<any[]>([]);
  const [search, setSearch] = useState('');
  const [toast, setToast] = useState('');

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
      label: 'Account',
      items: [
        { key: 'settings' as StaffTab, label: 'Settings', icon: Settings },
      ],
    },
  ];

  const filteredPlayers = players.filter(p =>
    !search || `${p.firstName} ${p.lastName} ${p.email} ${p.team || ''}`.toLowerCase().includes(search.toLowerCase())
  );
  const filteredTeams = teams.filter(tm =>
    !search || `${tm.name} ${tm.abbreviation || ''} ${tm.division || ''}`.toLowerCase().includes(search.toLowerCase())
  );

  const pendingApps = coachApps.filter(a => a.status === 'APPLIED');



  const roleColor = (role: string) => {
    switch (role) {
      case 'ADMIN': return 'text-red-400 bg-red-500/10';
      case 'COACH': return 'text-yellow-500 bg-yellow-500/10';
      case 'PLAYER': return 'text-green-400 bg-green-500/10';
      case 'STAFF': return 'text-cyan-400 bg-cyan-500/10';
      default: return 'text-zinc-400 bg-zinc-500/10';
    }
  };

  // ─── Permission Matrix Data ───
  const permissions = [
    { action: 'View platform statistics', allowed: true },
    { action: 'View all players, teams, games', allowed: true },
    { action: 'Verify player identity', allowed: true },
    { action: 'View coach applications', allowed: true },
    { action: 'View recent registrations', allowed: true },
    { action: 'Update livestream URLs & scores', allowed: true },
    { action: 'Upload media (photos/videos)', allowed: true },
    { action: 'Create or delete teams', allowed: false },
    { action: 'Approve/reject coach applications', allowed: false },
    { action: 'Edit or delete players', allowed: false },
    { action: 'Manage user roles', allowed: false },
    { action: 'Access platform settings', allowed: false },
    { action: 'Manage events or payments', allowed: false },
    { action: 'Delete any resource', allowed: false },
  ];

  const headers = { Authorization: `Bearer ${token}` };

  useEffect(() => {
    if (!token) return;
    fetch(`${API}/staff/dashboard`, { headers }).then(r => r.ok ? r.json() : null).then(setStats).catch(() => {});
    fetch(`${API}/staff/coach-applications`, { headers }).then(r => r.ok ? r.json() : []).then(setCoachApps).catch(() => {});
    fetch(`${API}/staff/recent-activity`, { headers }).then(r => r.ok ? r.json() : []).then(setRecentActivity).catch(() => {});
  }, [token]);

  useEffect(() => {
    if (!token) return;
    if (tab === 'players' && players.length === 0) {
      fetch(`${API}/staff/players`, { headers }).then(r => r.ok ? r.json() : []).then(setPlayers).catch(() => {});
    }
    if (tab === 'teams' && teams.length === 0) {
      fetch(`${API}/staff/teams`, { headers }).then(r => r.ok ? r.json() : []).then(setTeams).catch(() => {});
    }
    if (tab === 'games' && games.length === 0) {
      fetch(`${API}/staff/games`, { headers }).then(r => r.ok ? r.json() : []).then(setGames).catch(() => {});
    }
  }, [tab, token]);

  const verifyPlayer = async (id: number) => {
    const res = await fetch(`${API}/staff/players/${id}/verify`, { method: 'PUT', headers });
    if (res.ok) {
      setPlayers(prev => prev.map(p => p.id === id ? { ...p, isVerified: true } : p));
      setToast(t('staff.player_verified'));
      if (stats) setStats({ ...stats, unverifiedPlayers: Math.max(0, (stats.unverifiedPlayers ?? 1) - 1) });
      setTimeout(() => setToast(''), 3000);
    }
  };

  return (
    <div className="space-y-6">
      {/* Toast */}
      {toast && (
        <div className="fixed top-6 right-6 z-50 px-4 py-3 bg-green-500/10 border border-green-500/30 rounded-xl text-sm text-green-400 font-bold flex items-center gap-2 animate-pulse">
          <CheckCircle className="w-4 h-4" /> {toast}
        </div>
      )}

      {/* Header */}
      <div className="flex items-center justify-between flex-wrap gap-4 bg-zinc-900 border border-zinc-800 p-6 rounded-3xl">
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
        <div className="space-y-8">
          {stats ? (
            <>
              {/* Stats */}
              <div>
                <div className="flex items-center gap-2 mb-4">
                  <TrendingUp className="w-4 h-4 text-cyan-400" />
                  <h3 className="text-sm font-black text-white uppercase tracking-widest">{t('admin.platform_overview')}</h3>
                </div>
                <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
                  <StatCard label={t('admin.total_users')} value={stats.totalUsers} icon={Users} color="text-blue-400" onClick={() => setTab('players')} />
                  <StatCard label={t('admin.total_teams')} value={stats.totalTeams} icon={Trophy} color="text-yellow-500" onClick={() => setTab('teams')} />
                  <StatCard label={t('admin.total_players')} value={stats.totalPlayers} icon={UserCheck} color="text-green-400" onClick={() => setTab('players')} />
                  <StatCard label={t('admin.games')} value={stats.totalGames} icon={Gamepad2} color="text-pink-400" onClick={() => setTab('games')} />
                </div>
              </div>

              {/* Attention */}
              <div>
                <div className="flex items-center gap-2 mb-4">
                  <Activity className="w-4 h-4 text-orange-400" />
                  <h3 className="text-sm font-black text-white uppercase tracking-widest">{t('admin.needs_attention')}</h3>
                </div>
                <div className="grid grid-cols-2 lg:grid-cols-3 gap-4">
                  <StatCard label={t('staff.unverified_players')} value={stats.unverifiedPlayers ?? 0} icon={AlertTriangle} color="text-amber-400" onClick={() => setTab('players')} />
                  <StatCard label={t('staff.pending_coach_apps')} value={pendingApps.length} icon={Clock} color="text-cyan-400" />
                </div>
              </div>
            </>
          ) : (
            <div className="flex items-center justify-center py-20">
              <div className="animate-pulse text-zinc-600 text-sm">Loading dashboard…</div>
            </div>
          )}

          {/* Two-column: Recent Activity + Coach Apps */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            {/* Recent Activity */}
            <div className="bg-zinc-900 border border-zinc-800 rounded-2xl p-5">
              <h4 className="text-xs font-black text-white uppercase tracking-widest flex items-center gap-2 mb-4">
                <UserCheck className="w-3.5 h-3.5 text-green-400" /> {t('staff.recent_registrations')}
              </h4>
              {recentActivity.length === 0 ? (
                <p className="text-zinc-600 text-xs text-center py-6">{t('staff.no_recent')}</p>
              ) : (
                <div className="space-y-2">
                  {recentActivity.slice(0, 8).map((item: any, i: number) => (
                    <div key={i} className="flex items-center justify-between py-2 border-b border-zinc-800/50 last:border-b-0">
                      <div className="min-w-0">
                        <p className="text-xs text-white font-bold truncate">{item.name}</p>
                        <p className="text-[9px] text-zinc-500 truncate">{item.email}</p>
                      </div>
                      <div className="flex items-center gap-2 shrink-0">
                        <span className={`px-1.5 py-0.5 rounded text-[8px] font-black uppercase ${roleColor(item.role)}`}>{item.role}</span>
                        <span className="text-[9px] text-zinc-600">{timeAgo(item.createdAt)}</span>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* Coach Applications */}
            <div className="bg-zinc-900 border border-zinc-800 rounded-2xl p-5">
              <h4 className="text-xs font-black text-white uppercase tracking-widest flex items-center gap-2 mb-4">
                <Clipboard className="w-3.5 h-3.5 text-cyan-400" /> {t('staff.coach_applications')}
              </h4>
              {coachApps.length === 0 ? (
                <p className="text-zinc-600 text-xs text-center py-6">{t('staff.no_applications')}</p>
              ) : (
                <div className="space-y-2">
                  {coachApps.slice(0, 8).map((app: any) => (
                    <div key={app.id} className="flex items-center justify-between py-2 border-b border-zinc-800/50 last:border-b-0">
                      <div className="min-w-0">
                        <p className="text-xs text-white font-bold truncate">{app.fullName}</p>
                        <p className="text-[9px] text-zinc-500 truncate">{app.email}{app.teamName ? ` • ${app.teamName}` : ''}</p>
                      </div>
                      <div className="flex items-center gap-2 shrink-0">
                        <span className={`px-1.5 py-0.5 rounded text-[8px] font-black uppercase ${app.status === 'APPLIED' ? 'bg-amber-500/10 text-amber-400' : app.status === 'APPROVED' ? 'bg-green-500/10 text-green-400' : 'bg-red-500/10 text-red-400'}`}>
                          {app.status}
                        </span>
                        <span className="text-[9px] text-zinc-600">{timeAgo(app.createdAt)}</span>
                      </div>
                    </div>
                  ))}
                </div>
              )}
              <p className="text-[9px] text-zinc-600 mt-3">{t('staff.approval_admin')}</p>
            </div>
          </div>

          {/* Permission Matrix */}
          <div className="bg-zinc-900 border border-zinc-800 rounded-2xl p-5">
            <div className="flex items-center gap-2 mb-4">
              <ShieldCheck className="w-4 h-4 text-cyan-400" />
              <h4 className="text-xs font-black text-white uppercase tracking-widest">{t('staff.permission_model')}</h4>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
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
                  <th className="text-left py-3 px-2 font-bold">Division</th>
                  <th className="text-left py-3 px-2 font-bold">{t('player.position')}</th>
                  <th className="text-left py-3 px-2 font-bold">#</th>
                  <th className="text-left py-3 px-2 font-bold">{t('common.verified')}</th>
                  <th className="text-right py-3 px-2 font-bold">{t('staff.action')}</th>
                </tr>
              </thead>
              <tbody>
                {filteredPlayers.map((p: any) => (
                  <tr key={p.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                    <td className="py-3 px-2 text-white font-medium">{p.firstName} {p.lastName}</td>
                    <td className="py-3 px-2 text-zinc-400">{p.team || '—'}</td>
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
            {filteredTeams.map((tm: any) => (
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
                {games.map((g: any) => (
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
