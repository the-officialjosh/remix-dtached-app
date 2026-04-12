import type { Team, Notification } from '../../types';
import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { LayoutDashboard, Users, UserPlus, CalendarCheck, Settings, Search, CreditCard, Shield, ChevronDown, Bell, Menu, X, Grid3X3, UserCheck, MoreHorizontal, type LucideIcon } from 'lucide-react';
import { API_URL as API } from '../../lib/api';
import { timeAgo } from '../../lib/timeAgo';
import { useAuth } from '../../lib/AuthContext';
import { formatRole } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';
import MobileTabBar from '../shared/MobileTabBar';

// Import split tabs
import OverviewTab from './tabs/OverviewTab';
import ManagerOverviewTab from './tabs/ManagerOverviewTab';
import TeamTab from './tabs/TeamTab';
import RosterTab from './tabs/RosterTab';
import RequestsTab from './tabs/RequestsTab';
import FreeAgentsTab from './tabs/FreeAgentsTab';
import EventsTab from './tabs/EventsTab';
import PaymentsTab from './tabs/PaymentsTab';
import SettingsTab from './tabs/SettingsTab';
import MembershipApprovals from './MembershipApprovals';
import DivisionManager from './DivisionManager';

export type CoachTab = 'overview' | 'team' | 'roster' | 'requests' | 'freeagents' | 'events' | 'payments' | 'settings' | 'memberships' | 'divisions';

const TABS: { key: CoachTab; label: string; icon: LucideIcon }[] = [
  { key: 'overview', label: 'Overview', icon: LayoutDashboard },
  { key: 'team', label: 'Team', icon: Shield },
  { key: 'roster', label: 'Roster', icon: Users },
  { key: 'requests', label: 'Requests', icon: UserPlus },
  { key: 'freeagents', label: 'Free Agents', icon: Search },
  { key: 'events', label: 'Events', icon: CalendarCheck },
  { key: 'payments', label: 'Payments', icon: CreditCard },
  { key: 'settings', label: 'Settings', icon: Settings },
];

