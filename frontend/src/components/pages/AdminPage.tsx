import React, { useState, useEffect } from 'react';
import { cn, formatRole, roleColor } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import type { Player, TeamStandings, Game } from '../../types';
import TeamManagement from '../admin/TeamManagement';
import PlayerManagement from '../admin/PlayerManagement';
import GameManagement from '../admin/GameManagement';
import AdminCoachView from '../admin/AdminCoachView';
import UsersManagement from '../admin/UsersManagement';
import RevenuePanel from '../admin/RevenuePanel';
import EventManagement from '../admin/EventManagement';
import AdminSettings from '../admin/AdminSettings';
import {
  Shield, ShieldAlert, Users, Trophy, UserCheck, Clock, Zap,
  ClipboardList, DollarSign, Calendar, Gamepad2, AlertTriangle, Settings,
  LayoutDashboard, TrendingUp, ArrowRight, Activity,
  ChevronDown, ChevronLeft, ChevronRight, Menu, X
} from 'lucide-react';
import { motion } from 'motion/react';
import { API_URL as API } from '../../lib/api';
import { timeAgo } from '../../lib/timeAgo';
import { AreaChart, Area, ResponsiveContainer, Tooltip, XAxis } from 'recharts';

type SubTab = 'overview' | 'teams' | 'players' | 'games' | 'events' | 'revenue' | 'users' | 'settings';

interface AdminPageProps {
  adminSubTab: string;
  setAdminSubTab: (tab: SubTab) => void;
  players: Player[];
  teams: TeamStandings[];
  games: Game[];
  onUpdate: () => void;
}

interface DashStats {
  total_users?: number;
  totalUsers?: number;
  total_teams?: number;
  totalTeams?: number;
  total_players?: number;
  totalPlayers?: number;
  total_events?: number;
  totalEvents?: number;
  pending_teams?: number;
  pendingTeams?: number;
  pending_coach_apps?: number;
  pendingCoachApps?: number;
  unverified_players?: number;
  unverifiedPlayers?: number;
  free_agents?: number;
  freeAgents?: number;
  active_games?: number;
  activeGames?: number;
}

interface ActivityItem {
  name: string;
  email: string;
  role: string;
  createdAt: string;
}

interface CoachApp {
  id: number;
  fullName?: string;
  firstName?: string;
  lastName?: string;
  email: string;
  phone?: string;
  teamName?: string;
  city?: string;
  status: string;
  createdAt?: string;
}

// ── Sidebar nav groups ──
interface NavGroup {
  label: string;
  items: { key: SubTab; label: string; icon: React.ElementType; badge?: number }[];
}

function buildNavGroups(t: (key: string) => string, dashStats: DashStats | null): NavGroup[] {
  const pendingApps = dashStats?.pending_coach_apps ?? dashStats?.pendingCoachApps ?? 0;
  const pendingTeams = dashStats?.pending_teams ?? dashStats?.pendingTeams ?? 0;

  return [
    {
      label: '',
      items: [
        { key: 'overview', label: t('admin.overview'), icon: LayoutDashboard },
      ],
    },
    {
      label: t('admin.operations') || 'Operations',
      items: [
        { key: 'teams', label: t('admin.teams'), icon: Trophy, badge: pendingTeams + pendingApps },
        { key: 'players', label: t('admin.players'), icon: UserCheck },
        { key: 'games', label: t('admin.games'), icon: Gamepad2 },
        { key: 'events', label: t('admin.events'), icon: Calendar },
      ],
    },
    {
      label: 'Platform',
      items: [
        { key: 'revenue', label: t('admin.revenue'), icon: DollarSign },
        { key: 'users', label: t('admin.users'), icon: Users },
        { key: 'settings', label: t('admin.settings'), icon: Settings },
      ],
    },
  ];
}

