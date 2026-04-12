import React, { useState, useEffect } from 'react';
import type { Player, Team, TeamJoinRequest, Payment, EventRegistration, PaymentTier } from '../../types';
import { Users, CreditCard, Settings, Hash, Sparkles, LayoutDashboard, FileSignature, User } from 'lucide-react';
import { cn } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API } from '../../lib/api';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';

import TeamSwitcher from '../shared/TeamSwitcher';
import NotificationBell from '../layout/NotificationBell';
import PendingInvites from '../shared/PendingInvites';
import MobileTabBar from '../shared/MobileTabBar';

import PlayerHomeTab from '../player/PlayerHomeTab';
import PlayerTeamTab from '../player/PlayerTeamTab';
import PlayerPaymentsTab from '../player/PlayerPaymentsTab';
import PlayerSettingsTab from '../player/PlayerSettingsTab';
import ProfileSetupWizard from '../player/ProfileSetupWizard';

// ─── 4 tabs: Home, Team (includes events), Payments, Settings ────────────────
type Tab = 'home' | 'team' | 'payments' | 'settings';

export default function PlayerDashboard() {
  const { user, token } = useAuth();
  const { t } = useLanguage();
  const { setUserRole } = useOnboarding();
  const [activeTab, setActiveTab] = useState<Tab>('home');
  const [selectedTeamId, setSelectedTeamId] = useState<number | null>(null);
  const [activeTeamName, setActiveTeamName] = useState<string>('');

  const [player, setPlayer] = useState<Player | null>(null);
  const [teamDetails, setTeamDetails] = useState<Team | null>(null);
  const [teamRequests, setTeamRequests] = useState<TeamJoinRequest[]>([]);
  const [payments, setPayments] = useState<Payment[]>([]);
  const [registrations, setRegistrations] = useState<EventRegistration[]>([]);
  const [pricingTiers, setPricingTiers] = useState<PaymentTier[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshKey, setRefreshKey] = useState(0);
  const [paymentSuccess, setPaymentSuccess] = useState(false);

  useEffect(() => {
    if (!token) return;
    let cancelled = false;

    const loadDashboard = async () => {
      setLoading(true);
      try {
        const playerRes = await fetch(`${API}/players/me`, { headers: { Authorization: `Bearer ${token}` } });
        const playerData = playerRes.ok ? await playerRes.json() : null;

        const [requestsRes, paymentsRes, regsRes, tiersRes] = await Promise.all([
          fetch(`${API}/my/requests`, { headers: { Authorization: `Bearer ${token}` } }),
          fetch(`${API}/payments/my`, { headers: { Authorization: `Bearer ${token}` } }),
          fetch(`${API}/events/my-registrations`, { headers: { Authorization: `Bearer ${token}` } }),
          fetch(`${API}/payments/tiers`),
        ]);

        const requestsData = requestsRes.ok ? await requestsRes.json() : [];
        const paymentsData = paymentsRes.ok ? await paymentsRes.json() : [];
        const registrationsData = regsRes.ok ? await regsRes.json() : [];
        const tiersData = tiersRes.ok ? await tiersRes.json() : [];

        let teamData = null;
        const teamName = playerData?.teamName;
        if (teamName) {
          const teamRes = await fetch(`${API}/players/my-team`, { headers: { Authorization: `Bearer ${token}` } });
          teamData = teamRes.ok ? await teamRes.json() : null;
        }

        if (cancelled) return;
        setPlayer(playerData);
        setTeamDetails(teamData);
        setTeamRequests(requestsData);
        setPayments(paymentsData);
        setRegistrations(registrationsData);
        setPricingTiers(Array.isArray(tiersData) ? tiersData : []);
      } catch {
        if (cancelled) return;
      } finally {
        if (!cancelled) setLoading(false);
      }
    };

    loadDashboard();
    return () => { cancelled = true; };
  }, [token, refreshKey]);

  // ── Payment success detection ──
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    if (params.get('payment') === 'success') {
      window.history.replaceState({}, '', window.location.pathname);
      setPaymentSuccess(true);
      setActiveTab('home');
      let attempts = 0;
      const poll = setInterval(async () => {
        attempts++;
        try {
          const res = await fetch(`${API}/players/me`, { headers: { Authorization: `Bearer ${token}` } });
          if (res.ok) {
            const data = await res.json();
            if (data.isVerified) {
              clearInterval(poll);
              setRefreshKey(k => k + 1);
            }
          }
        } catch (err) { console.warn('Failed to poll verification status:', (err as Error).message); }
        if (attempts >= 10) clearInterval(poll);
      }, 1000);
      setTimeout(() => setPaymentSuccess(false), 8000);
      return () => clearInterval(poll);
    }
  }, []);

  // ── DocuSign waiver return detection ──
  const [waiverSuccess, setWaiverSuccess] = useState(false);
  const [waiverSignedLocally, setWaiverSignedLocally] = useState(false);
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const docusignEvent = params.get('event');
    if (docusignEvent === 'signing_complete') {
      window.history.replaceState({}, '', window.location.pathname);
      setWaiverSuccess(true);
      setWaiverSignedLocally(true);
      setActiveTab('settings');
      setRefreshKey(k => k + 1);
      setTimeout(() => setWaiverSuccess(false), 8000);
    }
  }, []);

  const refreshDashboard = () => setRefreshKey(k => k + 1);

  // ── Navigation handler: maps legacy 'events' → 'team' ──────────────────────
  const handleNavigate = (tab: string) => {
    if (tab === 'events') {
      setActiveTab('team');
    } else {
      setActiveTab(tab as Tab);
    }
  };

  if (loading && !paymentSuccess) {
    return (
      <div className="flex justify-center py-12">
        <div className="w-8 h-8 border-4 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  if (!player) {
    return <ProfileSetupWizard onComplete={() => setRefreshKey(k => k + 1)} />;
  }

  // Set onboarding role
  const playerTeamName = player.teamName;
  const effectiveRole = playerTeamName ? 'PLAYER_TEAM' : 'PLAYER_FREE_AGENT';
  requestAnimationFrame(() => setUserRole(effectiveRole));

  return (
    <div className="space-y-4 pb-20">
      {/* Payment Success Banner */}
      {paymentSuccess && (
        <div className="relative overflow-hidden bg-gradient-to-r from-green-500/20 via-green-500/10 to-green-500/20 border border-green-500/30 rounded-2xl p-5 animate-pulse">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 bg-green-500/20 rounded-xl flex items-center justify-center">
              <Sparkles className="w-5 h-5 text-green-400" />
            </div>
            <div>
              <p className="text-green-400 font-black text-sm uppercase tracking-wider">{t('player.payment_success_title') || 'Payment Successful!'}</p>
              <p className="text-green-300/70 text-xs mt-0.5">{t('player.payment_success_desc') || 'Your Player Card is being activated...'}</p>
            </div>
          </div>
          <button onClick={() => setPaymentSuccess(false)} className="absolute top-3 right-3 text-green-500/50 hover:text-green-400 transition-colors">&#x2715;</button>
        </div>
      )}
      {waiverSuccess && (
        <div className="relative overflow-hidden bg-gradient-to-r from-green-500/20 via-green-500/10 to-green-500/20 border border-green-500/30 rounded-2xl p-5 animate-pulse">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 bg-green-500/20 rounded-xl flex items-center justify-center">
              <FileSignature className="w-5 h-5 text-green-400" />
            </div>
            <div>
              <p className="text-green-400 font-black text-sm uppercase tracking-wider">Medical Waiver Signed!</p>
              <p className="text-green-300/70 text-xs mt-0.5">Your medical waiver and liability release have been completed.</p>
            </div>
          </div>
          <button onClick={() => setWaiverSuccess(false)} className="absolute top-3 right-3 text-green-500/50 hover:text-green-400 transition-colors">&#x2715;</button>
        </div>
      )}

      {/* ─── Player Header ─────────────────────────────────────────────────── */}
      <div data-tour="player-header" className="flex items-center gap-3 md:gap-4 bg-zinc-900 p-3 md:p-6 rounded-3xl border border-zinc-800">
        <div className="w-10 h-10 md:w-14 md:h-14 rounded-xl md:rounded-2xl bg-zinc-800 overflow-hidden border-2 border-yellow-500/20 shrink-0">
          {user?.photoUrl || player.photoUrl ? (
            <img src={user?.photoUrl || player.photoUrl} className="w-full h-full object-cover" alt="Profile" />
          ) : (
            <div className="w-full h-full flex items-center justify-center bg-zinc-800 text-yellow-500 font-black text-sm md:text-lg">
              {player.firstName?.[0]}{player.lastName?.[0]}
            </div>
          )}
        </div>
        <div className="flex-1 min-w-0">
          <h2 className="text-lg md:text-2xl font-black text-white tracking-tighter italic uppercase truncate">
            {player.name || `${player.firstName} ${player.lastName}`}
          </h2>
          <div className="flex items-center gap-1.5 md:gap-2 mt-0.5 md:mt-1">
            <button
              onClick={(e) => {
                const tag = player.playerTag || 'NO-TAG';
                navigator.clipboard.writeText(tag);
                const btn = e.currentTarget;
                btn.classList.add('ring-2', 'ring-green-500');
                setTimeout(() => btn.classList.remove('ring-2', 'ring-green-500'), 1200);
              }}
              title="Copy Player Tag"
              className="group flex items-center gap-1 bg-zinc-800 hover:bg-zinc-700 text-zinc-300 px-2 py-0.5 rounded-lg transition-colors"
            >
              <Hash className="w-3 h-3 text-yellow-500" />
              <span className="text-[9px] md:text-[10px] font-mono font-bold uppercase tracking-wider">
                {player.playerTag || 'NO-TAG'}
              </span>
            </button>
            <span className={cn(
              'text-[9px] md:text-[10px] px-2 py-0.5 rounded-lg font-black uppercase tracking-wider flex items-center gap-1',
              player.teamName ? 'bg-blue-500/10 text-blue-400' : 'bg-orange-500/10 text-orange-400'
            )}>
              {player.teamName && teamDetails?.logo ? (
                <img src={teamDetails.logo} alt="" className="w-3 h-3 rounded-sm object-cover" referrerPolicy="no-referrer" />
              ) : null}
              {player.teamName ? t('player.on_team') : t('player.free_agent')}
            </span>
          </div>
        </div>
        <div className="flex items-center gap-2 shrink-0">
          <div data-tour="player-team-switcher" className="hidden md:block">
            <TeamSwitcher
              selectedTeamId={selectedTeamId}
              onTeamChange={(team) => { setSelectedTeamId(team.teamId); setActiveTeamName(team.teamName); }}
            />
          </div>
          <span data-tour="player-notifications">
            <NotificationBell />
          </span>
        </div>
      </div>

      {/* Mobile Team Switcher */}
      <div data-tour="player-team-switcher-mobile" className="md:hidden bg-zinc-900/50 p-3 rounded-2xl border border-zinc-800">
        <TeamSwitcher
          selectedTeamId={selectedTeamId}
          onTeamChange={(team) => { setSelectedTeamId(team.teamId); setActiveTeamName(team.teamName); }}
        />
      </div>

      {/* ─── Sidebar + Content ─────────────────────────────────────────────── */}
      <div className="flex gap-6">
        {/* Desktop sidebar */}
        <aside className="hidden lg:flex sticky top-0 z-auto h-[calc(100vh-73px)] w-56 bg-zinc-900 border border-zinc-800 rounded-3xl flex-col py-4">
          <nav className="flex-1 overflow-y-auto px-3 space-y-5 mt-2">
            {([
              { key: 'home' as Tab, label: t('player.tab.home'), icon: LayoutDashboard },
              { key: 'team' as Tab, label: t('player.tab.team'), icon: Users },
              { key: 'payments' as Tab, label: t('player.tab.payments'), icon: CreditCard },
              { key: 'settings' as Tab, label: t('player.tab.settings'), icon: Settings },
            ]).map((item, ii) => {
              const active = activeTab === item.key;
              return (
                <button
                  key={item.key}
                  data-tour={`player-${item.key}`}
                  onClick={() => setActiveTab(item.key)}
                  className={cn(
                    'w-full flex items-center gap-2.5 px-3 py-2 rounded-r-xl text-xs font-bold transition-all',
                    active
                      ? 'border-l-2 border-l-yellow-500 bg-zinc-800/70 text-white'
                      : 'text-zinc-500 hover:text-white hover:bg-zinc-800/50 border-l-2 border-l-transparent'
                  )}
                  style={{ animationDelay: `${ii * 60}ms` }}
                >
                  <item.icon className={cn('w-4 h-4 shrink-0', active && 'text-yellow-500')} />
                  <span className="flex-1 text-left truncate">{item.label}</span>
                </button>
              );
            })}
          </nav>
        </aside>

        {/* Content */}
        <div className="flex-1 min-w-0 bg-zinc-900 border border-zinc-800 rounded-3xl p-4 md:p-8 pb-24 lg:pb-8">
          {activeTab === 'home' && (
            <div className="space-y-6">
              <PendingInvites />
              <PlayerHomeTab
                player={player}
                teamRequests={teamRequests}
                registrations={registrations}
                pricingTiers={pricingTiers}
                teamDetails={teamDetails}
                onNavigate={handleNavigate}
              />
            </div>
          )}
          {activeTab === 'team' && (
            <PlayerTeamTab
              player={player}
              teamDetails={teamDetails}
              teamRequests={teamRequests}
              registrations={registrations}
            />
          )}
          {activeTab === 'payments' && (
            <PlayerPaymentsTab
              player={player}
              token={token}
              payments={payments}
              pricingTiers={pricingTiers}
              registrations={registrations}
              onRefresh={refreshDashboard}
            />
          )}
          {activeTab === 'settings' && (
            <PlayerSettingsTab
              player={player}
              token={token}
              teamDetails={teamDetails}
              onRefresh={refreshDashboard}
              onNavigate={handleNavigate}
            />
          )}
        </div>
      </div>

      {/* ─── Mobile Bottom Tab Bar ─────────────────────────────────────────── */}
      <MobileTabBar
        tabs={[
          { key: 'home', label: t('player.tab.home'), icon: LayoutDashboard },
          { key: 'team', label: t('player.tab.team'), icon: Users },
          { key: 'payments', label: t('player.tab.payments'), icon: CreditCard },
          { key: 'settings', label: t('player.tab.settings'), icon: Settings },
        ]}
        activeTab={activeTab}
        onTabChange={(key) => setActiveTab(key as Tab)}
      />
    </div>
  );
}

