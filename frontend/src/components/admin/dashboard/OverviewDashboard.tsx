import React, { useState, useEffect } from 'react';
import { cn } from '../../../lib/utils';
import { useAuth } from '../../../lib/AuthContext';
import {
  Users, Trophy, UserCheck, Calendar, Shield, AlertTriangle,
  Zap, Clock, ArrowRight, Activity, TrendingUp, Settings,
  DollarSign, ClipboardList, ChevronRight, BarChart3, Gamepad2
} from 'lucide-react';
import { motion } from 'motion/react';
import { api } from '../../../lib/api';
import { timeAgo } from '../../../lib/timeAgo';
import { formatRole, roleColor } from '../../../lib/utils';
import { AreaChart, Area, ResponsiveContainer, Tooltip, XAxis } from 'recharts';

interface DashStats {
  total_users?: number; totalUsers?: number;
  total_teams?: number; totalTeams?: number;
  total_players?: number; totalPlayers?: number;
  total_events?: number; totalEvents?: number;
  pending_teams?: number; pendingTeams?: number;
  pending_coach_apps?: number; pendingCoachApps?: number;
  unverified_players?: number; unverifiedPlayers?: number;
  free_agents?: number; freeAgents?: number;
  active_games?: number; activeGames?: number;
}

interface ActivityItem { name: string; email: string; role: string; createdAt: string; }
interface CoachApp { id: number; fullName?: string; firstName?: string; lastName?: string; email: string; teamName?: string; city?: string; status: string; createdAt: string; notes?: string; }

type SubTab = 'overview' | 'teams' | 'people' | 'games' | 'events' | 'revenue' | 'settings' | 'schedule';

interface OverviewProps {
  dashStats: DashStats | null;
  onNavigate: (tab: SubTab) => void;
  t: (key: string) => string;
  onExpandApp: (id: number) => void;
}

/* ═══════════════════════════════════════════════════════════════
   OVERVIEW DASHBOARD — Vercel-style premium admin landing page
   ═══════════════════════════════════════════════════════════════ */

