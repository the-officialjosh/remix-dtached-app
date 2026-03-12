import React, { useState, useEffect } from 'react';
import { cn, formatRole } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import type { Player, TeamStandings, Game } from '../../types';
import TeamManagement from '../admin/TeamManagement';
import PlayerManagement from '../admin/PlayerManagement';
import GameManagement from '../admin/GameManagement';
import CoachDashboard from '../admin/CoachDashboard';
import RequestApprovals from '../admin/RequestApprovals';
import MatchApprovals from '../admin/MatchApprovals';
import UsersManagement from '../admin/UsersManagement';
import RevenuePanel from '../admin/RevenuePanel';
import EventManagement from '../admin/EventManagement';
import AdminSettings from '../admin/AdminSettings';
import RosterMovementLog from '../admin/RosterMovementLog';
import SupportInbox from '../admin/SupportInbox';
import {
  Shield, ShieldAlert, Users, Trophy, UserCheck, Clock, Zap, Heart,
  ClipboardList, DollarSign, Calendar, Gamepad2, AlertTriangle, Settings,
  LayoutDashboard, TrendingUp, ArrowRight, ArrowRightLeft, Activity, MessageSquare
} from 'lucide-react';
import { API_URL as API } from '../../lib/api';

type SubTab = 'overview' | 'teams' | 'requests' | 'matches' | 'movements' | 'players' | 'users' | 'events' | 'revenue' | 'games' | 'settings' | 'support';

interface AdminPageProps {
  adminSubTab: string;
  setAdminSubTab: (tab: any) => void;
  players: Player[];
  teams: TeamStandings[];
  games: Game[];
  onUpdate: () => void;
}

// ─── Stat Card ───
function StatCard({ label, value, icon: Icon, color, onClick }: {
  label: string; value: number | string; icon: any; color: string; onClick?: () => void;
}) {
  return (
    <button
      onClick={onClick}
      className={cn(
        "bg-zinc-900 border border-zinc-800 rounded-2xl p-5 text-left transition-all group",
        onClick ? "hover:border-zinc-700 hover:bg-zinc-800/50 cursor-pointer" : "cursor-default"
      )}
    >
      <div className="flex items-center justify-between mb-3">
        <div className={cn("w-10 h-10 rounded-xl flex items-center justify-center bg-zinc-800/80", color.replace('text-', 'bg-').replace('400', '500/10').replace('500', '500/10'))}>
          <Icon className={cn("w-5 h-5", color)} />
        </div>
        {onClick && <ArrowRight className="w-4 h-4 text-zinc-700 group-hover:text-zinc-400 transition-colors" />}
      </div>
      <p className="text-3xl font-black text-white tracking-tight">{value ?? 0}</p>
      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{label}</p>
    </button>
  );
}

// ─── Quick Action Card ───
function QuickAction({ label, description, icon: Icon, color, onClick }: {
  label: string; description: string; icon: any; color: string; onClick: () => void;
}) {
  return (
    <button
      onClick={onClick}
      className="flex items-center gap-4 bg-zinc-800/30 border border-zinc-800 rounded-xl p-4 hover:border-zinc-700 hover:bg-zinc-800/50 transition-all text-left group w-full"
    >
      <div className={cn("w-10 h-10 rounded-xl flex items-center justify-center shrink-0", color.replace('text-', 'bg-').replace('400', '500/10').replace('500', '500/10'))}>
        <Icon className={cn("w-5 h-5", color)} />
      </div>
      <div className="flex-1 min-w-0">
        <p className="text-sm font-bold text-white">{label}</p>
        <p className="text-[11px] text-zinc-500 truncate">{description}</p>
      </div>
      <ArrowRight className="w-4 h-4 text-zinc-700 group-hover:text-zinc-400 transition-colors shrink-0" />
    </button>
  );
}

