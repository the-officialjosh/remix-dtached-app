import type { Team, TeamJoinRequest } from '../../../types';
import React, { useState, useEffect, useCallback, useRef } from 'react';
import { LayoutDashboard, Users, UserPlus, CalendarCheck, Settings, Search, CreditCard, Shield, ChevronDown, Menu, X, Grid3X3, UserCheck, MoreHorizontal, User, Shirt, type LucideIcon } from 'lucide-react';
import { api } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { formatRole } from '../../../lib/utils';
import { useLanguage } from '../../../lib/LanguageContext';
import { useOnboarding } from '../../../lib/onboarding/useOnboarding';
import MobileTabBar from '../../shared/MobileTabBar';
import NotificationBell from '../../layout/NotificationBell';

// Import split tabs
import OverviewTab from '../tabs/OverviewTab';
import ManagerOverviewTab from '../tabs/ManagerOverviewTab';
import TeamTab from '../tabs/TeamTab';
import RosterTab from '../tabs/RosterTab';
import RequestsTab from '../tabs/RequestsTab';
import FreeAgentsTab from '../tabs/FreeAgentsTab';
import EventsTab from '../tabs/EventsTab';
import PaymentsTab from '../tabs/PaymentsTab';
import CoachProfileTab from '../tabs/CoachProfileTab';
import SettingsTab from '../tabs/SettingsTab';
import MembershipApprovals from '../approvals/MembershipApprovals';
import DivisionManager from '../divisions/DivisionManager';
import { UniformsTab } from '../uniforms/UniformsTab';

export type CoachTab = 'overview' | 'team' | 'roster' | 'requests' | 'freeagents' | 'events' | 'payments' | 'uniforms' | 'profile' | 'settings' | 'memberships' | 'divisions';

const TABS: { key: CoachTab; label: string; icon: LucideIcon }[] = [
  { key: 'overview', label: 'Overview', icon: LayoutDashboard },
  { key: 'team', label: 'Team', icon: Shield },
  { key: 'roster', label: 'Roster', icon: Users },
  { key: 'requests', label: 'Requests', icon: UserPlus },
  { key: 'freeagents', label: 'Free Agents', icon: Search },
  { key: 'events', label: 'Events', icon: CalendarCheck },
  { key: 'payments', label: 'Payments', icon: CreditCard },
  { key: 'uniforms', label: 'Uniforms', icon: Shirt },
  { key: 'profile', label: 'Profile', icon: User },
  { key: 'settings', label: 'Settings', icon: Settings },
];

const VALID_COACH_TABS: CoachTab[] = ['overview', 'team', 'roster', 'requests', 'freeagents', 'events', 'payments', 'uniforms', 'profile', 'settings', 'memberships', 'divisions'];

function getCoachTabFromUrl(): CoachTab {
  const params = new URLSearchParams(window.location.search);
  const tab = params.get('tab') as CoachTab | null;
  return tab && VALID_COACH_TABS.includes(tab) ? tab : 'overview';
}