export default function OverviewDashboard({ dashStats, onNavigate, t, onExpandApp }: OverviewProps) {
  const { token } = useAuth();
  const [recentActivity, setRecentActivity] = useState<ActivityItem[]>([]);
  const [pendingApps, setPendingApps] = useState<CoachApp[]>([]);

  useEffect(() => {
    if (!token) return;
    api.admin.recentActivity()
      .then(setRecentActivity).catch(() => console.warn('Failed to load recent activity'));
    api.admin.getCoachApplications()
      .then((apps: CoachApp[]) => setPendingApps(
        (apps || [])
          .filter(a => a.status === 'APPLIED' && !a.notes?.startsWith('[GENERAL CONTACT]'))
          .slice(0, 5)
      ))
      .catch(() => console.warn('Failed to load coach applications'));
  }, [token]);

  if (!dashStats) {
    return (
      <div className="flex items-center justify-center py-32">
        <div className="relative">
          <div className="w-12 h-12 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
          <div className="absolute inset-0 w-12 h-12 border-2 border-yellow-500/10 border-b-yellow-500/40 rounded-full animate-spin" style={{ animationDirection: 'reverse', animationDuration: '1.5s' }} />
        </div>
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

  const actionItems = [
    { label: t('admin.pending_teams'), value: pendingTeams, icon: Clock, accent: 'orange', tab: 'teams' as SubTab },
    { label: t('admin.coach_apps'), value: pendingCoachApps, icon: Shield, accent: 'cyan', tab: 'teams' as SubTab },
    { label: t('common.unverified'), value: unverified, icon: AlertTriangle, accent: 'amber', tab: 'people' as SubTab },
    { label: t('admin.free_agents'), value: freeAgents, icon: Users, accent: 'purple', tab: 'people' as SubTab },
  ].filter(i => i.value > 0);

  // Chart data
  const now = new Date();
  const dayMap = new Map<string, number>();
  for (let i = 6; i >= 0; i--) {
    const d = new Date(now); d.setDate(d.getDate() - i);
    dayMap.set(d.toLocaleDateString('en-CA', { month: 'short', day: 'numeric' }), 0);
  }
  recentActivity.forEach(item => {
    if (!item.createdAt) return;
    const label = new Date(item.createdAt).toLocaleDateString('en-CA', { month: 'short', day: 'numeric' });
    if (dayMap.has(label)) dayMap.set(label, (dayMap.get(label) || 0) + 1);
  });
  const chartData = Array.from(dayMap.entries()).map(([day, count]) => ({ day, count }));
  // The `unverified_players` field is misnamed in the backend stats DTO —
  // it actually returns the count of unverified *users* across all roles
  // (matches the "people" management tab the action item links to). When
  // it exceeds totalPlayers we'd otherwise display a negative percentage
  // (e.g. -22/29 = -76%). Bound the numerator at zero and use totalUsers
  // as the denominator so the bar always reflects a sensible 0..100% of
  // verified accounts. Backend rename to `unverified_users` is a TODO.
  const verifiedUsers = Math.max(0, totalUsers - unverified);
  const verifyPct = totalUsers > 0 ? Math.round((verifiedUsers / totalUsers) * 100) : 0;
  const approvalPct = totalTeams > 0 ? Math.round(((totalTeams - pendingTeams) / totalTeams) * 100) : 0;

  const accentMap: Record<string, { text: string; bg: string; border: string; glow: string }> = {
    orange: { text: 'text-orange-400', bg: 'bg-orange-500/8', border: 'border-orange-500/20', glow: 'shadow-orange-500/5' },
    cyan: { text: 'text-cyan-400', bg: 'bg-cyan-500/8', border: 'border-cyan-500/20', glow: 'shadow-cyan-500/5' },
    amber: { text: 'text-amber-400', bg: 'bg-amber-500/8', border: 'border-amber-500/20', glow: 'shadow-amber-500/5' },
    purple: { text: 'text-purple-400', bg: 'bg-purple-500/8', border: 'border-purple-500/20', glow: 'shadow-purple-500/5' },
  };

  const statCards = [
    { label: t('admin.total_users'), value: totalUsers, icon: Users, gradient: 'from-blue-500/10 to-blue-600/5', iconColor: 'text-blue-400', borderHover: 'hover:border-blue-500/30', tab: 'people' as SubTab },
    { label: t('admin.total_teams'), value: totalTeams, icon: Trophy, gradient: 'from-yellow-500/10 to-yellow-600/5', iconColor: 'text-yellow-500', borderHover: 'hover:border-yellow-500/30', tab: 'teams' as SubTab },
    { label: t('admin.total_players'), value: totalPlayers, icon: UserCheck, gradient: 'from-emerald-500/10 to-emerald-600/5', iconColor: 'text-emerald-400', borderHover: 'hover:border-emerald-500/30', tab: 'people' as SubTab },
    { label: t('admin.total_events'), value: totalEvents, icon: Calendar, gradient: 'from-pink-500/10 to-pink-600/5', iconColor: 'text-pink-400', borderHover: 'hover:border-pink-500/30', tab: 'events' as SubTab },
  ];

  return (
    <div className="space-y-8">

      {/* ═══ HERO STATS GRID ═══ */}
      <div data-tour="admin-stats-grid">
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          {statCards.map((stat, i) => (
            <motion.button
              key={stat.label}
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: i * 0.08, duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] }}
              onClick={() => onNavigate(stat.tab)}
              className={cn(
                "relative group text-left rounded-2xl border border-zinc-800/60 p-6 overflow-hidden",
                "bg-gradient-to-br", stat.gradient,
                "transition-all duration-300 hover:scale-[1.03] hover:shadow-xl",
                stat.borderHover
              )}
            >
              {/* Ambient glow on hover */}
              <div className="absolute inset-0 opacity-0 group-hover:opacity-100 transition-opacity duration-500 bg-gradient-to-br from-white/[0.02] to-transparent" />

              <div className="relative z-10">
                <div className="flex items-center justify-between mb-4">
                  <div className={cn("p-2 rounded-xl bg-zinc-900/60 backdrop-blur-sm border border-zinc-800/50")}>
                    <stat.icon className={cn("w-4.5 h-4.5", stat.iconColor)} />
                  </div>
                  <ChevronRight className="w-4 h-4 text-zinc-700 group-hover:text-zinc-400 group-hover:translate-x-0.5 transition-all" />
                </div>
                <p className="text-4xl font-black text-white tracking-tighter leading-none">{stat.value}</p>
                <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-2">{stat.label}</p>
              </div>
            </motion.button>
          ))}
        </div>
      </div>

      {/* ═══ GAME DAY ACTIONS ═══ */}
      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.25 }}
      >
        <div className="flex items-center gap-2.5 mb-4">
          <div className="p-1.5 rounded-lg bg-yellow-500/10 border border-yellow-500/20">
            <Zap className="w-3.5 h-3.5 text-yellow-500" />
          </div>
          <h3 className="text-xs font-black text-zinc-300 uppercase tracking-[0.15em]">{t('admin.gameday_actions')}</h3>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          {[
            { label: t('admin.gameday_scores'), icon: Gamepad2, tab: 'schedule' as SubTab },
            { label: t('admin.gameday_stats'), icon: BarChart3, tab: 'games' as SubTab },
            { label: t('admin.gameday_players'), icon: Users, tab: 'people' as SubTab },
          ].map(action => (
            <button
              key={action.label}
              onClick={() => onNavigate(action.tab)}
              className="flex items-center gap-3 px-5 py-4 bg-zinc-900/60 border border-zinc-800/60 rounded-xl text-sm font-bold text-zinc-300 hover:text-white hover:border-yellow-500/40 hover:bg-zinc-800/60 hover:shadow-lg transition-all group"
            >
              <div className="p-2 rounded-lg bg-yellow-500/10 border border-yellow-500/20">
                <action.icon className="w-4 h-4 text-yellow-500" />
              </div>
              <span className="flex-1 text-left">{action.label}</span>
              <ArrowRight className="w-4 h-4 text-zinc-700 group-hover:text-yellow-500 group-hover:translate-x-0.5 transition-all" />
            </button>
          ))}
        </div>
      </motion.div>

      {/* ═══ ACTION ITEMS ═══ */}
      {actionItems.length > 0 && (
        <motion.div
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.35 }}
          data-tour="admin-action-items"
        >
          <div className="flex items-center gap-2.5 mb-4">
            <div className="p-1.5 rounded-lg bg-orange-500/10 border border-orange-500/20">
              <Activity className="w-3.5 h-3.5 text-orange-400" />
            </div>
            <h3 className="text-xs font-black text-zinc-300 uppercase tracking-[0.15em]">{t('admin.needs_attention')}</h3>
          </div>
          <div className="flex gap-3 overflow-x-auto pb-1 scrollbar-none">
            {actionItems.map((item, i) => {
              const colors = accentMap[item.accent];
              return (
                <motion.button
                  key={item.label}
                  initial={{ opacity: 0, x: -10 }}
                  animate={{ opacity: 1, x: 0 }}
                  transition={{ delay: 0.4 + i * 0.06 }}
                  onClick={() => onNavigate(item.tab)}
                  className={cn(
                    "flex items-center gap-3 px-5 py-3.5 rounded-xl border shrink-0",
                    "transition-all duration-200 hover:scale-[1.02] hover:shadow-lg",
                    colors.border, colors.bg, colors.glow
                  )}
                >
                  <div className={cn("p-1.5 rounded-lg", colors.bg)}>
                    <item.icon className={cn("w-4 h-4", colors.text)} />
                  </div>
                  <div className="text-left">
                    <p className="text-lg font-black text-white leading-none">{item.value}</p>
                    <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-wider mt-0.5">{item.label}</p>
                  </div>
                  <ArrowRight className="w-3.5 h-3.5 text-zinc-700 ml-2" />
                </motion.button>
              );
            })}
          </div>
        </motion.div>
      )}

      {/* ═══ LIVE GAMES ═══ */}
      {activeGames > 0 && (
        <motion.button
          initial={{ opacity: 0, scale: 0.98 }}
          animate={{ opacity: 1, scale: 1 }}
          transition={{ delay: 0.5 }}
          onClick={() => onNavigate('games')}
          className="w-full flex items-center justify-between bg-gradient-to-r from-red-500/8 to-red-600/5 border border-red-500/20 rounded-2xl px-6 py-4 hover:border-red-500/40 hover:shadow-lg hover:shadow-red-500/5 transition-all group"
        >
          <div className="flex items-center gap-3">
            <div className="relative">
              <div className="w-2.5 h-2.5 bg-red-500 rounded-full" />
              <div className="absolute inset-0 w-2.5 h-2.5 bg-red-500 rounded-full animate-ping opacity-60" />
            </div>
            <Zap className="w-4 h-4 text-red-400" />
            <span className="text-sm font-bold text-white">{activeGames} {t('admin.live_games')}</span>
          </div>
          <ArrowRight className="w-4 h-4 text-zinc-600 group-hover:text-red-400 group-hover:translate-x-0.5 transition-all" />
        </motion.button>
      )}

      {/* ═══ CHART — Registration Trend ═══ */}
      {recentActivity.length > 0 && (
        <motion.div
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.55 }}
        >
          <div className="bg-zinc-900/40 border border-zinc-800/50 rounded-2xl p-6 backdrop-blur-sm">
            <div className="flex items-center justify-between mb-5">
              <div className="flex items-center gap-2.5">
                <div className="p-1.5 rounded-lg bg-emerald-500/10 border border-emerald-500/20">
                  <TrendingUp className="w-3.5 h-3.5 text-emerald-400" />
                </div>
                <h4 className="text-xs font-black text-zinc-300 uppercase tracking-[0.15em]">{t('admin.dashboard.registration_trend')}</h4>
              </div>
              <span className="text-[10px] text-zinc-600 font-bold uppercase tracking-widest">{t('admin.dashboard.seven_days')}</span>
            </div>
            <div className="h-40" style={{ minHeight: 160 }}>
              <ResponsiveContainer width="100%" height={160} minWidth={0}>
                <AreaChart data={chartData} margin={{ top: 5, right: 5, bottom: 0, left: 5 }}>
                  <defs>
                    <linearGradient id="chartGradient" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stopColor="var(--color-yellow-500)" stopOpacity={0.25} />
                      <stop offset="100%" stopColor="var(--color-yellow-500)" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <XAxis dataKey="day" tick={{ fontSize: 10, fill: 'var(--color-content-muted)', fontWeight: 600 }} axisLine={false} tickLine={false} />
                  <Tooltip
                    contentStyle={{ background: 'var(--color-surface-secondary)', border: '1px solid var(--color-edge-subtle)', borderRadius: '12px', fontSize: '12px', fontWeight: 700, boxShadow: '0 8px 32px rgba(0,0,0,0.4)' }}
                    labelClassName="text-content-muted text-3xs font-bold uppercase tracking-widest"
                  />
                  <Area type="monotone" dataKey="count" stroke="var(--color-yellow-500)" strokeWidth={2.5} fill="url(#chartGradient)" name={t('admin.dashboard.registrations')} dot={false} activeDot={{ r: 4, fill: 'var(--color-yellow-500)', stroke: 'var(--color-surface-secondary)', strokeWidth: 2 }} />
                </AreaChart>
              </ResponsiveContainer>
            </div>
            {/* Health indicators */}
            {totalUsers > 0 && (
              <div className="flex gap-3 mt-5 pt-5 border-t border-zinc-800/40">
                <HealthBadge label={t('admin.dashboard.verified')} current={verifiedUsers} total={totalUsers} pct={verifyPct} />
                <HealthBadge label={t('admin.dashboard.approved')} current={totalTeams - pendingTeams} total={totalTeams} pct={approvalPct} />
              </div>
            )}
          </div>
        </motion.div>
      )}

      {/* ═══ TWO-COLUMN: Activity + Coach Apps ═══ */}
      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.65 }}
        className="grid grid-cols-1 lg:grid-cols-2 gap-4"
      >
        {/* Recent Registrations */}
        <div className="bg-zinc-900/40 border border-zinc-800/50 rounded-2xl p-6 backdrop-blur-sm">
          <div className="flex items-center justify-between mb-5">
            <div className="flex items-center gap-2.5">
              <div className="p-1.5 rounded-lg bg-emerald-500/10 border border-emerald-500/20">
                <UserCheck className="w-3.5 h-3.5 text-emerald-400" />
              </div>
              <h4 className="text-xs font-black text-zinc-300 uppercase tracking-[0.15em]">{t('admin.recent_registrations')}</h4>
            </div>
            <button onClick={() => onNavigate('people')} className="text-[10px] text-yellow-500/80 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1 tracking-wider">
              {t('common.view_all')} <ArrowRight className="w-3 h-3" />
            </button>
          </div>
          {recentActivity.length === 0 ? (
            <div className="flex flex-col items-center justify-center py-12 text-zinc-700">
              <Users className="w-8 h-8 mb-2 opacity-40" />
              <p className="text-xs font-bold uppercase tracking-widest">{t('admin.no_recent')}</p>
            </div>
          ) : (
            <div className="space-y-1">
              {recentActivity.slice(0, 6).map((item, i) => (
                <div key={i} className="flex items-center justify-between py-2.5 px-3 rounded-xl hover:bg-zinc-800/30 transition-colors group cursor-default">
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-9 h-9 rounded-full bg-gradient-to-br from-zinc-800 to-zinc-900 flex items-center justify-center shrink-0 text-[11px] font-black text-zinc-500 border border-zinc-700/50 group-hover:border-zinc-600/50 transition-colors">
                      {(item.name || '?')[0].toUpperCase()}
                    </div>
                    <div className="min-w-0">
                      <p className="text-sm text-white font-bold truncate">{item.name}</p>
                      <p className="text-[10px] text-zinc-600 truncate">{item.email}</p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2.5 shrink-0">
                    <span className={cn("px-2 py-0.5 rounded-md text-[8px] font-black uppercase tracking-wider", roleColor(item.role))}>{formatRole(item.role)}</span>
                    <span className="text-[9px] text-zinc-700 font-medium">{timeAgo(item.createdAt)}</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Pending Coach Applications */}
        <div className="bg-zinc-900/40 border border-zinc-800/50 rounded-2xl p-6 backdrop-blur-sm">
          <div className="flex items-center justify-between mb-5">
            <div className="flex items-center gap-2.5">
              <div className="p-1.5 rounded-lg bg-cyan-500/10 border border-cyan-500/20">
                <Shield className="w-3.5 h-3.5 text-cyan-400" />
              </div>
              <h4 className="text-xs font-black text-zinc-300 uppercase tracking-[0.15em]">{t('admin.pending_coach_apps')}</h4>
            </div>
            <button
              onClick={() => { onNavigate('teams'); setTimeout(() => document.querySelector<HTMLButtonElement>('[data-section="applications"]')?.click(), 100); }}
              className="text-[10px] text-yellow-500/80 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1 tracking-wider"
            >
              {t('admin.review')} <ArrowRight className="w-3 h-3" />
            </button>
          </div>
          {pendingApps.length === 0 ? (
            <div className="flex flex-col items-center justify-center py-12 text-zinc-700">
              <Shield className="w-8 h-8 mb-2 opacity-40" />
              <p className="text-xs font-bold uppercase tracking-widest">{t('admin.no_pending')}</p>
            </div>
          ) : (
            <div className="space-y-1">
              {pendingApps.map((app) => (
                <button
                  key={app.id}
                  onClick={() => onExpandApp(app.id)}
                  className="w-full flex items-center justify-between py-2.5 px-3 rounded-xl text-left hover:bg-zinc-800/30 transition-colors group"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-9 h-9 rounded-full bg-gradient-to-br from-cyan-900/30 to-zinc-900 flex items-center justify-center shrink-0 text-[11px] font-black text-cyan-500/60 border border-cyan-500/20 group-hover:border-cyan-500/40 transition-colors">
                      {(app.fullName || app.firstName || app.email || '?')[0].toUpperCase()}
                    </div>
                    <div className="min-w-0">
                      <p className="text-sm text-white font-bold truncate">{app.fullName || `${app.firstName || ''} ${app.lastName || ''}`.trim() || app.email}</p>
                      <p className="text-[10px] text-zinc-600 truncate">{app.email}{app.teamName ? ` · ${app.teamName}` : ''}{app.city ? ` · ${app.city}` : ''}</p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <span className="text-[9px] text-zinc-700 font-medium">{timeAgo(app.createdAt)}</span>
                    <ChevronRight className="w-3.5 h-3.5 text-zinc-700 group-hover:text-cyan-400 transition-colors" />
                  </div>
                </button>
              ))}
            </div>
          )}
        </div>
      </motion.div>

      {/* ═══ QUICK ACTIONS ═══ */}
      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.75 }}
      >
        <div className="flex items-center gap-2.5 mb-4">
          <div className="p-1.5 rounded-lg bg-yellow-500/10 border border-yellow-500/20">
            <Zap className="w-3.5 h-3.5 text-yellow-500" />
          </div>
          <h3 className="text-xs font-black text-zinc-300 uppercase tracking-[0.15em]">{t('admin.setup_actions')}</h3>
        </div>
        <div className="flex flex-wrap gap-2.5">
          {[
            { label: t('admin.provision_team'), icon: Trophy, tab: 'teams' as SubTab },
            { label: t('admin.manage_events'), icon: Calendar, tab: 'events' as SubTab },
            { label: t('admin.review_requests'), icon: ClipboardList, tab: 'teams' as SubTab },
            { label: t('admin.view_revenue'), icon: DollarSign, tab: 'revenue' as SubTab },
            { label: t('admin.platform_settings'), icon: Settings, tab: 'settings' as SubTab },
          ].map(action => (
            <button
              key={action.label}
              onClick={() => onNavigate(action.tab)}
              className="flex items-center gap-2.5 px-5 py-3 bg-zinc-900/60 border border-zinc-800/60 rounded-xl text-xs font-bold text-zinc-400 hover:text-white hover:border-zinc-700 hover:bg-zinc-800/60 hover:shadow-lg transition-all group"
            >
              <action.icon className="w-3.5 h-3.5 text-zinc-600 group-hover:text-yellow-500 transition-colors" />
              {action.label}
              <ArrowRight className="w-3 h-3 text-zinc-800 group-hover:text-zinc-500 group-hover:translate-x-0.5 transition-all" />
            </button>
          ))}
        </div>
      </motion.div>
    </div>
  );
}