// ── Sidebar ──
function Sidebar({ groups, currentTab, onNavigate, collapsed, onCollapse, desktopCollapsed, onDesktopCollapse }: {
  groups: NavGroup[];
  currentTab: SubTab;
  onNavigate: (tab: SubTab) => void;
  collapsed: boolean;
  onCollapse: (v: boolean) => void;
  desktopCollapsed: boolean;
  onDesktopCollapse: (v: boolean) => void;
}) {
  return (
    <>
      {/* Mobile overlay */}
      {!collapsed && (
        <div className="fixed inset-0 bg-black/60 z-40 lg:hidden" onClick={() => onCollapse(true)} />
      )}

      <aside className={cn(
        "fixed top-0 left-0 bottom-0 z-50 bg-zinc-950 border-r border-zinc-800/50 flex flex-col py-4 transition-all duration-200",
        "lg:sticky lg:top-0 lg:z-auto lg:h-[calc(100vh-73px)]",
        desktopCollapsed ? "lg:w-16" : "lg:w-56",
        "w-56",
        collapsed ? "-translate-x-full lg:translate-x-0" : "translate-x-0"
      )}>
        {/* Close button — mobile only */}
        <button onClick={() => onCollapse(true)} className="lg:hidden absolute top-3 right-3 w-8 h-8 flex items-center justify-center rounded-lg bg-zinc-800 text-zinc-400 hover:text-white">
          <X className="w-4 h-4" />
        </button>

        {/* Nav groups */}
        <nav className="flex-1 overflow-y-auto px-3 space-y-5 mt-2">
          {groups.map((group, gi) => (
            <div key={gi}>
              {group.label && !desktopCollapsed && (
                <p className="text-[9px] font-black text-zinc-600 uppercase tracking-[0.2em] px-3 mb-2 hidden lg:block">{group.label}</p>
              )}
              {group.label && (
                <p className="text-[9px] font-black text-zinc-600 uppercase tracking-[0.2em] px-3 mb-2 lg:hidden">{group.label}</p>
              )}
              <div className="space-y-0.5">
                {group.items.map((item) => {
                  const active = currentTab === item.key;
                  return (
                    <button
                      key={item.key}
                      data-tour={`admin-${item.key}-nav`}
                      onClick={() => { onNavigate(item.key); onCollapse(true); }}
                      title={desktopCollapsed ? item.label : undefined}
                      className={cn(
                        "w-full flex items-center gap-2.5 px-3 py-2 rounded-none text-xs font-bold transition-all",
                        desktopCollapsed && "lg:justify-center lg:px-0 lg:py-2.5",
                        active
                          ? "border-l-2 border-l-yellow-500 bg-zinc-800/70 text-white"
                          : "text-zinc-500 hover:text-white hover:bg-zinc-800/50 border-l-2 border-l-transparent"
                      )}
                    >
                      <item.icon className={cn("w-4 h-4 shrink-0", active && "text-yellow-500")} />
                      {/* Always show label on mobile, conditionally on desktop */}
                      <span className={cn("flex-1 text-left truncate", desktopCollapsed && "lg:hidden")}>{item.label}</span>
                      {item.badge !== undefined && item.badge > 0 && (
                        <span className={cn(
                          "px-1.5 py-0.5 bg-red-500/20 text-red-400 text-[8px] font-black rounded-full min-w-[18px] text-center",
                          desktopCollapsed && "lg:absolute lg:top-0.5 lg:right-0.5 lg:min-w-[14px] lg:px-1 lg:py-0"
                        )}>
                          {item.badge}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            </div>
          ))}
        </nav>

        {/* Desktop collapse toggle — hidden on mobile */}
        <div className="hidden lg:flex px-3 pt-2 border-t border-zinc-800/50">
          <button
            onClick={() => onDesktopCollapse(!desktopCollapsed)}
            className={cn(
              "w-full flex items-center gap-2 px-3 py-2 rounded-lg text-xs font-bold text-zinc-500 hover:text-white hover:bg-zinc-800/50 transition-all",
              desktopCollapsed && "justify-center px-0"
            )}
          >
            {desktopCollapsed ? <ChevronRight className="w-4 h-4 shrink-0" /> : <ChevronLeft className="w-4 h-4 shrink-0" />}
            {!desktopCollapsed && <span>Collapse</span>}
          </button>
        </div>
      </aside>
    </>
  );
}

// ── Health Bar (local to Admin) ──
function HealthBar({ label, value }: { label: string; value: number }) {
  const clamped = Math.max(0, Math.min(100, value));
  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between">
        <span className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{label}</span>
        <span className={cn("text-xs font-black", clamped >= 80 ? 'text-green-400' : clamped >= 50 ? 'text-yellow-500' : 'text-amber-400')}>{clamped}%</span>
      </div>
      <div className="h-2 bg-zinc-800 rounded-full overflow-hidden">
        <motion.div
          initial={{ width: 0 }}
          animate={{ width: `${clamped}%` }}
          transition={{ duration: 0.8, ease: [0.25, 0.46, 0.45, 0.94] }}
          className={cn("h-full rounded-full", clamped >= 80 ? 'bg-green-500' : clamped >= 50 ? 'bg-yellow-500' : 'bg-amber-500')}
        />
      </div>
    </div>
  );
}

// ── Overview Dashboard ──
function OverviewDashboard({ dashStats, onNavigate, t, onExpandApp }: { dashStats: DashStats | null; onNavigate: (tab: SubTab) => void; t: (key: string) => string; onExpandApp: (id: number) => void }) {
  const { token } = useAuth();
  const [recentActivity, setRecentActivity] = useState<ActivityItem[]>([]);
  const [pendingApps, setPendingApps] = useState<CoachApp[]>([]);

  useEffect(() => {
    if (!token) return;
    fetch(`${API}/admin/recent-activity`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : []).then(setRecentActivity).catch(() => {});
    fetch(`${API}/admin/coach-applications`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : [])
      .then((apps: CoachApp[]) => setPendingApps((apps || []).filter(a => a.status === 'APPLIED').slice(0, 5)))
      .catch(() => {});
  }, [token]);

  if (!dashStats) {
    return (
      <div className="flex items-center justify-center py-20">
        <div className="w-8 h-8 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  const totalUsers = dashStats.total_users ?? dashStats.totalUsers ?? 0;
  const totalTeams = dashStats.total_teams ?? dashStats.totalTeams ?? 0;
  const totalPlayers = dashStats.total_players ?? dashStats.totalPlayers ?? 0;
  const totalEvents = dashStats.total_events ?? dashStats.totalEvents ?? 0;
  const pendingTeams = dashStats.pending_teams ?? dashStats.pendingTeams ?? 0;
  const pendingCoachApps = dashStats.pending_coach_apps ?? dashStats.pendingCoachApps ?? 0;
  const unverified = dashStats.unverified_players ?? dashStats.unverifiedPlayers ?? 0;
  const freeAgents = dashStats.free_agents ?? dashStats.freeAgents ?? 0;
  const activeGames = dashStats.active_games ?? dashStats.activeGames ?? 0;

  // Items that need action
  const actionItems = [
    { label: t('admin.pending_teams'), value: pendingTeams, icon: Clock, color: 'text-orange-400', borderColor: 'border-orange-500/20', bgColor: 'bg-orange-500/5', tab: 'teams' as SubTab },
    { label: t('admin.coach_apps'), value: pendingCoachApps, icon: Shield, color: 'text-cyan-400', borderColor: 'border-cyan-500/20', bgColor: 'bg-cyan-500/5', tab: 'teams' as SubTab },
    { label: t('common.unverified'), value: unverified, icon: AlertTriangle, color: 'text-amber-400', borderColor: 'border-amber-500/20', bgColor: 'bg-amber-500/5', tab: 'players' as SubTab },
    { label: t('admin.free_agents'), value: freeAgents, icon: Users, color: 'text-purple-400', borderColor: 'border-purple-500/20', bgColor: 'bg-purple-500/5', tab: 'players' as SubTab },
  ].filter(i => i.value > 0);

  return (
    <div className="space-y-6">

      {/* Stats Grid — compact, 4-col */}
      <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }}>
        <div data-tour="admin-stats-grid" className="grid grid-cols-2 lg:grid-cols-4 gap-3">
          {[
            { label: t('admin.total_users'), value: totalUsers, icon: Users, color: 'text-blue-400', accent: 'bg-blue-500/8 border-blue-500/15', tab: 'users' as SubTab },
            { label: t('admin.total_teams'), value: totalTeams, icon: Trophy, color: 'text-yellow-500', accent: 'bg-yellow-500/8 border-yellow-500/15', tab: 'teams' as SubTab },
            { label: t('admin.total_players'), value: totalPlayers, icon: UserCheck, color: 'text-green-400', accent: 'bg-green-500/8 border-green-500/15', tab: 'players' as SubTab },
            { label: t('admin.total_events'), value: totalEvents, icon: Calendar, color: 'text-pink-400', accent: 'bg-pink-500/8 border-pink-500/15', tab: 'events' as SubTab },
          ].map(stat => (
            <button
              key={stat.label}
              onClick={() => onNavigate(stat.tab)}
              className={cn(
                "relative rounded-2xl border p-5 text-left group transition-all hover:scale-[1.02]",
                stat.accent
              )}
            >
              <div className="flex items-center justify-between mb-3">
                <stat.icon className={cn("w-5 h-5", stat.color)} />
                <ArrowRight className="w-3.5 h-3.5 text-zinc-700 group-hover:text-zinc-400 transition-colors" />
              </div>
              <p className="text-3xl font-black text-white tracking-tight">{stat.value}</p>
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{stat.label}</p>
            </button>
          ))}
        </div>
      </motion.div>

      {/* Needs Attention — only show if there are items */}
      {actionItems.length > 0 && (
        <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.05 }}>
          <div data-tour="admin-action-items">
            <div className="flex items-center gap-2 mb-3">
              <Activity className="w-3.5 h-3.5 text-orange-400" />
              <h3 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.2em]">{t('admin.needs_attention')}</h3>
            </div>
            <div className="flex flex-wrap gap-2">
              {actionItems.map(item => (
                <button
                  key={item.label}
                  onClick={() => onNavigate(item.tab)}
                  className={cn(
                    "flex items-center gap-2.5 px-4 py-2.5 rounded-xl border transition-all hover:scale-[1.02]",
                    item.borderColor, item.bgColor
                  )}
                >
                  <item.icon className={cn("w-4 h-4", item.color)} />
                  <span className="text-white text-sm font-black">{item.value}</span>
                  <span className="text-zinc-400 text-xs">{item.label}</span>
                  <ArrowRight className="w-3 h-3 text-zinc-600 ml-1" />
                </button>
              ))}
            </div>
          </div>
        </motion.div>
      )}

      {/* Live Games Banner (only if active) */}
      {activeGames > 0 && (
        <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ delay: 0.1 }}>
          <button
            onClick={() => onNavigate('games')}
            className="w-full flex items-center justify-between bg-red-500/5 border border-red-500/20 rounded-2xl px-5 py-4 hover:border-red-500/40 transition-all group"
          >
            <div className="flex items-center gap-3">
              <div className="w-2 h-2 bg-red-500 rounded-full animate-pulse" />
              <Zap className="w-4 h-4 text-red-400" />
              <span className="text-sm font-bold text-white">{activeGames} {t('admin.live_games')}</span>
            </div>
            <ArrowRight className="w-4 h-4 text-zinc-600 group-hover:text-red-400 transition-colors" />
          </button>
        </motion.div>
      )}

      {/* Registration Chart + Health Stats */}
      {recentActivity.length > 0 && (() => {
          const now = new Date();
          const dayMap = new Map<string, number>();
          for (let i = 6; i >= 0; i--) {
            const d = new Date(now);
            d.setDate(d.getDate() - i);
            dayMap.set(d.toLocaleDateString('en-CA', { month: 'short', day: 'numeric' }), 0);
          }
          recentActivity.forEach(item => {
            if (!item.createdAt) return;
            const label = new Date(item.createdAt).toLocaleDateString('en-CA', { month: 'short', day: 'numeric' });
            if (dayMap.has(label)) dayMap.set(label, (dayMap.get(label) || 0) + 1);
          });
          const chartData = Array.from(dayMap.entries()).map(([day, count]) => ({ day, count }));
          const verifyPct = totalPlayers > 0 ? Math.round(((totalPlayers - unverified) / totalPlayers) * 100) : 0;
          const approvalPct = totalTeams > 0 ? Math.round(((totalTeams - pendingTeams) / totalTeams) * 100) : 0;

          return (
            <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.12 }}>
              <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
                <div className="flex items-center gap-2 mb-4">
                  <TrendingUp className="w-4 h-4 text-green-400" />
                  <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">Registration Trend (7 days)</h4>
                </div>
                <div className="h-36">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={chartData} margin={{ top: 5, right: 5, bottom: 0, left: 5 }}>
                      <defs>
                        <linearGradient id="regGradient" x1="0" y1="0" x2="0" y2="1">
                          <stop offset="0%" stopColor="#22c55e" stopOpacity={0.3} />
                          <stop offset="100%" stopColor="#22c55e" stopOpacity={0} />
                        </linearGradient>
                      </defs>
                      <XAxis dataKey="day" tick={{ fontSize: 9, fill: '#52525b' }} axisLine={false} tickLine={false} />
                      <Tooltip />
                      <Area type="monotone" dataKey="count" stroke="#22c55e" strokeWidth={2} fill="url(#regGradient)" name="Registrations" />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
                {/* Compact health stats row */}
                {totalPlayers > 0 && (
                  <div className="flex gap-3 mt-4 pt-4 border-t border-zinc-800/50">
                    <div className="flex items-center gap-2 bg-zinc-800/40 px-3 py-2 rounded-xl flex-1">
                      <div className={cn("w-2 h-2 rounded-full", verifyPct >= 80 ? 'bg-green-400' : verifyPct >= 50 ? 'bg-yellow-500' : 'bg-red-400')} />
                      <span className="text-[10px] text-zinc-500 font-bold uppercase">Verified</span>
                      <span className="text-xs text-white font-black ml-auto">{totalPlayers - unverified}/{totalPlayers}</span>
                    </div>
                    <div className="flex items-center gap-2 bg-zinc-800/40 px-3 py-2 rounded-xl flex-1">
                      <div className={cn("w-2 h-2 rounded-full", approvalPct >= 80 ? 'bg-green-400' : approvalPct >= 50 ? 'bg-yellow-500' : 'bg-red-400')} />
                      <span className="text-[10px] text-zinc-500 font-bold uppercase">Teams Approved</span>
                      <span className="text-xs text-white font-black ml-auto">{totalTeams - pendingTeams}/{totalTeams}</span>
                    </div>
                  </div>
                )}
              </div>
            </motion.div>
          );
        })()}

      {/* Two-column: Recent Activity + Pending Coach Apps */}
      <motion.div
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.16 }}
        className="grid grid-cols-1 lg:grid-cols-2 gap-4"
      >
        {/* Recent Registrations */}
        <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
          <div className="flex items-center justify-between mb-4">
            <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em] flex items-center gap-2">
              <UserCheck className="w-3.5 h-3.5 text-green-400" /> {t('admin.recent_registrations')}
            </h4>
            <button onClick={() => onNavigate('users')} className="text-[10px] text-yellow-500 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1">{t('common.view_all')} <ArrowRight className="w-3 h-3" /></button>
          </div>
          {recentActivity.length === 0 ? (
            <p className="text-zinc-600 text-xs text-center py-8">{t('admin.no_recent')}</p>
          ) : (
            <div className="space-y-0.5">
              {recentActivity.slice(0, 6).map((item, i) => (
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
                    <span className={`px-1.5 py-0.5 rounded text-[8px] font-black uppercase ${roleColor(item.role)}`}>{item.role}</span>
                    <span className="text-[9px] text-zinc-700">{timeAgo(item.createdAt)}</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Pending Coach Applications */}
        <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
          <div className="flex items-center justify-between mb-4">
            <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em] flex items-center gap-2">
              <Shield className="w-3.5 h-3.5 text-cyan-400" /> {t('admin.pending_coach_apps')}
            </h4>
            <button
              onClick={() => { onNavigate('teams'); setTimeout(() => document.querySelector<HTMLButtonElement>('[data-section="applications"]')?.click(), 100); }}
              className="text-[10px] text-yellow-500 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1"
            >
              {t('admin.review')} <ArrowRight className="w-3 h-3" />
            </button>
          </div>
          {pendingApps.length === 0 ? (
            <p className="text-zinc-600 text-xs text-center py-8">{t('admin.no_pending')}</p>
          ) : (
            <div className="space-y-0.5">
              {pendingApps.map((app) => (
                <button
                  key={app.id}
                  onClick={() => onExpandApp(app.id)}
                  className="w-full flex items-center justify-between py-2.5 px-2 rounded-lg text-left hover:bg-zinc-800/30 transition-colors"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-8 h-8 rounded-full bg-zinc-800/80 flex items-center justify-center shrink-0 text-[10px] font-black text-cyan-500/60 border border-cyan-500/20">
                      {(app.fullName || app.firstName || app.email || '?')[0].toUpperCase()}
                    </div>
                    <div className="min-w-0">
                      <p className="text-xs text-white font-bold truncate">{app.fullName || `${app.firstName || ''} ${app.lastName || ''}`.trim() || app.email}</p>
                      <p className="text-[10px] text-zinc-600 truncate">{app.email}{app.teamName ? ` · ${app.teamName}` : ''}{app.city ? ` · ${app.city}` : ''}</p>
                    </div>
                  </div>
                  <div className="shrink-0">
                    <span className="text-[9px] text-zinc-700">{timeAgo(app.createdAt)}</span>
                  </div>
                </button>
              ))}
            </div>
          )}
        </div>
      </motion.div>

      {/* Quick Actions */}
      <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.2 }}>
        <div className="flex items-center gap-2 mb-3">
          <Zap className="w-3.5 h-3.5 text-yellow-500" />
          <h3 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">{t('admin.quick_actions')}</h3>
        </div>
        <div className="flex flex-wrap gap-2">
          {[
            { label: t('admin.provision_team'), icon: Trophy, color: 'text-yellow-500', tab: 'teams' as SubTab },
            { label: t('admin.manage_events'), icon: Calendar, color: 'text-pink-400', tab: 'events' as SubTab },
            { label: t('admin.review_requests'), icon: ClipboardList, color: 'text-blue-400', tab: 'teams' as SubTab },
            { label: t('admin.view_revenue'), icon: DollarSign, color: 'text-green-400', tab: 'revenue' as SubTab },
            { label: t('admin.platform_settings'), icon: Settings, color: 'text-zinc-400', tab: 'settings' as SubTab },
          ].map(action => (
            <button
              key={action.label}
              onClick={() => onNavigate(action.tab)}
              className="flex items-center gap-2 px-4 py-2.5 bg-zinc-800/50 border border-zinc-700/50 rounded-xl text-xs font-bold text-zinc-300 hover:border-zinc-600 hover:text-white transition-all group"
            >
              <action.icon className={cn("w-3.5 h-3.5", action.color)} />
              {action.label}
              <ArrowRight className="w-3 h-3 text-zinc-700 group-hover:text-zinc-400 transition-colors" />
            </button>
          ))}
        </div>
      </motion.div>
    </div>
  );
}