export default function CoachDashboard({ onUpdate }: { onUpdate: () => void }) {
  const { user, token } = useAuth();
  const { t } = useLanguage();
  const { setUserRole } = useOnboarding();
  const [tab, setTab] = useState<CoachTab>('overview');
  const [sidebarOpen, setSidebarOpen] = useState(false);

  // Tell onboarding system this is a Coach dashboard
  useEffect(() => {
    const role = user?.role === 'TEAM_MANAGER' ? 'TEAM_MANAGER' : 'COACH';
    requestAnimationFrame(() => setUserRole(role));
  }, [user?.role, setUserRole]);

  // Multi-team state
  const [teams, setTeams] = useState<Team[]>([]);
  const [selectedTeamId, setSelectedTeamId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);

  // Scoped team data
  const [team, setTeam] = useState<Team | null>(null);
  const [pendingJoins, setPendingJoins] = useState<Notification[]>([]);

  // Derive staff role from teams list
  const staffRole = teams.find(t => t.id === selectedTeamId)?.role || '';
  const isHeadCoach = staffRole === 'HEAD_COACH';

  // When tour starts, switch to overview tab so overview-internal data-tour elements exist
  useEffect(() => {
    const handler = () => setTab('overview');
    window.addEventListener('dtached-tour-start', handler);
    return () => window.removeEventListener('dtached-tour-start', handler);
  }, []);

  // Memoize auth headers so they don't cause infinite re-renders
  const authHeaders = useMemo(() => ({ Authorization: `Bearer ${token}` }), [token]);

  // Load teams once on mount
  useEffect(() => {
    if (!token) return;
    let cancelled = false;

    const load = async () => {
      try {
        const res = await fetch(`${API}/my/teams`, { headers: authHeaders });
        if (res.ok) {
          const tms = await res.json();
          if (!cancelled) {
            setTeams(tms);
            if (tms.length > 0) setSelectedTeamId(prev => prev || tms[0].id);
          }
        } else {
          // Fallback for single team backend
          const singleRes = await fetch(`${API}/my/team`, { headers: authHeaders });
          if (singleRes.ok) {
            const t = await singleRes.json();
            if (!cancelled) {
              setTeams([t]);
              setSelectedTeamId(t.id);
            }
          }
        }
      } catch (err) { console.warn('Failed to load teams:', (err as Error).message); }
      if (!cancelled) setLoading(false);
    };

    load();
    return () => { cancelled = true; };
  }, [token, authHeaders]);

  // Load selected team data when selectedTeamId changes
  const loadSelectedTeamData = useCallback(async () => {
    if (!selectedTeamId || !token) return;
    try {
      // Use team-scoped endpoint so switching teams actually loads the right data
      const res = await fetch(`${API}/my/team/${selectedTeamId}`, { headers: authHeaders });
      if (res.ok) setTeam(await res.json());

      const reqRes = await fetch(`${API}/my/team/requests`, { headers: authHeaders });
      if (reqRes.ok) setPendingJoins(await reqRes.json());
    } catch (err) { console.warn('Failed to load team data:', (err as Error).message); }
  }, [selectedTeamId, token, authHeaders]);

  useEffect(() => {
    loadSelectedTeamData();
  }, [loadSelectedTeamData]);

  if (loading) {
    return (
      <div className="flex justify-center py-16">
        <div className="w-8 h-8 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  if (teams.length === 0) {
    return (
      <div className="max-w-xl mx-auto py-16 text-center space-y-4">
        <Shield className="w-16 h-16 text-zinc-700 mx-auto" />
        <h2 className="text-2xl font-black text-white uppercase italic tracking-tighter">{t('coach.no_team')}</h2>
        <p className="text-zinc-400">
          {t('coach.no_team_desc')}
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Header & Multi-team Selector */}
      <div className="flex items-center justify-between gap-3 bg-zinc-900 border border-zinc-800 p-3 md:p-6 rounded-3xl">
        <div className="flex items-center gap-3 md:gap-4 min-w-0">
          <div className="w-10 h-10 md:w-12 md:h-12 bg-zinc-800 rounded-xl md:rounded-2xl flex items-center justify-center border border-zinc-700 shrink-0">
            {team?.logo || team?.logoUrl ? (
              <img src={team.logo || team.logoUrl} alt="Team Logo" className="w-full h-full rounded-xl md:rounded-2xl object-cover" />
            ) : (
              <Shield className="w-5 h-5 md:w-6 md:h-6 text-yellow-500/50" />
            )}
          </div>
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <h2 className="text-lg md:text-2xl font-black text-white uppercase tracking-tighter truncate">{user?.firstName} {user?.lastName}</h2>
              <span className="bg-yellow-500/10 text-yellow-500 border border-yellow-500/20 px-2 py-0.5 rounded-full text-[9px] font-black uppercase tracking-widest shrink-0">
                {formatRole(user?.role)}
              </span>
            </div>
            {teams.length > 1 ? (
              <div className="relative mt-1 group">
                <select
                  value={selectedTeamId || ''}
                  onChange={(e) => setSelectedTeamId(Number(e.target.value))}
                  className="appearance-none bg-zinc-800 border border-zinc-700 text-xs md:text-sm text-white font-bold px-2.5 py-1 pr-7 rounded-lg outline-none cursor-pointer hover:border-zinc-600 transition-colors"
                >
                  {teams.map(t => (
                    <option key={t.id} value={t.id}>{t.name}</option>
                  ))}
                </select>
                <ChevronDown className="absolute right-2 top-1/2 -translate-y-1/2 w-3 h-3 text-zinc-400 pointer-events-none" />
              </div>
            ) : (
              <p className="text-xs md:text-sm font-bold text-zinc-400 mt-0.5">{team?.name}</p>
            )}
          </div>
        </div>

        {/* Notification — always inline */}
        <span data-tour="coach-notifications" className="shrink-0"><NotificationBell token={token} /></span>
      </div>

      {/* Sidebar (desktop) + Content */}
      <div className="flex gap-6">
        {/* Desktop sidebar — hidden on mobile */}
        <aside data-tour="coach-sidebar" className="hidden lg:flex sticky top-0 z-auto h-[calc(100vh-73px)] w-56 bg-zinc-900 border border-zinc-800 rounded-3xl flex-col py-4">
          <nav className="flex-1 overflow-y-auto px-3 space-y-5 mt-2">
            {[{
              label: '',
              items: [{ key: 'overview' as CoachTab, label: t('coach.overview'), icon: LayoutDashboard }],
            }, {
              label: t('coach.team_management'),
              items: [
                { key: 'team' as CoachTab, label: t('coach.team'), icon: Shield },
                { key: 'roster' as CoachTab, label: t('coach.roster'), icon: Users },
                { key: 'requests' as CoachTab, label: t('coach.requests'), icon: UserPlus, badge: pendingJoins.length },
                { key: 'memberships' as CoachTab, label: t('coach.approvals'), icon: UserCheck },
                { key: 'divisions' as CoachTab, label: t('coach.divisions'), icon: Grid3X3 },
                { key: 'freeagents' as CoachTab, label: t('coach.free_agents'), icon: Search },
              ],
            }, {
              label: t('coach.operations'),
              items: [
                { key: 'events' as CoachTab, label: t('coach.events'), icon: CalendarCheck },
                { key: 'payments' as CoachTab, label: t('coach.payments'), icon: CreditCard },
              ],
            }, {
              label: t('coach.system'),
              items: [
                { key: 'settings' as CoachTab, label: t('coach.settings'), icon: Settings },
              ],
            }].map((group, gi) => (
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
                        data-tour={`coach-${item.key}-nav`}
                        onClick={() => setTab(item.key)}
                        className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-bold transition-all ${active ? 'bg-yellow-500/10 text-yellow-500 border border-yellow-500/20' : 'text-zinc-500 hover:text-white hover:bg-zinc-800/50 border border-transparent'}`}
                      >
                        <item.icon className="w-4 h-4 shrink-0" />
                        <span className="flex-1 text-left truncate">{item.label}</span>
                        {'badge' in item && (item as { badge?: number }).badge && (item as { badge?: number }).badge! > 0 && (
                          <span className="px-1.5 py-0.5 bg-yellow-500/20 text-yellow-500 text-[8px] font-black rounded-full min-w-[18px] text-center">
                            {(item as { badge?: number }).badge}
                          </span>
                        )}
                      </button>
                    );
                  })}
                </div>
              </div>
            ))}
          </nav>
        </aside>

        {/* Content */}
        <div className="flex-1 min-w-0 bg-zinc-900 border border-zinc-800 rounded-3xl p-4 md:p-8 pb-24 lg:pb-8 min-h-[500px]">
          {tab === 'overview' && (user?.role === 'TEAM_MANAGER'
            ? <ManagerOverviewTab team={team} onNavigate={setTab} />
            : <OverviewTab team={team} pendingJoins={pendingJoins} onNavigate={setTab} />
          )}
          {tab === 'team' && <TeamTab team={team} onUpdate={loadSelectedTeamData} />}
          {tab === 'roster' && <RosterTab team={team} onUpdate={loadSelectedTeamData} onNavigate={setTab} />}
          {tab === 'requests' && <RequestsTab team={team} pendingJoins={pendingJoins} onUpdate={loadSelectedTeamData} onNavigate={setTab} isHeadCoach={isHeadCoach} />}
          {tab === 'memberships' && selectedTeamId && <MembershipApprovals teamId={selectedTeamId} />}
          {tab === 'divisions' && selectedTeamId && <DivisionManager teamId={selectedTeamId} staffRole={staffRole} />}
          {tab === 'freeagents' && <FreeAgentsTab team={team} />}
          {tab === 'events' && <EventsTab team={team} />}
          {tab === 'payments' && <PaymentsTab team={team} />}
          {tab === 'settings' && <SettingsTab team={team} />}
        </div>
      </div>

      {/* Mobile Bottom Tab Bar */}
      <MobileTabBar
        tabs={[
          { key: 'overview', label: t('coach.overview'), icon: LayoutDashboard },
          { key: 'team', label: t('coach.team'), icon: Shield },
          { key: 'roster', label: t('coach.roster'), icon: Users },
          { key: 'events', label: t('coach.events'), icon: CalendarCheck },
        ]}
        activeTab={tab}
        onTabChange={(key) => setTab(key as CoachTab)}
        moreItems={[
          { key: 'requests', label: t('coach.requests'), icon: UserPlus, badge: pendingJoins.length },
          { key: 'memberships', label: t('coach.approvals'), icon: UserCheck },
          { key: 'divisions', label: t('coach.divisions'), icon: Grid3X3 },
          { key: 'freeagents', label: t('coach.free_agents'), icon: Search },
          { key: 'payments', label: t('coach.payments'), icon: CreditCard },
          { key: 'settings', label: t('coach.settings'), icon: Settings },
        ]}
        moreLabel={t('coach.system') || 'More'}
      />
    </div>
  );
}

/** Self-contained notification bell with dropdown */
function NotificationBell({ token }: { token: string | null }) {
  const { t } = useLanguage();
  const [open, setOpen] = useState(false);
  const [notifications, setNotifications] = useState<Notification[]>([]);
  const [unread, setUnread] = useState(0);
  const [loading, setLoading] = useState(false);
  const ref = React.useRef<HTMLDivElement>(null);

  const headers = React.useMemo(() => ({ Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' }), [token]);

  const loadUnread = React.useCallback(() => {
    if (!token) return;
    fetch(`${API}/notifications/unread-count`, { headers }).then(r => r.ok ? r.json() : { count: 0 }).then(d => setUnread(d.count ?? 0)).catch((err) => { console.warn('Failed to load unread count:', err.message); });
  }, [token, headers]);

  const loadAll = React.useCallback(() => {
    if (!token) return;
    setLoading(true);
    fetch(`${API}/notifications`, { headers })
      .then(r => r.ok ? r.json() : [])
      .then(setNotifications)
      .catch((err) => { console.warn('Failed to load notifications:', err.message); })
      .finally(() => setLoading(false));
  }, [token, headers]);

  useEffect(() => { loadUnread(); const iv = setInterval(loadUnread, 30000); return () => clearInterval(iv); }, [loadUnread]);

  useEffect(() => {
    const handler = (e: MouseEvent) => { if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false); };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, []);

  const toggle = () => { if (!open) loadAll(); setOpen(!open); };

  const markRead = async (id: number) => {
    await fetch(`${API}/notifications/${id}/read`, { method: 'PUT', headers }).catch((err) => { console.warn('Failed to mark notification read:', err.message); });
    setNotifications(prev => prev.map(n => n.id === id ? { ...n, isRead: true } : n));
    loadUnread();
  };

  const markAllRead = async () => {
    await fetch(`${API}/notifications/read-all`, { method: 'PUT', headers }).catch((err) => { console.warn('Failed to mark all notifications read:', err.message); });
    setNotifications(prev => prev.map(n => ({ ...n, isRead: true })));
    setUnread(0);
  };



  const typeColor: Record<string, string> = {
    TEAM_PROVISIONED: 'text-green-400', TEAM_JOIN: 'text-blue-400', PLAYER_JOIN: 'text-cyan-400',
    PAYMENT_REMINDER: 'text-red-400', EVENT_REMINDER: 'text-pink-400', ROLE_CHANGE: 'text-yellow-500',
    SYSTEM: 'text-zinc-400',
  };

  return (
    <div ref={ref} className="relative">
      <button onClick={toggle} className="relative w-10 h-10 flex items-center justify-center bg-zinc-800 rounded-xl hover:bg-zinc-700 transition-colors border border-zinc-700">
        <Bell className={`w-5 h-5 ${unread > 0 ? 'text-yellow-500' : 'text-zinc-400'}`} />
        {unread > 0 && (
          <span className="absolute -top-1 -right-1 w-4 h-4 bg-red-500 text-white text-[9px] font-bold flex items-center justify-center rounded-full border-2 border-zinc-900">
            {unread > 9 ? '9+' : unread}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 top-12 w-80 max-h-96 bg-zinc-900 border border-zinc-800 rounded-2xl shadow-2xl z-50 overflow-hidden">
          <div className="flex items-center justify-between px-4 py-3 border-b border-zinc-800">
            <span className="text-xs font-black text-white uppercase tracking-widest">{t('coach.notifications')}</span>
            {unread > 0 && (
              <button onClick={markAllRead} className="text-[9px] text-yellow-500 font-bold uppercase hover:text-yellow-400">{t('coach.mark_all_read')}</button>
            )}
          </div>
          <div className="overflow-y-auto max-h-72">
            {loading ? (
              <div className="flex justify-center py-8">
                <div className="w-5 h-5 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
              </div>
            ) : notifications.length === 0 ? (
              <p className="text-center text-zinc-600 text-xs py-8">{t('coach.no_notifications')}</p>
            ) : (
              notifications.slice(0, 20).map(( n: Notification) => {
                const read = n.isRead;
                return (
                  <div
                    key={n.id}
                    onClick={() => !read && markRead(n.id)}
                    className={`relative px-4 py-3 border-b border-zinc-800/50 transition-colors ${!read ? 'bg-zinc-800/20 cursor-pointer hover:bg-zinc-800/50' : ''}`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <p className={`text-xs font-bold truncate ${read ? 'text-zinc-500' : 'text-white'}`}>{n.title}</p>
                        {n.message && <p className="text-[10px] text-zinc-500 mt-0.5 line-clamp-2">{n.message}</p>}
                      </div>
                      <div className="flex flex-col items-end gap-1 shrink-0">
                        <span className={`text-[8px] font-black uppercase ${typeColor[n.type] || 'text-zinc-400'}`}>{(n.type || '').replace(/_/g, ' ')}</span>
                        <span className="text-[9px] text-zinc-600">{timeAgo(n.createdAt)}</span>
                      </div>
                    </div>
                    {!read && <div className="w-1.5 h-1.5 bg-yellow-500 rounded-full absolute right-3 top-1/2 -translate-y-1/2" />}
                  </div>
                );
              })
            )}
          </div>
        </div>
      )}
    </div>
  );
}