/* ─── Health Badge Sub-component ─── */
function HealthBadge({ label, current, total, pct }: { label: string; current: number; total: number; pct: number }) {
  const color = pct >= 80 ? 'emerald' : pct >= 50 ? 'yellow' : 'red';
  const colorMap = {
    emerald: { dot: 'bg-emerald-400', text: 'text-emerald-400', bar: 'bg-emerald-500' },
    yellow: { dot: 'bg-yellow-500', text: 'text-yellow-500', bar: 'bg-yellow-500' },
    red: { dot: 'bg-red-400', text: 'text-red-400', bar: 'bg-red-500' },
  };
  const c = colorMap[color];

  return (
    <div className="flex-1 bg-zinc-800/30 rounded-xl p-3 border border-zinc-800/40">
      <div className="flex items-center justify-between mb-2">
        <div className="flex items-center gap-2">
          <div className={cn("w-1.5 h-1.5 rounded-full", c.dot)} />
          <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-wider">{label}</span>
        </div>
        <span className={cn("text-xs font-black", c.text)}>{pct}%</span>
      </div>
      <div className="h-1 bg-zinc-800 rounded-full overflow-hidden">
        <div className={cn("h-full rounded-full transition-all duration-1000", c.bar)} style={{ width: `${pct}%` }} />
      </div>
      <p className="text-[10px] text-zinc-600 mt-1.5 font-medium">{current}/{total}</p>
    </div>
  );
}
