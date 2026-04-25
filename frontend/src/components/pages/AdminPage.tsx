import React, { useState, useEffect } from 'react';
import { cn, formatRole, roleColor } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import type { Player, TeamStandings, Game } from '../../types';
import TeamManagement from '../admin/teams/TeamManagement';
import GameManagement from '../admin/games/GameManagement';
import AdminCoachView from '../admin/coaches/AdminCoachView';
import PeopleHub from '../admin/people/PeopleHub';
import ProfileReviewQueue from '../admin/people/ProfileReviewQueue';
import RevenuePanel from '../admin/revenue/RevenuePanel';
import EventManagement from '../admin/events/EventManagement';
import AdminSettings from '../admin/settings/AdminSettings';
import AdminProfileTab from '../admin/profile/AdminProfileTab';
import AuditLogPanel from '../admin/audit/AuditLogPanel';
import OverviewDashboard from '../admin/dashboard/OverviewDashboard';
import SupportInbox from '../admin/support/SupportInbox';
import AdminEmailCenter from '../admin/email/AdminEmailCenter';
import AdminMediaManager from '../admin/media/AdminMediaManager';
import UniformRequestsHub from '../admin/uniforms/UniformRequestsHub';
import ScheduleManagement from '../admin/schedule/ScheduleManagement';
import SponsorsHub from '../admin/sponsors/SponsorsHub';
import AdminVenueListPage from '../admin/venues/AdminVenueListPage';
import AdminFieldListPage from '../admin/fields/AdminFieldListPage';
import AdminReconciliationPanel from '../admin/reconciliation/AdminReconciliationPanel';
import {
  Shield, ShieldAlert, Users2, Trophy, Clock, Zap, User, ScrollText,
  ClipboardList, DollarSign, Calendar, CalendarDays, Gamepad2, AlertTriangle, Settings,
  LayoutDashboard, TrendingUp, ArrowRight, Activity, Inbox, Mail,
  Image as ImageIcon, Shirt, Handshake, Scale, MapPin, Layers,
  ChevronDown, ChevronLeft, ChevronRight, Menu, X, ShieldCheck
} from 'lucide-react';
import { motion } from 'motion/react';
import { api } from '../../lib/api';
import { timeAgo } from '../../lib/timeAgo';
import { AreaChart, Area, ResponsiveContainer, Tooltip, XAxis } from 'recharts';

import { resolveAdminTabFromUrl, type AdminTab } from '../../lib/adminTabRedirect';

type SubTab = AdminTab;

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
  pending_uniform_requests?: number;
  pendingUniformRequests?: number;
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
  items: { key: SubTab; label: string; icon: React.ComponentType<{ className?: string }>; badge?: number }[];
}

