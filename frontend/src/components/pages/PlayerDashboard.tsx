import React, { useState, useEffect } from 'react';
import type { Player, Team, TeamJoinRequest, Payment, EventRegistration, PaymentTier } from '../../types';
import { Users, Calendar, CreditCard, Bell, Settings, Hash, Sparkles, LayoutDashboard, FileSignature, AlertTriangle, User } from 'lucide-react';
import { cn } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API } from '../../lib/api';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';

import TeamSwitcher from '../shared/TeamSwitcher';
import PendingInvites from '../shared/PendingInvites';
import MobileTabBar from '../shared/MobileTabBar';

import PlayerHomeTab from '../player/PlayerHomeTab';
import PlayerTeamTab from '../player/PlayerTeamTab';
import PlayerEventsTab from '../player/PlayerEventsTab';
import PlayerPaymentsTab from '../player/PlayerPaymentsTab';
import PlayerNotificationsTab from '../player/PlayerNotificationsTab';
import PlayerSettingsTab from '../player/PlayerSettingsTab';

type Tab = 'home' | 'team' | 'events' | 'payments' | 'notifications' | 'settings';

export default function PlayerDashboard() {
  const { user, token } = useAuth();
  const { t } = useLanguage();
  const { setUserRole } = useOnboarding();
  const [activeTab, setActiveTab] = useState<Tab>('home');
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [selectedTeamId, setSelectedTeamId] = useState<number | null>(null);
  const [activeTeamName, setActiveTeamName] = useState<string>('');

  const NAV_GROUPS = [
    {
      label: '',
      items: [{ key: 'home' as Tab, label: t('player.tab.home'), icon: LayoutDashboard }],
    },
    {
      label: t('player.nav_activity') || 'Activity',
      items: [
        { key: 'team' as Tab, label: t('player.tab.team'), icon: Users },
        { key: 'events' as Tab, label: t('player.tab.events'), icon: Calendar },
      ],
    },
    {
      label: t('player.nav_account') || 'Account',
      items: [
        { key: 'payments' as Tab, label: t('player.tab.payments'), icon: CreditCard },
        { key: 'settings' as Tab, label: t('player.tab.settings'), icon: Settings },
      ],
    },
  ];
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
    return () => {
      cancelled = true;
    };
  }, [token, refreshKey]);

  // ── Payment success detection ──
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    if (params.get('payment') === 'success') {
      // Clean the URL immediately
      window.history.replaceState({}, '', window.location.pathname);
      setPaymentSuccess(true);
      setActiveTab('home');
      // Poll to pick up the webhook update (may take a second)
      let attempts = 0;
      const poll = setInterval(async () => {
        attempts++;
        try {
          const res = await fetch(`${API}/players/me`, { headers: { Authorization: `Bearer ${token}` } });
          if (res.ok) {
            const data = await res.json();
            if (data.isVerified || data.isVerified) {
              clearInterval(poll);
              setRefreshKey(k => k + 1);
            }
          }
        } catch (err) { console.warn('Failed to poll verification status:', (err as Error).message); }
        if (attempts >= 10) clearInterval(poll); // stop after ~10s
      }, 1000);
      // Auto-dismiss success banner after 8s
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

  const refreshDashboard = () => {
    setRefreshKey((key) => key + 1);
  };

  if (loading && !paymentSuccess) {
    return (
      <div className="flex justify-center py-12">
        <div className="w-8 h-8 border-4 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  if (!player) {
    return <ProfileSetupForm onComplete={() => setRefreshKey(k => k + 1)} />;
  }

  // Dynamically set the onboarding role based on team status
  const playerTeamName = player.teamName;
  const effectiveRole = playerTeamName ? 'PLAYER_TEAM' : 'PLAYER_FREE_AGENT';
  // Use requestAnimationFrame to defer state update out of render
  requestAnimationFrame(() => setUserRole(effectiveRole));

  return (
    <div className="space-y-6">
      {/* Payment Success Banner */}
      {paymentSuccess && (
        <div className="relative overflow-hidden bg-gradient-to-r from-green-500/20 via-green-500/10 to-green-500/20 border border-green-500/30 rounded-2xl p-5 animate-pulse">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 bg-green-500/20 rounded-xl flex items-center justify-center">
              <Sparkles className="w-5 h-5 text-green-400" />
            </div>
            <div>
              <p className="text-green-400 font-black text-sm uppercase tracking-wider">{t('player.payment_success_title') || 'Payment Successful!'}</p>
              <p className="text-green-300/70 text-xs mt-0.5">{t('player.payment_success_desc') || 'Your Player Card is being activated. This may take a moment...'}</p>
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

      {/* Header Overview */}
      <div data-tour="player-header" className="flex items-center gap-3 md:gap-4 bg-zinc-900 p-3 md:p-6 rounded-3xl border border-zinc-800">
        <div className="w-10 h-10 md:w-14 md:h-14 rounded-xl md:rounded-2xl bg-zinc-800 overflow-hidden border-2 border-yellow-500/20 shrink-0">
          {user?.photoUrl || player.photoUrl ? (
            <img
              src={user?.photoUrl || player.photoUrl}
              className="w-full h-full object-cover"
              alt="Profile"
            />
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
              title="Click to copy Player Tag"
              className="group flex items-center gap-1 bg-zinc-800 hover:bg-zinc-700 text-zinc-300 px-2 py-0.5 rounded-lg transition-colors cursor-pointer"
            >
              <Hash className="w-3 h-3 text-yellow-500" />
              <span className="text-[9px] md:text-[10px] font-mono font-bold uppercase tracking-wider">
                {player.playerTag || 'NO-TAG'}
              </span>
            </button>
            <span className={`text-[9px] md:text-[10px] px-2 py-0.5 rounded-lg font-black uppercase tracking-wider flex items-center gap-1 ${
              player.teamName ? 'bg-blue-500/10 text-blue-400' : 'bg-orange-500/10 text-orange-400'
            }`}>
              {player.teamName && teamDetails?.logo ? (
                <img src={teamDetails.logo} alt="" className="w-3 h-3 rounded-sm object-cover" referrerPolicy="no-referrer" />
              ) : null}
              {player.teamName ? t('player.on_team') : t('player.free_agent')}
            </span>
          </div>
        </div>

        {/* Right side: Team Switcher + Bell */}
        <div className="flex items-center gap-2 shrink-0">
          <div data-tour="player-team-switcher" className="hidden md:block">
            <TeamSwitcher
              selectedTeamId={selectedTeamId}
              onTeamChange={(team) => {
                setSelectedTeamId(team.teamId);
                setActiveTeamName(team.teamName);
              }}
            />
          </div>
          <button
            onClick={() => setActiveTab('notifications')}
            className="w-8 h-8 md:w-10 md:h-10 flex items-center justify-center bg-zinc-800 rounded-xl hover:bg-zinc-700 transition-colors border border-zinc-700"
            title="Notifications"
          >
            <Bell className={`w-4 h-4 md:w-5 md:h-5 ${activeTab === 'notifications' ? 'text-yellow-500' : 'text-zinc-400'}`} />
          </button>

        </div>
      </div>

      {/* Mobile Team Switcher */}
      <div data-tour="player-team-switcher-mobile" className="md:hidden bg-zinc-900/50 p-3 rounded-2xl border border-zinc-800">
        <TeamSwitcher
          selectedTeamId={selectedTeamId}
          onTeamChange={(team) => {
            setSelectedTeamId(team.teamId);
            setActiveTeamName(team.teamName);
          }}
        />
      </div>

      {/* Sidebar (desktop) + Content */}
      <div className="flex gap-6">
        {/* Desktop sidebar — hidden on mobile */}
        <aside className="hidden lg:flex sticky top-0 z-auto h-[calc(100vh-73px)] w-56 bg-zinc-900 border border-zinc-800 rounded-3xl flex-col py-4">
          <nav className="flex-1 overflow-y-auto px-3 space-y-5 mt-2">
            {NAV_GROUPS.map((group, gi) => (
              <div key={gi}>
                {group.label && (
                  <p className="text-[9px] font-black text-zinc-600 uppercase tracking-[0.2em] px-3 mb-2">{group.label}</p>
                )}
                <div className="space-y-0.5">
                  {group.items.map((item) => {
                    const active = activeTab === item.key;
                    return (
                      <button
                        key={item.key}
                        data-tour={`player-${item.key}`}
                        onClick={() => setActiveTab(item.key)}
                        className={cn(
                          "w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-bold transition-all",
                          active
                            ? "bg-yellow-500/10 text-yellow-500 border border-yellow-500/20"
                            : "text-zinc-500 hover:text-white hover:bg-zinc-800/50 border border-transparent"
                        )}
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
                onNavigate={setActiveTab}
              />
            </div>
          )}
          {activeTab === 'team' && <PlayerTeamTab player={player} teamDetails={teamDetails} teamRequests={teamRequests} />}
          {activeTab === 'events' && <PlayerEventsTab player={player} registrations={registrations} token={token} />}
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
          {activeTab === 'notifications' && (
            <PlayerNotificationsTab
              player={player}
              teamRequests={teamRequests}
              registrations={registrations}
              payments={payments}
            />
          )}
          {activeTab === 'settings' && <PlayerSettingsTab player={player} token={token} onRefresh={refreshDashboard} onNavigate={(tab: string) => setActiveTab(tab as Tab)} />}
        </div>
      </div>

      {/* Mobile Bottom Tab Bar */}
      <MobileTabBar
        tabs={[
          { key: 'home', label: t('player.tab.home'), icon: LayoutDashboard },
          { key: 'team', label: t('player.tab.team'), icon: Users },
          { key: 'events', label: t('player.tab.events'), icon: Calendar },
          { key: 'payments', label: t('player.tab.payments'), icon: CreditCard },
          { key: 'settings', label: t('player.tab.settings'), icon: Settings },
        ]}
        activeTab={activeTab}
        onTabChange={(key) => setActiveTab(key as Tab)}
      />
    </div>
  );
}

// ----------------------------------------------------------------------------
// PROFILE SETUP (shown once for new players with no profile)
// ----------------------------------------------------------------------------

const SETUP_POSITIONS = ['QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'P', 'ATH'];

function ProfileSetupForm({ onComplete }: { onComplete: () => void }) {
  const { t } = useLanguage();
  const { user, token } = useAuth();
  const [form, setForm] = useState({
    firstName: user?.firstName || '',
    lastName: user?.lastName || '',
    dob: '',
    gender: '',
    position: '',
    height: '',
    weight: '',
    city: '',
    province: '',
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const isValid = form.firstName && form.lastName && form.dob && form.gender && form.position;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!isValid || !token) return;
    setSaving(true);
    setError('');
    try {
      const res = await fetch(`${API}/players/register`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify(form),
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || data.error || 'Failed to create profile');
      }
      onComplete();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Something went wrong');
    } finally {
      setSaving(false);
    }
  };

  const inputClass = "w-full bg-zinc-900 border border-zinc-800 p-3.5 rounded-xl text-white text-sm placeholder:text-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors";
  const selectClass = (val: string) => cn(inputClass, val ? 'text-white' : 'text-zinc-600');

  return (
    <div className="max-w-lg mx-auto">
      <div className="text-center mb-8">
        <div className="w-16 h-16 bg-yellow-500/10 border border-yellow-500/20 rounded-2xl flex items-center justify-center mx-auto mb-4">
          <User className="w-8 h-8 text-yellow-500" />
        </div>
        <h2 className="text-2xl font-black text-white italic uppercase tracking-tighter">Set Up Your Profile</h2>
        <p className="text-sm text-zinc-500 mt-2">Fill in the basics to unlock your player dashboard.</p>
      </div>

      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-2 gap-3">
          <input placeholder="First Name *" className={inputClass} value={form.firstName} onChange={e => setForm({ ...form, firstName: e.target.value })} />
          <input placeholder="Last Name *" className={inputClass} value={form.lastName} onChange={e => setForm({ ...form, lastName: e.target.value })} />
        </div>

        <div className="grid grid-cols-2 gap-3">
          <input
            type={form.dob ? 'date' : 'text'}
            placeholder="Date of Birth *"
            onFocus={e => { e.target.type = 'date'; }}
            onBlur={e => { if (!e.target.value) e.target.type = 'text'; }}
            className={cn(inputClass, form.dob ? 'text-white' : 'text-zinc-600')}
            value={form.dob}
            onChange={e => setForm({ ...form, dob: e.target.value })}
          />
          <select className={selectClass(form.gender)} value={form.gender} onChange={e => setForm({ ...form, gender: e.target.value })}>
            <option value="" disabled>{t('form.gender')} *</option>
            <option value="Male">{t('form.male')}</option>
            <option value="Female">{t('form.female')}</option>
          </select>
        </div>

        <select className={selectClass(form.position)} value={form.position} onChange={e => setForm({ ...form, position: e.target.value })}>
          <option value="" disabled>{t('form.position')} *</option>
          {SETUP_POSITIONS.map(p => <option key={p} value={p}>{p}</option>)}
        </select>

        <div className="grid grid-cols-2 gap-3">
          <select className={selectClass(form.height)} value={form.height} onChange={e => setForm({ ...form, height: e.target.value })}>
            <option value="" disabled>Height (optional)</option>
            {Array.from({ length: 37 }, (_, i) => { const feet = Math.floor((i + 48) / 12); const inches = (i + 48) % 12; const val = `${feet}'${inches}"`; return <option key={val} value={val}>{val}</option>; })}
          </select>
          <select className={selectClass(form.weight)} value={form.weight} onChange={e => setForm({ ...form, weight: e.target.value })}>
            <option value="" disabled>Weight (optional)</option>
            {Array.from({ length: 55 }, (_, i) => { const lbs = 80 + i * 5; const val = `${lbs} lbs`; return <option key={val} value={val}>{val}</option>; })}
          </select>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <input placeholder="City (optional)" className={inputClass} value={form.city} onChange={e => setForm({ ...form, city: e.target.value })} />
          <input placeholder="Province (optional)" className={inputClass} value={form.province} onChange={e => setForm({ ...form, province: e.target.value })} />
        </div>

        {error && (
          <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400">
            <AlertTriangle className="w-4 h-4 shrink-0" />
            {error}
          </div>
        )}

        <button
          type="submit"
          disabled={!isValid || saving}
          className={cn(
            "w-full py-4 font-black text-sm uppercase tracking-widest rounded-xl transition-all",
            isValid ? "bg-yellow-500 text-black hover:bg-yellow-400" : "bg-zinc-800 text-zinc-600 cursor-not-allowed"
          )}
        >
          {saving ? 'Creating Profile...' : 'Create Profile'}
        </button>
      </form>
    </div>
  );
}