// ─── Overview Dashboard ───
function OverviewDashboard({ dashStats, onNavigate, t }: { dashStats: any; onNavigate: (tab: SubTab) => void; t: (key: string) => string }) {
  const token = localStorage.getItem('dtached_token');
  const [recentActivity, setRecentActivity] = useState<any[]>([]);
  const [pendingApps, setPendingApps] = useState<any[]>([]);

  useEffect(() => {
    if (!token) return;
    fetch(`${API}/admin/recent-activity`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : []).then(setRecentActivity).catch(() => {});
    fetch(`${API}/admin/coach-applications`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : [])
      .then(apps => setPendingApps((apps || []).filter((a: any) => a.status === 'APPLIED').slice(0, 5)))
      .catch(() => {});
  }, [token]);

  if (!dashStats) {
    return (
      <div className="flex items-center justify-center py-20">
        <div className="animate-pulse text-zinc-600 text-sm">{t('admin.loading_dashboard')}</div>
      </div>
    );
  }

  const timeAgo = (dateStr: string) => {
    if (!dateStr) return '';
    const diff = Date.now() - new Date(dateStr).getTime();
    const mins = Math.floor(diff / 60000);
    if (mins < 60) return `${mins}m ago`;
    const hrs = Math.floor(mins / 60);
    if (hrs < 24) return `${hrs}h ago`;
    const days = Math.floor(hrs / 24);
    return `${days}d ago`;
  };

  const primaryStats = [
    { label: t('admin.total_users'), value: dashStats.total_users ?? dashStats.totalUsers, icon: Users, color: 'text-blue-400', tab: 'users' as SubTab },
    { label: t('admin.total_teams'), value: dashStats.total_teams ?? dashStats.totalTeams, icon: Trophy, color: 'text-yellow-500', tab: 'teams' as SubTab },
    { label: t('admin.total_players'), value: dashStats.total_players ?? dashStats.totalPlayers, icon: UserCheck, color: 'text-green-400', tab: 'players' as SubTab },
    { label: t('admin.total_events'), value: dashStats.total_events ?? dashStats.totalEvents, icon: Calendar, color: 'text-pink-400', tab: 'events' as SubTab },
  ];

  const alertStats = [
    { label: t('admin.pending_teams'), value: dashStats.pending_teams ?? dashStats.pendingTeams ?? 0, icon: Clock, color: 'text-orange-400', tab: 'teams' as SubTab },
    { label: t('admin.coach_apps'), value: dashStats.pending_coach_apps ?? dashStats.pendingCoachApps ?? 0, icon: Shield, color: 'text-cyan-400', tab: 'teams' as SubTab, subSection: 'applications' },
    { label: t('common.unverified'), value: dashStats.unverified_players ?? dashStats.unverifiedPlayers ?? 0, icon: AlertTriangle, color: 'text-amber-400', tab: 'players' as SubTab },
    { label: t('admin.free_agents'), value: dashStats.free_agents ?? dashStats.freeAgents ?? 0, icon: Users, color: 'text-purple-400', tab: 'players' as SubTab },
    { label: t('admin.live_games'), value: dashStats.active_games ?? dashStats.activeGames ?? 0, icon: Zap, color: 'text-red-400', tab: 'games' as SubTab },
  ];

  const roleColor = (role: string) => {
    switch (role) {
      case 'ADMIN': return 'text-red-400 bg-red-500/10';
      case 'COACH': return 'text-yellow-500 bg-yellow-500/10';
      case 'PLAYER': return 'text-green-400 bg-green-500/10';
      default: return 'text-zinc-400 bg-zinc-500/10';
    }
  };

  return (
    <div className="space-y-8">
      {/* Hero Stats — clickable, navigate to relevant tab */}
      <div>
        <div className="flex items-center gap-2 mb-4">
          <TrendingUp className="w-4 h-4 text-yellow-500" />
          <h3 className="text-sm font-black text-white uppercase tracking-widest">{t('admin.platform_overview')}</h3>
        </div>
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          {primaryStats.map(({ tab, ...rest }) => (
            <StatCard key={rest.label} {...rest} onClick={() => onNavigate(tab)} />
          ))}
        </div>
      </div>

      {/* Attention Required */}
      <div>
        <div className="flex items-center gap-2 mb-4">
          <Activity className="w-4 h-4 text-orange-400" />
          <h3 className="text-sm font-black text-white uppercase tracking-widest">{t('admin.needs_attention')}</h3>
        </div>
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
          {alertStats.map(({ tab, subSection, ...rest }: any) => (
            <StatCard key={rest.label} {...rest} onClick={rest.value > 0 ? () => { onNavigate(tab); if (subSection) setTimeout(() => document.querySelector<HTMLButtonElement>(`[data-section="${subSection}"]`)?.click(), 100); } : undefined} />
          ))}
        </div>
      </div>

      {/* Two-column: Recent Activity + Pending Coach Apps */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Recent Registrations Feed */}
        <div className="bg-zinc-900 border border-zinc-800 rounded-2xl p-5">
          <div className="flex items-center justify-between mb-4">
            <h4 className="text-xs font-black text-white uppercase tracking-widest flex items-center gap-2">
              <UserCheck className="w-3.5 h-3.5 text-green-400" /> {t('admin.recent_registrations')}
            </h4>
            <button onClick={() => onNavigate('users')} className="text-[9px] text-yellow-500 font-bold uppercase hover:text-yellow-400">{t('common.view_all')} →</button>
          </div>
          {recentActivity.length === 0 ? (
            <p className="text-zinc-600 text-xs text-center py-6">{t('admin.no_recent')}</p>
          ) : (
            <div className="space-y-2">
              {recentActivity.map((item: any, i: number) => (
                <div key={i} className="flex items-center justify-between py-2 border-b border-zinc-800/50 last:border-b-0">
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-7 h-7 rounded-full bg-zinc-800 flex items-center justify-center shrink-0">
                      <UserCheck className="w-3.5 h-3.5 text-zinc-500" />
                    </div>
                    <div className="min-w-0">
                      <p className="text-xs text-white font-bold truncate">{item.name}</p>
                      <p className="text-[9px] text-zinc-500 truncate">{item.email}</p>
                    </div>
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

        {/* Pending Coach Applications */}
        <div className="bg-zinc-900 border border-zinc-800 rounded-2xl p-5">
          <div className="flex items-center justify-between mb-4">
            <h4 className="text-xs font-black text-white uppercase tracking-widest flex items-center gap-2">
              <Shield className="w-3.5 h-3.5 text-cyan-400" /> {t('admin.pending_coach_apps')}
            </h4>
            <button onClick={() => { onNavigate('teams'); setTimeout(() => document.querySelector<HTMLButtonElement>('[data-section="applications"]')?.click(), 100); }} className="text-[9px] text-yellow-500 font-bold uppercase hover:text-yellow-400">{t('admin.review')}</button>
          </div>
          {pendingApps.length === 0 ? (
            <p className="text-zinc-600 text-xs text-center py-6">{t('admin.no_pending')}</p>
          ) : (
            <div className="space-y-2">
              {pendingApps.map((app: any) => (
                <div key={app.id} className="flex items-center justify-between py-2 border-b border-zinc-800/50 last:border-b-0">
                  <div className="min-w-0">
                    <p className="text-xs text-white font-bold truncate">{app.fullName || `${app.firstName || ''} ${app.lastName || ''}`.trim() || app.email}</p>
                    <p className="text-[9px] text-zinc-500 truncate">{app.email}{app.teamName ? ` • ${app.teamName}` : ''}{app.city ? ` • ${app.city}` : ''}</p>
                  </div>
                  <span className="text-[9px] text-zinc-600 shrink-0">{timeAgo(app.createdAt)}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Quick Actions */}
      <div>
        <div className="flex items-center gap-2 mb-4">
          <Zap className="w-4 h-4 text-yellow-500" />
          <h3 className="text-sm font-black text-white uppercase tracking-widest">{t('admin.quick_actions')}</h3>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
          <QuickAction
            label={t('admin.provision_team')}
            description={t('admin.provision_desc')}
            icon={Trophy}
            color="text-yellow-500"
            onClick={() => onNavigate('teams')}
          />
          <QuickAction
            label={t('admin.manage_events')}
            description={t('admin.manage_events_desc')}
            icon={Calendar}
            color="text-pink-400"
            onClick={() => onNavigate('events')}
          />
          <QuickAction
            label={t('admin.review_requests')}
            description={t('admin.review_requests_desc')}
            icon={ClipboardList}
            color="text-blue-400"
            onClick={() => onNavigate('requests')}
          />
          <QuickAction
            label={t('admin.view_revenue')}
            description={t('admin.view_revenue_desc')}
            icon={DollarSign}
            color="text-green-400"
            onClick={() => onNavigate('revenue')}
          />
          <QuickAction
            label={t('admin.player_mgmt')}
            description={t('admin.player_mgmt_desc')}
            icon={UserCheck}
            color="text-emerald-400"
            onClick={() => onNavigate('players')}
          />
          <QuickAction
            label={t('admin.platform_settings')}
            description={t('admin.platform_settings_desc')}
            icon={Settings}
            color="text-zinc-400"
            onClick={() => onNavigate('settings')}
          />
        </div>
      </div>
    </div>
  );
}

// ─── Main Admin Page ───
export default function AdminPage({
  adminSubTab, setAdminSubTab, players, teams, games, onUpdate
}: AdminPageProps) {
  const { isAdmin, isCoach, user } = useAuth();
  const { t } = useLanguage();
  const [dashStats, setDashStats] = useState<any>(null);
  const token = localStorage.getItem('dtached_token');
  const currentTab = (adminSubTab || 'overview') as SubTab;

  useEffect(() => {
    if (isAdmin && token) {
      fetch(`${API}/admin/dashboard`, { headers: { Authorization: `Bearer ${token}` } })
        .then(res => res.ok ? res.json() : null)
        .then(setDashStats)
        .catch(() => {});
    }
  }, [isAdmin, token]);

  // Coach-only view
  if (isCoach && !isAdmin) {
    return <CoachDashboard onUpdate={onUpdate} players={players} />;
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

  const tabs: { key: SubTab; label: string; icon: any }[] = [
    { key: 'overview', label: t('admin.overview'), icon: LayoutDashboard },
    { key: 'teams', label: t('admin.teams'), icon: Trophy },
    { key: 'players', label: t('admin.players'), icon: UserCheck },
    { key: 'users', label: t('admin.users'), icon: Users },
    { key: 'events', label: t('admin.events'), icon: Calendar },
    { key: 'games', label: t('admin.games'), icon: Gamepad2 },
    { key: 'requests', label: t('admin.requests'), icon: ClipboardList },
    { key: 'matches', label: t('admin.interest_log'), icon: Heart },
    { key: 'movements', label: t('admin.movements'), icon: ArrowRightLeft },
    { key: 'revenue', label: t('admin.revenue'), icon: DollarSign },
    { key: 'support', label: 'Support', icon: MessageSquare },
    { key: 'settings', label: t('admin.settings'), icon: Settings },
  ];

  return (
    <>
      <div className="flex items-center justify-between flex-wrap gap-4">
        <div className="flex items-center gap-4">
          <h2 className="text-4xl font-black text-white tracking-tighter italic uppercase">{t('admin.console')}</h2>
          <span className="px-3 py-1 bg-yellow-500/10 text-yellow-500 rounded-full text-[10px] font-black uppercase tracking-widest border border-yellow-500/20 inline-flex items-center gap-1">
            <Shield className="w-3 h-3" />
            {formatRole(user?.role)}
          </span>
        </div>
      </div>

      {/* Tab bar */}
      <div className="flex gap-1 bg-zinc-900 p-1 rounded-2xl border border-zinc-800 overflow-x-auto">
        {tabs.map((tab) => (
          <button
            key={tab.key}
            onClick={() => setAdminSubTab(tab.key)}
            className={cn(
              "flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-[10px] font-black uppercase tracking-widest transition-all whitespace-nowrap",
              currentTab === tab.key ? "bg-yellow-500 text-black" : "text-zinc-500 hover:text-white"
            )}
          >
            <tab.icon className="w-3 h-3" />
            {tab.label}
          </button>
        ))}
      </div>

      {/* Tab content — NO stats outside overview */}
      {currentTab === 'overview' ? (
        <OverviewDashboard dashStats={dashStats} onNavigate={setAdminSubTab} t={t} />
      ) : (
        <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-8">
          {currentTab === 'teams' && <TeamManagement teams={teams} onUpdate={onUpdate} />}
          {currentTab === 'requests' && <RequestApprovals />}
          {currentTab === 'matches' && <MatchApprovals />}
          {currentTab === 'movements' && <RosterMovementLog />}
          {currentTab === 'players' && <PlayerManagement teams={teams} onUpdate={onUpdate} />}
          {currentTab === 'games' && <GameManagement teams={teams} games={games} players={players} onUpdate={onUpdate} />}
          {currentTab === 'users' && <UsersManagement />}
          {currentTab === 'events' && <EventManagement />}
          {currentTab === 'revenue' && <RevenuePanel />}
          {currentTab === 'support' && <SupportInbox />}
          {currentTab === 'settings' && <AdminSettings />}
        </div>
      )}
    </>
  );
}