function buildNavGroups(t: (key: string) => string, dashStats: DashStats | null): NavGroup[] {
  const pendingApps = dashStats?.pending_coach_apps ?? dashStats?.pendingCoachApps ?? 0;
  const pendingUniforms = dashStats?.pending_uniform_requests ?? dashStats?.pendingUniformRequests ?? 0;

  return [
    {
      label: '',
      items: [
        { key: 'overview', label: t('admin.overview'), icon: LayoutDashboard },
      ],
    },
    {
      label: t('admin.nav_management') || 'Management',
      items: [
        { key: 'teams', label: t('admin.teams'), icon: Trophy, badge: pendingApps },
        { key: 'people', label: t('admin.people.title'), icon: Users2 },
        { key: 'profile-reviews', label: t('admin.profile_review.nav'), icon: ShieldCheck },
        { key: 'games', label: t('admin.games'), icon: Gamepad2 },
        { key: 'schedule', label: t('admin.schedule'), icon: CalendarDays },
        { key: 'events', label: t('admin.events'), icon: Calendar },
        { key: 'media', label: t('admin.media'), icon: ImageIcon },
        { key: 'venues', label: t('admin.venues_nav'), icon: MapPin },
        { key: 'fields', label: t('admin.fields_nav'), icon: Layers },
      ],
    },
    {
      label: t('admin.nav_operations') || 'Operations',
      items: [
        { key: 'revenue', label: t('admin.revenue'), icon: DollarSign },
        { key: 'reconciliation', label: t('admin.reconciliation.title'), icon: Scale },
        { key: 'support', label: t('admin.support_inbox'), icon: Inbox },
        { key: 'email', label: t('admin.email_center'), icon: Mail },
        { key: 'uniforms', label: t('uniform.admin.hub.heading'), icon: Shirt, badge: pendingUniforms },
        { key: 'sponsors', label: t('admin.sponsors'), icon: Handshake },
      ],
    },
    {
      label: t('admin.nav_account') || 'Account',
      items: [
        { key: 'profile', label: t('admin.profile'), icon: User },
        { key: 'audit', label: t('admin.audit_log'), icon: ScrollText },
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
  const { t } = useLanguage();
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
                          ? "bg-zinc-800/70 text-white"
                          : "text-zinc-500 hover:text-white hover:bg-zinc-800/50"
                      )}
                    >
                      <item.icon className={cn("w-4 h-4 shrink-0", active && "text-yellow-500")} />
                      {/* Always show label on mobile, conditionally on desktop */}
                      <span className={cn("flex-1 text-left truncate", desktopCollapsed && "lg:hidden")}>{item.label}</span>
                      {item.badge !== undefined && item.badge > 0 && (
                        <span className={cn(
                          "px-1.5 py-0.5 bg-yellow-500/20 text-yellow-500 text-[8px] font-black rounded-full min-w-[18px] text-center",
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
            {!desktopCollapsed && <span>{t('admin.page.collapse')}</span>}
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

// ── Overview Dashboard → extracted to ../admin/OverviewDashboard.tsx ──

// ── Main Admin Page ──
const getTabFromUrl = resolveAdminTabFromUrl;

export default function AdminPage({
  adminSubTab, setAdminSubTab, players, teams, games, onUpdate
}: AdminPageProps) {
  const { isAdmin, isCoach, user, token } = useAuth();
  const { t } = useLanguage();
  const [dashStats, setDashStats] = useState<DashStats | null>(null);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(true);
  const [desktopCollapsed, setDesktopCollapsed] = useState(() => localStorage.getItem('admin_sidebar_collapsed') === 'true');
  const [expandAppId, setExpandAppId] = useState<number | undefined>(undefined);

  // ── URL-based tab navigation ──
  // Sync initial tab from URL on mount
  useEffect(() => {
    const urlTab = getTabFromUrl();
    if (urlTab !== 'overview' || adminSubTab !== urlTab) {
      setAdminSubTab(urlTab);
    }
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  // Wrap setAdminSubTab to also update the URL
  const handleTabChange = (tab: SubTab) => {
    setAdminSubTab(tab);
    window.history.replaceState({}, '', `?tab=${tab}`);
  };

  // Handle browser back/forward
  useEffect(() => {
    const onPopState = () => {
      const urlTab = getTabFromUrl();
      setAdminSubTab(urlTab);
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, [setAdminSubTab]);

  const currentTab = (adminSubTab || 'overview') as SubTab;

  useEffect(() => {
    if (isAdmin && token) {
      api.admin.dashboard()
        .then(setDashStats)
        .catch((err) => { console.warn('Failed to load admin dashboard:', err.message); });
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
        onNavigate={handleTabChange}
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
          <OverviewDashboard dashStats={dashStats} onNavigate={handleTabChange} t={t} onExpandApp={(id) => {
            setExpandAppId(id);
            handleTabChange('teams');
            setTimeout(() => document.querySelector<HTMLButtonElement>('[data-section="applications"]')?.click(), 100);
          }} />
        ) : (
          <div className="flex-1 min-w-0">
            {currentTab === 'teams' && <TeamManagement teams={teams} onUpdate={onUpdate} initialExpandAppId={expandAppId} />}
            {currentTab === 'people' && <PeopleHub teams={teams} onUpdate={onUpdate} />}
            {currentTab === 'profile-reviews' && <ProfileReviewQueue />}
            {currentTab === 'games' && <GameManagement teams={teams} games={games} players={players} onUpdate={onUpdate} />}
            {currentTab === 'schedule' && <ScheduleManagement />}
            {currentTab === 'events' && <EventManagement />}
            {currentTab === 'media' && <AdminMediaManager />}
            {currentTab === 'revenue' && <RevenuePanel />}
            {currentTab === 'reconciliation' && <AdminReconciliationPanel />}
            {currentTab === 'support' && <SupportInbox />}
            {currentTab === 'email' && <AdminEmailCenter />}
            {currentTab === 'uniforms' && <UniformRequestsHub />}
            {currentTab === 'sponsors' && <SponsorsHub />}
            {currentTab === 'venues' && <AdminVenueListPage />}
            {currentTab === 'fields' && <AdminFieldListPage />}
            {currentTab === 'settings' && <AdminSettings />}
            {currentTab === 'profile' && <AdminProfileTab />}
            {currentTab === 'audit' && <AuditLogPanel />}
          </div>
        )}
      </div>
    </div>
  );
}