// ── Main Admin Page ──
export default function AdminPage({
  adminSubTab, setAdminSubTab, players, teams, games, onUpdate
}: AdminPageProps) {
  const { isAdmin, isCoach, user, token } = useAuth();
  const { t } = useLanguage();
  const [dashStats, setDashStats] = useState<DashStats | null>(null);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(true);
  const [desktopCollapsed, setDesktopCollapsed] = useState(() => localStorage.getItem('admin_sidebar_collapsed') === 'true');
  const [expandAppId, setExpandAppId] = useState<number | undefined>(undefined);
  const currentTab = (adminSubTab || 'overview') as SubTab;

  useEffect(() => {
    if (isAdmin && token) {
      fetch(`${API}/admin/dashboard`, { headers: { Authorization: `Bearer ${token}` } })
        .then(res => res.ok ? res.json() : null)
        .then(setDashStats)
        .catch(() => {});
    }
  }, [isAdmin, token]);

  useEffect(() => {
    localStorage.setItem('admin_sidebar_collapsed', String(desktopCollapsed));
  }, [desktopCollapsed]);

  // Coach-only view
  if (isCoach && !isAdmin) {
    return <AdminCoachView onUpdate={onUpdate} players={players} />;
  }

  if (!isAdmin) {
    return (
      <div className="flex flex-col items-center justify-center py-24 text-center">
        <ShieldAlert className="w-16 h-16 text-red-500/50 mb-4" />
        <h2 className="text-2xl font-black text-white mb-2">{t('admin.access_denied')}</h2>
        <p className="text-zinc-500">{t('admin.access_denied_desc')}</p>
      </div>
    );
  }

  const navGroups = buildNavGroups(t, dashStats);

  // Find current tab info for mobile header
  const allItems = navGroups.flatMap(g => g.items);
  const currentItem = allItems.find(i => i.key === currentTab);

  return (
    <div data-tour="admin-header" className="flex gap-6 min-h-[calc(100vh-200px)]">
      {/* Sidebar — visible on desktop, toggle on mobile */}
      <Sidebar
        groups={navGroups}
        currentTab={currentTab}
        onNavigate={setAdminSubTab}
        collapsed={sidebarCollapsed}
        onCollapse={setSidebarCollapsed}
        desktopCollapsed={desktopCollapsed}
        onDesktopCollapse={setDesktopCollapsed}
      />

      {/* Main content */}
      <div className="flex-1 min-w-0">
        {/* Mobile nav bar */}
        <div className="lg:hidden mb-4">
          <button
            onClick={() => setSidebarCollapsed(false)}
            className="flex items-center gap-2 px-4 py-2.5 bg-zinc-900 border border-zinc-800 rounded-xl text-sm font-bold text-white w-full"
          >
            <Menu className="w-4 h-4 text-zinc-400" />
            <span className="flex-1 text-left flex items-center gap-2">
              {currentItem && <currentItem.icon className="w-3.5 h-3.5 text-yellow-500" />}
              {currentItem?.label || 'Dashboard'}
            </span>
            <ChevronDown className="w-4 h-4 text-zinc-500" />
          </button>
        </div>

        {/* Tab content */}
        {currentTab === 'overview' ? (
          <OverviewDashboard dashStats={dashStats} onNavigate={setAdminSubTab} t={t} onExpandApp={(id) => {
            setExpandAppId(id);
            setAdminSubTab('teams');
            setTimeout(() => document.querySelector<HTMLButtonElement>('[data-section="applications"]')?.click(), 100);
          }} />
        ) : (
          <div className="flex-1 min-w-0">
            {currentTab === 'teams' && <TeamManagement teams={teams} onUpdate={onUpdate} initialExpandAppId={expandAppId} />}
            {currentTab === 'players' && <PlayerManagement teams={teams} onUpdate={onUpdate} />}
            {currentTab === 'games' && <GameManagement teams={teams} games={games} players={players} onUpdate={onUpdate} />}
            {currentTab === 'events' && <EventManagement />}
            {currentTab === 'revenue' && <RevenuePanel />}
            {currentTab === 'users' && <UsersManagement />}
            {currentTab === 'settings' && <AdminSettings />}
          </div>
        )}
      </div>
    </div>
  );
}