export default function CoachDashboard({ onUpdate }: { onUpdate: () => void }) {
  const { user, token } = useAuth();
  const { t } = useLanguage();
  const { setUserRole } = useOnboarding();
  const [tab, setTabRaw] = useState<CoachTab>(() => getCoachTabFromUrl());
  const [sidebarOpen, setSidebarOpen] = useState(false);

  // Wrap setTab to also update the URL
  const setTab = (newTab: CoachTab) => {
    setTabRaw(newTab);
    window.history.replaceState({}, '', `?tab=${newTab}`);
  };

  // Handle browser back/forward
  useEffect(() => {
    const onPopState = () => {
      setTabRaw(getCoachTabFromUrl());
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  // Tell onboarding system this is a Coach dashboard
  useEffect(() => {
    requestAnimationFrame(() => setUserRole('COACH'));
  }, [setUserRole]);

  // Multi-team state
  const [teams, setTeams] = useState<Pick<Team, 'id' | 'name' | 'role'>[]>([]);
  const [selectedTeamId, setSelectedTeamId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);

  // Scoped team data
  const [team, setTeam] = useState<Team | null>(null);
  const [teamLoadFailed, setTeamLoadFailed] = useState(false);
  const [pendingJoins, setPendingJoins] = useState<TeamJoinRequest[]>([]);

  // Derive staff role from teams list
  const staffRole = teams.find(t => t.id === selectedTeamId)?.role || '';
  const isHeadCoach = staffRole === 'HEAD_COACH';
  const canManage = isHeadCoach || staffRole === 'TEAM_MANAGER';

  // When tour starts, switch to overview tab so overview-internal data-tour elements exist
  useEffect(() => {
    const handler = () => setTab('overview');
    window.addEventListener('dtached-tour-start', handler);
    return () => window.removeEventListener('dtached-tour-start', handler);
  }, []);

  // Load teams once on mount
  useEffect(() => {
    if (!token) return;
    let cancelled = false;

    const load = async () => {
      try {
        const tms = await api.coach.getMyTeams();
        if (!cancelled) {
          setTeams(tms);
          if (tms.length > 0) setSelectedTeamId(prev => prev || tms[0].id);
        }
      } catch {
        // Fallback for single team backend
        try {
          const t = await api.coach.getMyTeam();
          if (!cancelled) {
            setTeams([t]);
            setSelectedTeamId(t.id);
          }
        } catch (err) { console.warn('Failed to load teams:', (err as Error).message); }
      }
      if (!cancelled) setLoading(false);
    };

    load();
    return () => { cancelled = true; };
  }, [token]);

  // Load selected team data when selectedTeamId changes
  const loadVersion = useRef(0);
  const activeTeamId = useRef<number | null>(null);
  const loadSelectedTeamData = useCallback(async () => {
    // An approval can finish after the coach switches teams.
    if (!selectedTeamId || !token || activeTeamId.current !== selectedTeamId) return;
    setTeamLoadFailed(false);
    const version = ++loadVersion.current;
    const isCurrent = () => activeTeamId.current === selectedTeamId && version === loadVersion.current;
    try {
      const teamData = await api.coach.getMyTeamById(selectedTeamId);
      if (!isCurrent()) return;
      if (teamData?.id !== selectedTeamId) {
        setTeamLoadFailed(true);
        return;
      }
      setTeam(teamData);

      const reqData = await api.coach.getTeamRequests(selectedTeamId);
      if (isCurrent()) setPendingJoins(reqData);
    } catch {
      if (isCurrent()) setTeamLoadFailed(true);
    }
  }, [selectedTeamId, token]);

  useEffect(() => {
    activeTeamId.current = selectedTeamId;
    loadSelectedTeamData();
    return () => {
      activeTeamId.current = null;
    };
  }, [loadSelectedTeamData, selectedTeamId]);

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
              <span className="bg-yellow-500/10 text-yellow-500 border border-yellow-500/20 px-2 py-0.5 rounded-full text-4xs font-black uppercase tracking-widest shrink-0">
                {formatRole(user?.role)}
              </span>
            </div>
            {teams.length > 1 ? (
              <div className="relative mt-1 group">
                <select
                  value={selectedTeamId || ''}
                  onChange={(e) => {
                    const nextId = Number(e.target.value);
                    if (selectedTeamId === nextId) return;
                    setTeamLoadFailed(false);
                    setTeam(null);
                    setPendingJoins([]);
                    setSelectedTeamId(nextId);
                    setTab('overview');
                  }}
                  aria-label={t('coach.dashboard.team_selector_label')}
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

        {/* Notification — shared bell component */}
        <span data-tour="coach-notifications" className="shrink-0"><NotificationBell /></span>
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
                ...(canManage ? [{ key: 'memberships' as CoachTab, label: t('coach.approvals'), icon: UserCheck }] : []),
                { key: 'divisions' as CoachTab, label: t('coach.divisions'), icon: Grid3X3 },
                { key: 'freeagents' as CoachTab, label: t('coach.free_agents'), icon: Search },
              ],
            }, {
              label: t('coach.operations'),
              items: [
                { key: 'events' as CoachTab, label: t('coach.events'), icon: CalendarCheck },
                { key: 'payments' as CoachTab, label: t('coach.payments'), icon: CreditCard },
                { key: 'uniforms' as CoachTab, label: t('uniform.tab.label'), icon: Shirt },
              ],
            }, {
              label: t('coach.account'),
              items: [
                { key: 'profile' as CoachTab, label: t('coach.profile'), icon: User },
                { key: 'settings' as CoachTab, label: t('coach.settings'), icon: Settings },
              ],
            }].map((group, gi) => (
              <div key={gi}>
                {group.label && (
                  <p className="text-4xs font-black text-zinc-600 uppercase tracking-[0.2em] px-3 mb-2">{group.label}</p>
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
                          <span className="px-1.5 py-0.5 bg-yellow-500/20 text-yellow-500 text-5xs font-black rounded-full min-w-4.5 text-center">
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
        <div className="flex-1 min-w-0 bg-zinc-900 border border-zinc-800 rounded-3xl p-4 md:p-8 pb-24 lg:pb-8 min-h-125">
          {teamLoadFailed && (
            <p role="alert" className="mb-4 text-sm text-red-400">
              {t('coach.dashboard.load_error')}
              <button className="ml-3 underline" onClick={loadSelectedTeamData}>{t('common.retry')}</button>
            </p>
          )}
          {!team && !teamLoadFailed && (
            <p role="status" className="py-12 text-center text-zinc-400">{t('common.loading')}</p>
          )}
          {team && team.id === selectedTeamId && (
            <React.Fragment key={team.id}>
              {tab === 'overview' && (staffRole === 'TEAM_MANAGER'
                ? <ManagerOverviewTab team={team} onNavigate={setTab} />
                : <OverviewTab team={team} pendingJoins={pendingJoins} onNavigate={setTab} />
              )}
              {tab === 'team' && <TeamTab team={team} onUpdate={loadSelectedTeamData} />}
              {tab === 'roster' && <RosterTab team={team} onUpdate={loadSelectedTeamData} onNavigate={setTab} />}
              {tab === 'requests' && <RequestsTab team={team} pendingJoins={pendingJoins} onUpdate={loadSelectedTeamData} onNavigate={setTab} isHeadCoach={isHeadCoach} />}
              {tab === 'memberships' && canManage && selectedTeamId && <MembershipApprovals key={selectedTeamId} teamId={selectedTeamId} onUpdate={loadSelectedTeamData} />}
              {tab === 'divisions' && selectedTeamId && <DivisionManager teamId={selectedTeamId} staffRole={staffRole} />}
              {tab === 'freeagents' && <FreeAgentsTab team={team} />}
              {tab === 'events' && <EventsTab team={team} />}
              {tab === 'payments' && <PaymentsTab team={team} />}
              {tab === 'uniforms' && selectedTeamId && (
                <UniformsTab
                  teamId={selectedTeamId}
                  teamLogoUrl={team?.logoUrl ?? team?.logo ?? null}
                  isHeadCoach={isHeadCoach}
                />
              )}
              {tab === 'profile' && <CoachProfileTab team={team} onNavigate={setTab} />}
              {tab === 'settings' && <SettingsTab key={selectedTeamId} team={team} canManage={canManage} />}
            </React.Fragment>
          )}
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
          ...(canManage ? [{ key: 'memberships', label: t('coach.approvals'), icon: UserCheck }] : []),
          { key: 'divisions', label: t('coach.divisions'), icon: Grid3X3 },
          { key: 'freeagents', label: t('coach.free_agents'), icon: Search },
          { key: 'payments', label: t('coach.payments'), icon: CreditCard },
          { key: 'profile', label: t('coach.profile'), icon: User },
          { key: 'settings', label: t('coach.settings'), icon: Settings },
        ]}
        moreLabel={t('coach.system') || 'More'}
      />
    </div>
  );
}

