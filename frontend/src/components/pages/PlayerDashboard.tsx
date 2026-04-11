import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import type { Player, Team, TeamJoinRequest, Payment, EventRegistration, PaymentTier } from '../../types';
import { Home, Users, Calendar, CreditCard, Bell, Settings, Shield, AlertTriangle, CheckCircle, Info, Lock, Unlock, Camera, Save, User, Mail, MapPin, Ruler, Weight, Hash, Plus, ArrowRight, Sparkles, Menu, X, LayoutDashboard, FileSignature, type LucideIcon } from 'lucide-react';
import { cn, formatRole } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API, uploadImage } from '../../lib/api';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';

import DigitalPlayerCard from '../player/DigitalPlayerCard';
import SecuritySettings from '../shared/SecuritySettings';
import TeamSwitcher from '../shared/TeamSwitcher';
import PendingInvites from '../shared/PendingInvites';
import MobileTabBar from '../shared/MobileTabBar';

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
          <button onClick={() => setPaymentSuccess(false)} className="absolute top-3 right-3 text-green-500/50 hover:text-green-400 transition-colors">✕</button>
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
          <button onClick={() => setWaiverSuccess(false)} className="absolute top-3 right-3 text-green-500/50 hover:text-green-400 transition-colors">✕</button>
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
              <HomeTab
                player={player}
                teamRequests={teamRequests}
                registrations={registrations}
                pricingTiers={pricingTiers}
                teamDetails={teamDetails}
                onNavigate={setActiveTab}
              />
            </div>
          )}
          {activeTab === 'team' && <TeamTab player={player} teamDetails={teamDetails} teamRequests={teamRequests} />}
          {activeTab === 'events' && <EventsTab registrations={registrations} token={token} />}
          {activeTab === 'payments' && (
            <PaymentsTab
              player={player}
              token={token}
              payments={payments}
              pricingTiers={pricingTiers}
              registrations={registrations}
              onRefresh={refreshDashboard}
            />
          )}
          {activeTab === 'notifications' && (
            <NotificationsTab
              player={player}
              teamRequests={teamRequests}
              registrations={registrations}
              payments={payments}
            />
          )}
          {activeTab === 'settings' && <SettingsTab player={player} token={token} onRefresh={refreshDashboard} onNavigate={(tab: string) => setActiveTab(tab as Tab)} />}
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
// TABS
// ----------------------------------------------------------------------------

function HomeTab({ player, teamRequests, registrations, pricingTiers, teamDetails, onNavigate }: { player: Player; teamRequests: TeamJoinRequest[]; registrations: EventRegistration[]; pricingTiers: PaymentTier[]; teamDetails: Team | null; onNavigate: (tab: string) => void }) {
  const { t } = useLanguage();
  const isVerified = player.isVerified;
  const teamName = player.teamName;
  const hasRegistrations = registrations.length > 0;
  const pendingRequests = teamRequests.filter((request: TeamJoinRequest) => (request.status || '').toUpperCase() === 'PENDING');
  const hasPhoto = !!(player.photoUrl || player.photo);

  // Profile field completeness (excludes bio & highlight video)
  const profileFields = [
    player.firstName,
    player.lastName,
    player.position,
    player.height,
    player.weight,
    player.city,
    player.provinceState || player.province,
    player.number || player.jerseyNumber,
    player.dob,
    player.gender,
  ];
  const profileComplete = profileFields.every(f => !!f);

  // Profile completion
  const completionChecks = [
    { label: t('player.check_team') || 'Team joined', done: !!teamName },
    { label: t('player.check_verified') || 'Card verified', done: !!isVerified },
    { label: t('player.check_photo') || 'Photo uploaded', done: hasPhoto },
    { label: t('player.check_profile') || 'Profile complete', done: profileComplete },
    { label: t('player.check_event') || 'Event registered', done: hasRegistrations },
  ];
  const completionPct = Math.round((completionChecks.filter(c => c.done).length / completionChecks.length) * 100);

  // Next-step actions — only show what's incomplete
  const nextSteps = [
    !isVerified && {
      icon: Shield,
      title: t('player.next_activate') || 'Activate Card',
      desc: t('player.next_activate_desc') || 'Complete payment to verify your player card.',
      color: 'amber' as const,
      action: () => onNavigate('payments'),
    },
    !teamName && {
      icon: Users,
      title: t('player.next_join') || 'Join a Team',
      desc: t('player.next_join_desc') || 'Use an invite code or browse available teams.',
      color: 'blue' as const,
      action: () => onNavigate('team'),
    },
    !hasPhoto && {
      icon: Camera,
      title: t('player.next_photo') || 'Add Photo',
      desc: t('player.next_photo_desc') || 'Upload a profile photo for your player card.',
      color: 'yellow' as const,
      action: () => onNavigate('settings'),
    },
    !profileComplete && {
      icon: User,
      title: t('player.next_profile') || 'Complete Profile',
      desc: t('player.next_profile_desc') || 'Fill in your details — position, height, weight, city, and more.',
      color: 'green' as const,
      action: () => onNavigate('settings'),
    },
    !hasRegistrations && {
      icon: Calendar,
      title: t('player.next_register') || 'Register for Event',
      desc: t('player.next_register_desc') || 'Sign up for an upcoming event or tournament.',
      color: 'pink' as const,
      action: () => onNavigate('events'),
    },
  ].filter(Boolean) as { icon: React.ElementType; title: string; desc: string; color: 'amber' | 'blue' | 'yellow' | 'pink' | 'green'; action: () => void }[];

  const colorMap = {
    amber: { bg: 'bg-amber-500/8', border: 'border-amber-500/20', text: 'text-amber-400', iconBg: 'bg-amber-500/10' },
    blue: { bg: 'bg-blue-500/8', border: 'border-blue-500/20', text: 'text-blue-400', iconBg: 'bg-blue-500/10' },
    yellow: { bg: 'bg-yellow-500/8', border: 'border-yellow-500/20', text: 'text-yellow-500', iconBg: 'bg-yellow-500/10' },
    pink: { bg: 'bg-pink-500/8', border: 'border-pink-500/20', text: 'text-pink-400', iconBg: 'bg-pink-500/10' },
    green: { bg: 'bg-emerald-500/8', border: 'border-emerald-500/20', text: 'text-emerald-400', iconBg: 'bg-emerald-500/10' },
  };

  return (
    <div className="space-y-8">

      {/* ─── HERO: Player Card ─── */}
      <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }}>
        <div className="flex justify-center">
          <div data-tour="player-card" className="w-full max-w-sm">
            <DigitalPlayerCard
              player={player}
              teamLogoUrl={teamDetails?.logo || teamDetails?.logoUrl}
            />
          </div>
        </div>
      </motion.div>

      {/* ─── STATUS STRIP ─── */}
      <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.06 }}>
        <div className="space-y-3">
          {/* Status indicators — single row */}
          <div className="flex flex-wrap items-center gap-2">
            {/* Team */}
            <div className={cn(
              "flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-[11px] font-bold",
              teamName
                ? "bg-blue-500/8 border-blue-500/20 text-blue-400"
                : "bg-zinc-800/60 border-zinc-700/40 text-zinc-500"
            )}>
              {teamName && teamDetails?.logo ? (
                <img src={teamDetails.logo} alt="" className="w-3.5 h-3.5 rounded-sm object-cover shrink-0" referrerPolicy="no-referrer" />
              ) : (
                <Users className="w-3 h-3 shrink-0" />
              )}
              {teamName || (t('player.free_agent') || 'Free Agent')}
            </div>

            {/* Card Status — only shown when verified (unverified state is covered by Next Steps) */}
            {!!isVerified && (
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-[11px] font-bold bg-green-500/8 border-green-500/20 text-green-400">
                <Shield className="w-3 h-3 shrink-0" />
                {t('player.card_active') || 'Verified'}
              </div>
            )}

            {/* Pending requests */}
            {pendingRequests.length > 0 && (
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg border bg-blue-500/8 border-blue-500/20 text-[11px] font-bold text-blue-400">
                <Bell className="w-3 h-3 shrink-0" />
                {pendingRequests.length} {t('player.pending') || 'pending'}
              </div>
            )}

            {/* Profile completion badge */}
            <div className={cn(
              "flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-[11px] font-bold ml-auto",
              completionPct >= 100
                ? "bg-green-500/8 border-green-500/20 text-green-400"
                : completionPct >= 50
                  ? "bg-yellow-500/8 border-yellow-500/20 text-yellow-500"
                  : "bg-zinc-800 border-zinc-700 text-zinc-400"
            )}>
              <Sparkles className="w-3 h-3 shrink-0" />
              {completionPct}%
            </div>
          </div>

          {/* Thin progress bar */}
          <div className="h-1 bg-zinc-800/80 rounded-full overflow-hidden">
            <motion.div
              initial={{ width: 0 }}
              animate={{ width: `${completionPct}%` }}
              transition={{ duration: 0.8, ease: [0.25, 0.46, 0.45, 0.94] }}
              className={cn(
                "h-full rounded-full",
                completionPct >= 100 ? 'bg-green-500' : completionPct >= 50 ? 'bg-yellow-500' : 'bg-amber-500'
              )}
            />
          </div>
        </div>
      </motion.div>

      {/* ─── NEXT STEPS (only if incomplete items exist) ─── */}
      {nextSteps.length > 0 && (
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.12 }}>
          <div className="space-y-3">
            <h3 className="text-[10px] font-black text-zinc-500 uppercase tracking-[0.2em]">
              {t('player.next_steps') || 'Next Steps'}
            </h3>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              {nextSteps.map((step, i) => {
                const c = colorMap[step.color];
                return (
                  <button
                    key={i}
                    onClick={step.action}
                    className={cn(
                      "flex items-start gap-3 p-4 rounded-xl border text-left transition-all hover:brightness-110 group",
                      c.bg, c.border
                    )}
                  >
                    <div className={cn("w-8 h-8 rounded-lg flex items-center justify-center shrink-0 mt-0.5", c.iconBg)}>
                      <step.icon className={cn("w-4 h-4", c.text)} />
                    </div>
                    <div className="flex-1 min-w-0">
                      <p className={cn("text-xs font-black", c.text)}>{step.title}</p>
                      <p className="text-[10px] text-zinc-500 mt-0.5 leading-relaxed">{step.desc}</p>
                    </div>
                    <ArrowRight className={cn("w-3.5 h-3.5 shrink-0 mt-1 opacity-40 group-hover:opacity-100 transition-opacity", c.text)} />
                  </button>
                );
              })}
            </div>
          </div>
        </motion.div>
      )}

      {/* ─── ALL COMPLETE ─── */}
      {nextSteps.length === 0 && (
        <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ delay: 0.12 }}
          className="flex items-center gap-3 p-4 bg-green-500/5 border border-green-500/20 rounded-xl"
        >
          <div className="w-8 h-8 rounded-lg bg-green-500/10 flex items-center justify-center shrink-0">
            <CheckCircle className="w-4 h-4 text-green-400" />
          </div>
          <div>
            <p className="text-xs font-black text-green-400">{t('player.all_set') || 'You\'re all set!'}</p>
            <p className="text-[10px] text-zinc-500 mt-0.5">{t('player.all_set_desc') || 'Your profile is complete. You\'re ready to compete.'}</p>
          </div>
        </motion.div>
      )}

      {/* ─── QUICK NAV ─── */}
      <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.18 }}>
        <div className="flex flex-wrap gap-2">
          {[
            { label: t('player.profile') || 'Profile', icon: Settings, tab: 'settings' },
            { label: t('common.events') || 'Events', icon: Calendar, tab: 'events' },
            { label: t('common.payments') || 'Payments', icon: CreditCard, tab: 'payments' },
            teamName && { label: t('player.tab.team') || 'Team', icon: Users, tab: 'team' },
          ].filter(Boolean).map(action => action && (
            <button
              key={action.label}
              onClick={() => onNavigate(action.tab)}
              className="flex items-center gap-1.5 px-3 py-2 bg-zinc-800/40 border border-zinc-800/60 rounded-lg text-[11px] font-bold text-zinc-500 hover:text-zinc-300 hover:border-zinc-700 transition-all"
            >
              <action.icon className="w-3 h-3" />
              {action.label}
            </button>
          ))}
        </div>
      </motion.div>
    </div>
  );
}

function TeamTab({ player, teamDetails, teamRequests }: { player: Player; teamDetails: Team | null; teamRequests: TeamJoinRequest[] }) {
  const { t } = useLanguage();
  const teamName = player.teamName;
  const { token } = useAuth();
  const [inviteCode, setInviteCode] = useState('');
  const [joining, setJoining] = useState(false);
  const [joinMsg, setJoinMsg] = useState('');
  const [joinError, setJoinError] = useState('');

  // Division filtering state
  const playerDivision = player.divisionName || player.division || '';
  const [selectedDiv, setSelectedDiv] = useState<string>(playerDivision);

  // Derive divisions from roster
  const allDivisions = React.useMemo(() => {
    if (!teamDetails?.roster) return [];
    return Array.from(new Set(
      teamDetails.roster.map((rp: Player) => rp.divisionName || rp.division).filter(Boolean)
    )) as string[];
  }, [teamDetails?.roster]);

  // Filter roster by division
  const filteredRoster = React.useMemo(() => {
    if (!teamDetails?.roster) return [];
    if (!selectedDiv) return teamDetails.roster;
    return teamDetails.roster.filter((rp: Player) => (rp.divisionName || rp.division) === selectedDiv);
  }, [teamDetails?.roster, selectedDiv]);

  // Staff join via team tag
  const [teamTag, setTeamTag] = useState('');
  const [staffJoining, setStaffJoining] = useState(false);
  const [staffMsg, setStaffMsg] = useState('');
  const [staffError, setStaffError] = useState('');

  const handleJoin = async () => {
    if (!inviteCode.trim() || !token) return;
    setJoining(true);
    setJoinError('');
    setJoinMsg('');
    try {
      const res = await fetch(`${API}/invites/${encodeURIComponent(inviteCode.trim().toUpperCase())}/accept`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || data.error || 'Invalid invite code');
      }
      const data = await res.json();
      setJoinMsg(data.message || 'Joined team!');
    } catch (err: unknown) {
      setJoinError(err instanceof Error ? err.message : 'Failed to join team');
    }
    setJoining(false);
  };

  const handleStaffJoin = async () => {
    if (!teamTag.trim() || !token) return;
    setStaffJoining(true);
    setStaffError('');
    setStaffMsg('');
    try {
      const res = await fetch(`${API}/teams/join-by-tag`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ teamTag: teamTag.trim().toUpperCase() }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || data.error || 'Invalid team tag');
      setStaffMsg(data.message || 'Joined as staff!');
    } catch (err: unknown) {
      setStaffError(err instanceof Error ? err.message : 'Failed to join as staff');
    }
    setStaffJoining(false);
  };

  if (!teamName) {
    return (
      <div className="space-y-6">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.join_team')}</h3>
        <p className="text-sm text-zinc-400">{t('player.not_on_team')}</p>

        {/* Option 1: Player Invite Code */}
        <div className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-6 space-y-4">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.invite_code')}</p>
          <p className="text-xs text-zinc-400">Enter the invite code your coach shared to join a team as a player.</p>
          <div className="flex gap-3">
            <input
              placeholder={t('player.enter_invite')}
              value={inviteCode}
              onChange={e => setInviteCode(e.target.value)}
              onKeyDown={e => e.key === 'Enter' && handleJoin()}
              className="flex-1 bg-zinc-900 border border-zinc-700 px-4 py-3 rounded-xl text-sm text-white font-mono uppercase tracking-widest placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50"
            />
            <button
              onClick={handleJoin}
              disabled={joining || !inviteCode.trim()}
              className="px-6 py-3 bg-yellow-500 text-black font-black text-xs uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50"
            >
              {joining ? t('player.joining') : t('player.join_team_btn')}
            </button>
          </div>

          {joinMsg && (
            <div className="p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-sm text-green-400 font-bold">
              {joinMsg}
            </div>
          )}
          {joinError && (
            <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400">
              <AlertTriangle className="w-4 h-4 shrink-0" /> {joinError}
            </div>
          )}
        </div>

        {/* Divider */}
        <div className="flex items-center gap-4">
          <div className="flex-1 border-t border-zinc-800" />
          <span className="text-[10px] text-zinc-600 uppercase font-bold tracking-widest">or</span>
          <div className="flex-1 border-t border-zinc-800" />
        </div>

        {/* Option 2: Staff Team Tag */}
        <div className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-6 space-y-4">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Staff Team Tag</p>
          <p className="text-xs text-zinc-400">If you're joining as a coach or staff member, enter the <strong className="text-white">Team Tag</strong> shared by the Head Coach.</p>

          <div className="flex items-start gap-2 p-3 bg-amber-500/10 border border-amber-500/20 rounded-xl">
            <AlertTriangle className="w-4 h-4 shrink-0 text-amber-400 mt-0.5" />
            <p className="text-xs text-amber-400">
              <strong>This action is irreversible.</strong> Your account will be upgraded to a coaching role. You will no longer have a player profile.
            </p>
          </div>

          <div className="flex gap-3">
            <input
              placeholder="e.g. DTX-9SYSMG"
              value={teamTag}
              onChange={e => setTeamTag(e.target.value)}
              onKeyDown={e => e.key === 'Enter' && handleStaffJoin()}
              className="flex-1 bg-zinc-900 border border-zinc-700 px-4 py-3 rounded-xl text-sm text-white font-mono uppercase tracking-widest placeholder:text-zinc-600 focus:outline-none focus:border-amber-500/50"
            />
            <button
              onClick={handleStaffJoin}
              disabled={staffJoining || !teamTag.trim()}
              className="px-6 py-3 bg-amber-500 text-zinc-950 font-black text-xs uppercase rounded-xl hover:bg-amber-400 transition-all disabled:opacity-50"
            >
              {staffJoining ? 'Joining...' : 'Join as Staff'}
            </button>
          </div>

          {staffMsg && (
            <div className="p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-sm text-green-400 font-bold">
              {staffMsg}
            </div>
          )}
          {staffError && (
            <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400">
              <AlertTriangle className="w-4 h-4 shrink-0" /> {staffError}
            </div>
          )}
        </div>

        {teamRequests.length > 0 && (
          <div className="p-4 rounded-xl border border-blue-500/20 bg-blue-500/5 text-sm text-blue-400">
            {t('player.pending_requests_check').replace(/^/, `${teamRequests.length} `)}
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.team_roster')}</h3>
      
      <div className="p-5 rounded-2xl shadow-inner bg-zinc-800/20 border border-zinc-800 space-y-4">
        <div className="flex justify-between items-center pb-4 border-b border-zinc-800">
          <div>
            <p className="text-2xl font-black text-white italic">{teamName}</p>
            <p className="text-xs text-zinc-500">{t('player.coach')}: {teamDetails?.coachName || t('player.not_available')}</p>
          </div>
          <div className="text-right">
            <div className="flex items-center justify-end gap-1 text-green-400 text-xs font-bold uppercase mb-1">
              <CheckCircle className="w-3 h-3" /> {t('player.active_member')}
            </div>
            <div className="flex items-center justify-end gap-1 text-zinc-500 text-[10px] font-bold uppercase">
              {(teamDetails?.rosterLocked) ? <Lock className="w-3 h-3" /> : <Unlock className="w-3 h-3" />}
              {(teamDetails?.rosterLocked) ? t('player.roster_locked') : t('player.roster_open')}
            </div>
          </div>
        </div>

        {filteredRoster.length > 0 ? (
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.current_roster')}</p>
              <p className="text-[10px] text-zinc-600">{filteredRoster.length} {filteredRoster.length === 1 ? 'player' : 'players'}</p>
            </div>

            {/* Division toggle */}
            {allDivisions.length > 1 && (
              <div className="flex flex-wrap gap-1.5">
                {allDivisions.map((div) => (
                  <button
                    key={div}
                    onClick={() => setSelectedDiv(selectedDiv === div ? '' : div)}
                    className={`px-3 py-1.5 rounded-lg text-[10px] font-black uppercase tracking-wider border transition-all ${
                      selectedDiv === div
                        ? 'bg-yellow-500/15 border-yellow-500/30 text-yellow-500'
                        : 'bg-zinc-800/50 border-zinc-700/50 text-zinc-500 hover:border-zinc-600 hover:text-zinc-300'
                    }`}
                  >
                    {div}
                  </button>
                ))}
                {selectedDiv && (
                  <button
                    onClick={() => setSelectedDiv('')}
                    className="px-3 py-1.5 rounded-lg text-[10px] font-bold text-zinc-600 hover:text-zinc-400 transition-colors"
                  >
                    Show All
                  </button>
                )}
              </div>
            )}

            <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
              {filteredRoster.map((rosterPlayer: Player) => (
                <div key={rosterPlayer.id} className="bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-3 flex items-center justify-between gap-3">
                  <div>
                    <p className="text-sm font-bold text-white">
                      {rosterPlayer.name || [rosterPlayer.firstName, rosterPlayer.lastName].filter(Boolean).join(' ')}
                    </p>
                    <div className="flex items-center gap-2">
                      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">
                        {rosterPlayer.position || 'N/A'} {rosterPlayer.number ? `• #${rosterPlayer.number}` : ''}
                      </p>
                      {!selectedDiv && (rosterPlayer.divisionName || rosterPlayer.division) && (
                        <span className="text-[9px] font-bold text-blue-400 bg-blue-500/10 border border-blue-500/20 px-1.5 py-0.5 rounded-full">
                          {rosterPlayer.divisionName || rosterPlayer.division}
                        </span>
                      )}
                    </div>
                  </div>
                  <span className={`text-[10px] font-bold uppercase px-2 py-1 rounded ${
                    rosterPlayer.isVerified === 1 || rosterPlayer.isVerified === 1
                      ? 'bg-green-500/10 text-green-400'
                      : 'bg-zinc-800 text-zinc-500'
                  }`}>
                    {rosterPlayer.isVerified === 1 || rosterPlayer.isVerified === 1 ? t('common.verified') : t('player.pending_card')}
                  </span>
                </div>
              ))}
            </div>
          </div>
        ) : teamDetails?.roster?.length ? (
          <p className="text-sm text-zinc-400 italic">
            No players in this division yet.
          </p>
        ) : (
          <p className="text-sm text-zinc-400 italic">
            {t('player.roster_not_available')}
          </p>
        )}
      </div>
    </div>
  );
}

function EventsTab({ registrations, token }: { registrations: EventRegistration[]; token: string | null }) {
  const { t } = useLanguage();
  const [payingId, setPayingId] = useState<number | null>(null);
  const [error, setError] = useState('');

  const handlePayEvent = async (regId: number) => {
    if (!token) return;
    setPayingId(regId);
    setError('');
    try {
      const res = await fetch(`${API}/payments/checkout/player-event`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ eventRegistrationId: regId }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || 'Unable to start checkout');
      if (data.url) { window.location.href = data.url; return; }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to start checkout');
    } finally {
      setPayingId(null);
    }
  };

  return (
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.my_events')}</h3>
      <p className="text-sm text-zinc-400 mb-6">{t('player.events_desc')}</p>

      {error && (
        <div className="flex items-start gap-3 p-4 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <p>{error}</p>
        </div>
      )}

      {registrations.length === 0 ? (
        <div className="p-8 rounded-2xl border border-dashed border-zinc-800 text-center space-y-4">
          <Calendar className="w-12 h-12 text-zinc-700 mx-auto" />
          <p className="text-sm text-zinc-500">{t('player.no_events')}</p>
          <a href="/events" className="inline-flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 transition-all">
            <Plus className="w-4 h-4" /> {t('player.browse_available')}
          </a>
        </div>
      ) : (
        <div className="space-y-3">
          {registrations.map((reg: EventRegistration) => {
            const isConfirmed = reg.status === 'CONFIRMED' || reg.paymentStatus === 'PAID';
            const hasTeam = !!player.teamName;

            return (
              <div key={reg.id} className={`border rounded-2xl p-5 space-y-3 ${isConfirmed ? 'bg-green-500/5 border-green-500/20' : 'bg-zinc-800/30 border-zinc-800'}`}>
                <div className="flex items-start justify-between gap-4">
                  <div>
                    <p className="text-sm font-bold text-white">{reg.eventName || 'Event'}</p>
                    <p className="text-xs text-zinc-400 mt-0.5">
                      {reg.divisionName || 'Open'}
                      {reg.teamName && ` · ${reg.teamName}`}
                    </p>
                  </div>
                  {isConfirmed ? (
                    <span className="text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded text-green-400 bg-green-500/10">
                      Confirmed ✓
                    </span>
                  ) : !hasTeam ? (
                    <span className="text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded text-yellow-500 bg-yellow-500/10">
                      Join a Team
                    </span>
                  ) : (
                    <span className="text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded text-orange-400 bg-orange-500/10">
                      Pending Payment
                    </span>
                  )}
                </div>

                {!isConfirmed && (
                  <div className={`w-full py-2.5 rounded-lg text-center text-[10px] font-bold uppercase tracking-widest ${!hasTeam ? 'bg-yellow-500/5 text-yellow-500 border border-yellow-500/10' : 'bg-zinc-800 text-zinc-400'}`}>
                    {!hasTeam
                      ? 'To participate, join a team using an invite code or contact a coach.'
                      : 'Your team must complete payment to confirm your participation.'}
                  </div>
                )}

                {isConfirmed && (
                  <div className="w-full py-2 bg-green-500/5 text-green-400 text-[10px] font-bold uppercase tracking-widest rounded-lg text-center border border-green-500/10">
                    You're in! Your team has confirmed your spot.
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}

function PaymentsTab({ player, token, payments, pricingTiers, registrations = [], onRefresh }: { player: Player; token: string | null; payments: Payment[]; pricingTiers: PaymentTier[]; registrations?: EventRegistration[]; onRefresh: () => void }) {
  const { t } = useLanguage();
  const isVerified = player.isVerified;
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState('');
  const playerCardTier = pricingTiers.find((tier: PaymentTier) => (tier.name || '').toUpperCase() === 'PLAYER_CARD');
  const sortedPayments = [...payments].sort((a: Payment, b: Payment) =>
    new Date(b.createdAt || b.created_at || 0).getTime() - new Date(a.createdAt || a.created_at || 0).getTime()
  );
  const hasCompletedCard = sortedPayments.some((payment: Payment) =>
    (payment.paymentType || payment.payment_type) === 'PLAYER_CARD' && (payment.status || '').toUpperCase() === 'COMPLETED'
  );
  const totalDueCents = isVerified || hasCompletedCard ? 0 : (playerCardTier?.priceCents || playerCardTier?.price_cents || 0);

  const handleCheckout = async () => {
    if (!token || totalDueCents === 0) return;

    setProcessing(true);
    setError('');
    try {
      const res = await fetch(`${API}/payments/checkout/player-card`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        throw new Error(data.error || 'Unable to start checkout');
      }
      if (data.url) {
        window.location.href = data.url;
        return;
      }
      onRefresh();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to start checkout');
    } finally {
      setProcessing(false);
    }
  };

  return (
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.tab.payments')}</h3>
      
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="p-5 rounded-2xl border border-zinc-800 bg-zinc-800/30">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-3">{t('player.outstanding')}</p>
          <div className="space-y-3">
            <div className="flex justify-between items-center text-sm">
              <span className="text-zinc-400">{t('player.player_card_annual')}</span>
              {totalDueCents === 0 ? (
                <span className="text-green-400 font-bold max-w-24 text-right">{t('player.covered')}</span>
              ) : (
                <span className="text-red-400 font-bold max-w-24 text-right">${(totalDueCents / 100).toFixed(2)} {t('player.owed')}</span>
              )}
            </div>
            <div className="flex justify-between items-center text-sm">
              <span className="text-zinc-400">{t('player.event_regs')}</span>
              {registrations.length > 0 ? (
                <span className="text-blue-400 font-bold max-w-24 text-right">{registrations.length} {t('common.active').toLowerCase()}</span>
              ) : (
                <span className="text-zinc-600 font-bold max-w-24 text-right">{t('common.none')}</span>
              )}
            </div>
            {totalDueCents > 0 && (
              <p className="text-[9px] text-amber-500/80">Player Card must be paid before event participation.</p>
            )}
            <div className="flex justify-between items-center text-sm">
              <span className="text-zinc-400">{t('player.recorded_payments')}</span>
              <span className="text-blue-400 font-bold max-w-24 text-right">{sortedPayments.length}</span>
            </div>
            <div className="pt-3 border-t border-zinc-800 flex justify-between items-center">
              <span className="font-bold text-white">{t('player.total_due')}</span>
              {totalDueCents === 0 ? (
                <span className="font-black tracking-tighter text-xl text-white">$0.00</span>
              ) : (
                <div className="text-right">
                  <span className="font-black tracking-tighter text-xl text-red-400">${(totalDueCents / 100).toFixed(2)}</span>
                  <p className="text-[9px] text-zinc-600">+ tax at checkout</p>
                </div>
              )}
            </div>
          </div>
        </div>

        <div className="p-5 rounded-2xl border border-zinc-800 bg-zinc-800/30 space-y-4">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.payment_history')}</p>
          {sortedPayments.length > 0 ? (
            sortedPayments.slice(0, 4).map((payment: Payment) => (
              <div key={payment.id} className="flex items-center justify-between text-sm">
                <div>
                  <p className="text-white font-bold">{payment.description || payment.paymentType || payment.payment_type}</p>
                  <p className="text-[10px] text-zinc-500">{payment.createdAt || payment.created_at ? new Date(payment.createdAt || payment.created_at).toLocaleDateString() : 'No date'}</p>
                </div>
                <div className="text-right">
                  <p className="text-white font-bold text-sm">${((payment.amountCents || payment.amount_cents || 0) / 100).toFixed(2)}</p>
                  <span className={`text-[10px] font-bold uppercase ${(payment.status || '').toUpperCase() === 'COMPLETED' ? 'text-green-400' : 'text-amber-400'}`}>
                    {payment.status || 'PENDING'}
                  </span>
                </div>
              </div>
            ))
          ) : (
            <p className="text-sm text-zinc-500 italic">{t('player.no_payments')}</p>
          )}
        </div>
      </div>
      
      {totalDueCents > 0 && (
        <div className="space-y-3">
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl p-4 space-y-2 text-sm">
            <div className="flex justify-between text-zinc-400"><span>Player Card</span><span className="text-white font-bold">${(totalDueCents / 100).toFixed(2)}</span></div>
            <p className="text-[9px] text-zinc-600 pt-1">Tax will be calculated at checkout by Stripe.</p>
          </div>
          <button
            type="button"
            onClick={handleCheckout}
            disabled={processing}
            className="px-4 py-3 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60"
          >
            {processing ? t('player.starting_checkout') : t('player.pay_player_card')}
          </button>
        </div>
      )}

      {error && (
        <div className="flex items-start gap-3 p-4 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <p>{error}</p>
        </div>
      )}

      <div className="flex items-start gap-3 p-4 bg-zinc-800/20 rounded-xl border border-zinc-800 text-xs text-zinc-400">
        <Info className="w-4 h-4 text-zinc-500 shrink-0 mt-0.5" />
        <p>{t('player.payment_disclaimer')}</p>
      </div>
    </div>
  );
}

function NotificationsTab({ player, teamRequests, registrations, payments }: { player: Player; teamRequests: TeamJoinRequest[]; registrations: EventRegistration[]; payments: Payment[] }) {
  const { t } = useLanguage();
  const items = [];

  if (!player.isVerified) {
    items.push({
      id: 'player-card',
      icon: AlertTriangle,
      color: 'text-orange-400',
      title: t('player.notif_card_required'),
      body: t('player.notif_card_body'),
    });
  }

  teamRequests
    .filter((request: TeamJoinRequest) => (request.status || '').toUpperCase() === 'PENDING')
    .forEach((request: TeamJoinRequest) => {
      items.push({
        id: `request-${request.id}`,
        icon: Bell,
        color: 'text-blue-400',
        title: t('player.notif_team_request'),
        body: `${request.team?.name || t('player.a_team')} ${t('player.notif_team_request_body')}`,
      });
    });

  registrations.slice(0, 3).forEach((registration: EventRegistration) => {
    items.push({
      id: `registration-${registration.id}`,
      icon: Calendar,
      color: 'text-yellow-500',
      title: registration.eventName || 'Event Registration',
      body: `Status: ${registration.status || 'PENDING'}${registration.paymentStatus ? ` • Payment: ${registration.paymentStatus}` : ''}`,
    });
  });

  payments
    .filter((payment: Payment) => (payment.status || '').toUpperCase() === 'PENDING')
    .slice(0, 2)
    .forEach((payment: Payment) => {
      items.push({
        id: `payment-${payment.id}`,
        icon: CreditCard,
        color: 'text-amber-400',
        title: t('player.notif_payment_pending'),
        body: payment.description || t('player.notif_payment_body'),
      });
    });

  return (
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.tab.notifications')}</h3>
      {items.length === 0 ? (
        <div className="p-4 rounded-xl border border-zinc-800 bg-zinc-800/30 text-sm text-zinc-500">
          {t('player.no_notifications')}
        </div>
      ) : (
        <div className="space-y-3">
          {items.map((item: { id: string; icon: LucideIcon; color: string; title: string; body: string }) => (
            <div key={item.id} className="p-4 rounded-xl border border-zinc-800 bg-zinc-800/30 flex items-start gap-4">
              <div className="w-8 h-8 rounded-full bg-zinc-900 flex items-center justify-center shrink-0">
                <item.icon className={`w-4 h-4 ${item.color}`} />
              </div>
              <div>
                <p className="text-sm font-bold text-white">{item.title}</p>
                <p className="text-xs text-zinc-400 mt-1">{item.body}</p>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

const POSITIONS = ['QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'P', 'ATH'];

function SettingsTab({ player, token, onRefresh, onNavigate }: { player: Player; token: string | null; onRefresh: () => void; onNavigate: (tab: string) => void }) {
  const { user, refreshUser, changePassword } = useAuth();
  const { t } = useLanguage();
  const { replayTour, state: onboardingState } = useOnboarding();
  const [form, setForm] = useState({
    firstName: player?.firstName || user?.firstName || '',
    lastName: player?.lastName || user?.lastName || '',
    position: player?.position || '',
    height: player?.height || '',
    weight: player?.weight || '',
    city: player?.city || '',
    province: player?.provinceState || player?.province || '',
    jerseyNumber: player?.number?.toString() || player?.jerseyNumber?.toString() || '',
    bio: player?.bio || '',
    dob: player?.dob || '',
    gender: player?.gender || '',
    videoUrl: player?.videoUrl || '',
    notifyEventEligibility: user?.notifyEventEligibility ?? true,
    notifyRosterLocks: user?.notifyRosterLocks ?? true,
  });
  const [photoPreview, setPhotoPreview] = useState<string | null>(player?.photo || player?.photoUrl || user?.photoUrl || null);
  const [playerPhotoPreview, setPlayerPhotoPreview] = useState<string | null>(player?.playerPhotoUrl || null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState('');
  const [passwordForm, setPasswordForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordSaved, setPasswordSaved] = useState(false);
  const [passwordError, setPasswordError] = useState('');

  useEffect(() => {
    setForm({
      firstName: player?.firstName || user?.firstName || '',
      lastName: player?.lastName || user?.lastName || '',
      position: player?.position || '',
      height: player?.height || '',
      weight: player?.weight || '',
      city: player?.city || '',
      province: player?.provinceState || player?.province || '',
      jerseyNumber: player?.number?.toString() || player?.jerseyNumber?.toString() || '',
      bio: player?.bio || '',
      dob: player?.dob || '',
      gender: player?.gender || '',
      videoUrl: player?.videoUrl || '',
      notifyEventEligibility: user?.notifyEventEligibility ?? true,
      notifyRosterLocks: user?.notifyRosterLocks ?? true,
    });
    setPhotoPreview(player?.photo || player?.photoUrl || user?.photoUrl || null);
    setPlayerPhotoPreview(player?.playerPhotoUrl || player?.playerPhotoUrl || null);
  }, [player, user]);

  const update = (field: string, value: string) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    setSaved(false);
  };

  const updateToggle = (field: 'notifyEventEligibility' | 'notifyRosterLocks', value: boolean) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    setSaved(false);
  };

  const handlePhotoChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      try {
        const url = await uploadImage(file);
        setPhotoPreview(url);
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : 'Failed to upload photo');
      }
    }
  };

  const handlePlayerPhotoChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      try {
        const url = await uploadImage(file);
        setPlayerPhotoPreview(url);
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : 'Failed to upload player photo');
      }
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSaving(true);
    try {
      const res = await fetch(`${API}/my/profile`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          firstName: form.firstName,
          lastName: form.lastName,
          position: form.position || null,
          height: form.height || null,
          weight: form.weight || null,
          city: form.city || null,
          province: form.province || null,
          jerseyNumber: form.jerseyNumber ? parseInt(form.jerseyNumber) : null,
          photoUrl: photoPreview || null,
          playerPhotoUrl: playerPhotoPreview || null,
          videoUrl: form.videoUrl || null,
          dob: form.dob || null,
          gender: form.gender || null,
          bio: form.bio || null,
          notifyEventEligibility: form.notifyEventEligibility,
          notifyRosterLocks: form.notifyRosterLocks,
        }),
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || 'Failed to save profile');
      }
      setSaved(true);
      await refreshUser();
      onRefresh();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save profile');
    } finally {
      setSaving(false);
    }
  };

  const handlePasswordSave = async () => {
    setPasswordSaving(true);
    setPasswordSaved(false);
    setPasswordError('');

    if (passwordForm.newPassword.length < 8) {
      setPasswordSaving(false);
      setPasswordError('New password must be at least 8 characters.');
      return;
    }
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setPasswordSaving(false);
      setPasswordError('New password and confirmation do not match.');
      return;
    }

    try {
      await changePassword(passwordForm.currentPassword, passwordForm.newPassword);
      setPasswordForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
      setPasswordSaved(true);
    } catch (err: unknown) {
      setPasswordError(err instanceof Error ? err.message : 'Failed to update password');
    } finally {
      setPasswordSaving(false);
    }
  };

  // ─── Reusable Components (matches admin style) ───
  const SectionHeader = ({ icon: Icon, title, desc }: { icon: LucideIcon; title: string; desc: string }) => (
    <div className="flex items-center gap-3 pb-3 border-b border-zinc-700">
      <Icon className="w-5 h-5 text-yellow-500" />
      <div>
        <h4 className="text-sm font-bold text-white uppercase tracking-widest">{title}</h4>
        <p className="text-[10px] text-zinc-500 mt-0.5">{desc}</p>
      </div>
    </div>
  );

  const InputField = ({ label, value, onChange, type = 'text', placeholder, icon: Icon, disabled }: {
    label: string; value: string; onChange: (v: string) => void; type?: string; placeholder?: string; icon?: LucideIcon; disabled?: boolean;
  }) => (
    <div className="space-y-1">
      <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{label}</label>
      <div className="relative">
        {Icon && <Icon className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />}
        <input
          type={type}
          value={value}
          onChange={e => onChange(e.target.value)}
          placeholder={placeholder}
          disabled={disabled}
          className={cn(
            "w-full bg-zinc-900 border border-zinc-700 rounded-xl py-2.5 text-sm text-white focus:border-yellow-500 transition-colors",
            Icon ? "pl-11 pr-4" : "px-4",
            disabled && "text-zinc-500 cursor-not-allowed bg-zinc-800/50 border-zinc-700/50"
          )}
        />
      </div>
    </div>
  );

  return (
    <div className="space-y-8">
      {/* Header */}
      <div className="flex items-center gap-3">
        <Settings className="w-5 h-5 text-yellow-500" />
        <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">Profile Settings</h3>
      </div>

      <form onSubmit={handleSave} className="space-y-6">

        {/* ─── Section: Photos ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Camera} title="Photos" desc="Profile picture and player card photo" />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            {/* Profile Photo */}
            <div className="space-y-3">
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Profile Picture</p>
              <div className="flex items-center gap-4">
                <div className="relative group">
                  <div className="w-20 h-20 rounded-2xl bg-zinc-800 border-2 border-dashed border-zinc-700 flex items-center justify-center overflow-hidden">
                    {photoPreview ? (
                      <img src={photoPreview} alt="Profile" className="w-full h-full object-cover" />
                    ) : (
                      <span className="text-xl font-black text-yellow-500/40">
                        {user?.firstName?.[0]}{user?.lastName?.[0]}
                      </span>
                    )}
                  </div>
                  <input type="file" accept="image/*" onChange={handlePhotoChange} className="absolute inset-0 opacity-0 cursor-pointer" />
                  <div className="absolute inset-0 bg-black/50 rounded-2xl flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none">
                    <Camera className="w-5 h-5 text-white" />
                  </div>
                </div>
                <div>
                  <p className="text-sm font-bold text-white">Account avatar</p>
                  <p className="text-[10px] text-zinc-600 mt-0.5">Used across the platform</p>
                </div>
              </div>
            </div>

            {/* Player Photo — the one for the digital card */}
            <div className="space-y-3">
              <div className="flex items-center gap-2">
                <p className="text-[10px] text-yellow-500 uppercase font-bold tracking-widest">Player Card Photo</p>
                <span className="px-1.5 py-0.5 bg-yellow-500/10 text-yellow-500 text-[8px] font-black uppercase rounded tracking-widest border border-yellow-500/20">Card</span>
              </div>
              <div className="flex items-center gap-4">
                <div className="relative group">
                  <div className="w-20 h-28 rounded-2xl bg-zinc-800 border-2 border-dashed border-yellow-500/30 flex items-center justify-center overflow-hidden">
                    {playerPhotoPreview ? (
                      <img src={playerPhotoPreview} alt="Player" className="w-full h-full object-cover" />
                    ) : (
                      <div className="flex flex-col items-center text-zinc-600">
                        <Camera className="w-5 h-5" />
                      </div>
                    )}
                  </div>
                  <input type="file" accept="image/*" onChange={handlePlayerPhotoChange} className="absolute inset-0 opacity-0 cursor-pointer" />
                  <div className="absolute inset-0 bg-black/50 rounded-2xl flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none">
                    <Camera className="w-5 h-5 text-white" />
                  </div>
                </div>
                <div>
                  <p className="text-sm font-bold text-white">Action shot</p>
                  <p className="text-[10px] text-zinc-600 mt-0.5">Appears on your Digital Player Card. Portrait recommended.</p>
                </div>
              </div>
            </div>
          </div>

          {/* Save reminder when photos changed */}
          {((photoPreview !== (player?.photo || player?.photoUrl || user?.photoUrl || null)) ||
            (playerPhotoPreview !== (player?.playerPhotoUrl || null))) && (
            <div className="flex items-center gap-3 p-3 bg-amber-500/10 rounded-xl border border-amber-500/20 text-xs text-amber-400">
              <AlertTriangle className="w-4 h-4 shrink-0" />
              <p>Photo uploaded — scroll down and hit <span className="font-black">Save All Settings</span> to apply.</p>
            </div>
          )}
        </section>

        {/* ─── Section: Account ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={User} title="My Account" desc="Your profile and account details" />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label="Email" value={user?.email || ''} onChange={() => {}} icon={Mail} disabled />
            <InputField label="Role" value={formatRole(user?.role)} onChange={() => {}} icon={Shield} disabled />
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label="First Name" value={form.firstName} onChange={v => update('firstName', v)} icon={User} placeholder="First name" />
            <InputField label="Last Name" value={form.lastName} onChange={v => update('lastName', v)} placeholder="Last name" />
          </div>
        </section>

        {/* ─── Section: Personal Info ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={MapPin} title="Personal Info" desc="Location and demographic details" />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label="City" value={form.city} onChange={v => update('city', v)} icon={MapPin} placeholder="e.g. Toronto" />
            <InputField label="Prov / State" value={form.province} onChange={v => update('province', v)} placeholder="e.g. ON" />
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Date of Birth</label>
              <div className="relative">
                <Calendar className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                <input
                  type="date"
                  value={form.dob}
                  onChange={(e) => update('dob', e.target.value)}
                  className="w-full pl-11 pr-4 py-2.5 bg-zinc-900 border border-zinc-700 rounded-xl text-white text-sm focus:border-yellow-500 transition-colors"
                />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Gender</label>
              <div className="flex gap-2">
                {['Boy', 'Girl'].map((g) => (
                  <button
                    key={g}
                    type="button"
                    onClick={() => update('gender', g)}
                    className={cn(
                      'flex-1 py-2.5 rounded-xl text-xs font-bold border transition-all flex items-center justify-center gap-1',
                      form.gender === g
                        ? 'bg-yellow-500/10 border-yellow-500/50 text-yellow-500'
                        : 'bg-zinc-900 border-zinc-700 text-zinc-400 hover:border-zinc-600'
                    )}
                  >
                    <Users className="w-3 h-3" />
                    {g}
                  </button>
                ))}
              </div>
            </div>
          </div>
        </section>

        {/* ─── Section: Player Details ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Shield} title="Player Details" desc="Position, stats, and football profile" />

          <div className="space-y-1">
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Position</label>
            <div className="flex flex-wrap gap-2">
              {POSITIONS.map((pos) => (
                <button
                  key={pos}
                  type="button"
                  onClick={() => update('position', pos)}
                  className={cn(
                    'px-3 py-1.5 rounded-lg text-[10px] font-bold border transition-all',
                    form.position === pos
                      ? 'bg-yellow-500/10 border-yellow-500/50 text-yellow-500'
                      : 'bg-zinc-900 border-zinc-700 text-zinc-400 hover:border-zinc-600'
                  )}
                >
                  {pos}
                </button>
              ))}
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Height</label>
              <div className="relative">
                <Ruler className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                <select value={form.height} onChange={e => update('height', e.target.value)} className={cn("w-full bg-zinc-900 border border-zinc-700 rounded-xl py-2.5 text-sm pl-11 pr-4 focus:border-yellow-500 transition-colors", form.height ? 'text-white' : 'text-zinc-500')}>
                  <option value="" disabled>Select height</option>
                  {Array.from({ length: 37 }, (_, i) => { const feet = Math.floor((i + 48) / 12); const inches = (i + 48) % 12; const val = `${feet}'${inches}"`; return <option key={val} value={val}>{val}</option>; })}
                </select>
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Weight</label>
              <div className="relative">
                <Weight className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                <select value={form.weight} onChange={e => update('weight', e.target.value)} className={cn("w-full bg-zinc-900 border border-zinc-700 rounded-xl py-2.5 text-sm pl-11 pr-4 focus:border-yellow-500 transition-colors", form.weight ? 'text-white' : 'text-zinc-500')}>
                  <option value="" disabled>Select weight</option>
                  {Array.from({ length: 55 }, (_, i) => { const lbs = 80 + i * 5; const val = `${lbs} lbs`; return <option key={val} value={val}>{val}</option>; })}
                </select>
              </div>
            </div>
            <InputField label="Jersey #" value={form.jerseyNumber} onChange={v => update('jerseyNumber', v)} icon={Hash} placeholder="7" type="number" />
          </div>

          <div className="space-y-1">
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Bio</label>
            <textarea
              value={form.bio}
              onChange={(e) => update('bio', e.target.value)}
              rows={3}
              className="w-full px-4 py-2.5 bg-zinc-900 border border-zinc-700 rounded-xl text-white text-sm placeholder-zinc-600 focus:border-yellow-500 transition-colors resize-none"
              placeholder="Tell us about yourself..."
            />
          </div>
        </section>

        {/* ─── Section: Highlight Video ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Sparkles} title="Highlight Video" desc="Share film with coaches and scouts" />
          <InputField
            label="Video URL"
            value={form.videoUrl}
            onChange={v => update('videoUrl', v)}
            placeholder="https://youtube.com/watch?v=... or drive.google.com/..."
            type="url"
          />
          {form.videoUrl && (
            <p className="text-[10px] text-green-400 font-bold uppercase tracking-widest">✓ Video link saved</p>
          )}
        </section>


        {/* ─── Section: Medical Waiver ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={FileSignature} title="Medical Waiver" desc="Required medical and liability forms" />
          {player.waiverStatus === 'SIGNED' ? (
            <div className="flex items-center gap-3 p-4 bg-green-500/10 border border-green-500/20 rounded-xl">
              <CheckCircle className="w-5 h-5 text-green-400 shrink-0" />
              <div>
                <p className="text-sm font-bold text-green-400 uppercase tracking-wider">Medical waiver signed</p>
                <p className="text-xs text-zinc-500 mt-0.5">Your medical waiver and liability release are on file.</p>
              </div>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="flex items-center gap-3 p-4 bg-yellow-500/10 border border-yellow-500/20 rounded-xl">
                <AlertTriangle className="w-5 h-5 text-yellow-500 shrink-0" />
                <div>
                  <p className="text-sm font-bold text-yellow-500 uppercase tracking-wider">
                    {player.waiverStatus === 'SENT' ? 'Waiver awaiting signature' : 'Medical waiver not signed'}
                  </p>
                  <p className="text-xs text-zinc-500 mt-0.5">
                    {player.waiverStatus === 'DECLINED'
                      ? 'You previously declined the waiver. Please sign to participate in events.'
                      : 'You must sign the medical waiver and liability release to participate in events.'}
                  </p>
                </div>
              </div>
              <button
                onClick={async () => {
                  try {
                    const res = await fetch(`${API}/docusign/sign?returnPath=/dashboard`, {
                      method: 'POST',
                      headers: { Authorization: `Bearer ${token}` }
                    });
                    const data = await res.json();
                    if (data.signingUrl) {
                      window.location.href = data.signingUrl;
                    }
                  } catch { /* silently fail */ }
                }}
                className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all text-sm"
              >
                {player.waiverStatus === 'SENT' ? 'Continue Signing' : 'Sign Now'}
              </button>
            </div>
          )}
        </section>

        {/* ─── Section: Event Requirements ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Shield} title="Event Requirements" desc="What you need to participate" />
          <div className="space-y-3">
            <div className="flex items-center gap-3 p-3 bg-zinc-900/50 rounded-xl">
              <AlertTriangle className="w-4 h-4 text-yellow-500 shrink-0" />
              <p className="text-xs text-zinc-400">
                <span className="text-white font-bold">Government-issued photo ID</span> — required at check-in for age verification. Bring it to every event.
              </p>
            </div>
            <div className="flex items-center gap-3 p-3 bg-zinc-900/50 rounded-xl">
              <AlertTriangle className="w-4 h-4 text-yellow-500 shrink-0" />
              <p className="text-xs text-zinc-400">
                <span className="text-white font-bold">Medical waiver</span> — must be signed before participation. See the Medical Waiver section above.
              </p>
            </div>
          </div>
        </section>

        {/* ─── Section: Replay Tutorial ─── */}
        <section className="bg-yellow-500/5 border border-yellow-500/20 rounded-2xl p-6 space-y-4">
          <SectionHeader icon={Sparkles} title={t('onboarding.replay')} desc={t('onboarding.replay_desc')} />
          <div className="flex items-center justify-between">
            <div className="text-xs text-zinc-400">
              {onboardingState.status === 'completed' && (
                <span className="flex items-center gap-1.5 text-green-400">
                  <CheckCircle className="w-3.5 h-3.5" /> {t('onboarding.finish')}
                </span>
              )}
              {onboardingState.status === 'skipped' && (
                <span className="text-zinc-500">{t('onboarding.skip')}</span>
              )}
              {(onboardingState.status === 'never_started' || onboardingState.status === 'in_progress') && (
                <span className="text-yellow-500">{t('onboarding.start_tour')}</span>
              )}
            </div>
            <button
              onClick={() => { onNavigate('home'); setTimeout(() => replayTour(), 100); }}
              className="flex items-center gap-2 px-4 py-2 bg-yellow-500/10 border border-yellow-500/20 rounded-xl text-xs font-bold text-yellow-500 hover:bg-yellow-500/20 transition-all"
            >
              <Sparkles className="w-3.5 h-3.5" /> {t('onboarding.replay')}
            </button>
          </div>
        </section>

        {/* ─── Section: Security ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Lock} title="Security" desc="Password and account security" />
          <div className="space-y-4">
            <InputField
              label="Current Password"
              type="password"
              value={passwordForm.currentPassword}
              onChange={v => { setPasswordForm(p => ({ ...p, currentPassword: v })); setPasswordSaved(false); }}
              placeholder="Enter current password"
            />
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <InputField
                label="New Password"
                type="password"
                value={passwordForm.newPassword}
                onChange={v => { setPasswordForm(p => ({ ...p, newPassword: v })); setPasswordSaved(false); }}
                placeholder="Min 8 characters"
              />
              <InputField
                label="Confirm"
                type="password"
                value={passwordForm.confirmPassword}
                onChange={v => { setPasswordForm(p => ({ ...p, confirmPassword: v })); setPasswordSaved(false); }}
                placeholder="Re-enter new password"
              />
            </div>

            {passwordError && (
              <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-xs">
                <AlertTriangle className="w-4 h-4 flex-shrink-0" /> {passwordError}
              </div>
            )}
            {passwordSaved && (
              <div className="flex items-center gap-2 p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-green-400 text-xs">
                <CheckCircle className="w-4 h-4 flex-shrink-0" /> Password updated successfully.
              </div>
            )}

            <button
              type="button"
              onClick={handlePasswordSave}
              disabled={passwordSaving}
              className="flex items-center gap-2 px-5 py-2.5 bg-zinc-800 text-white text-[10px] font-black uppercase rounded-xl hover:bg-zinc-700 border border-zinc-700 disabled:opacity-50 transition-all"
            >
              <Lock className="w-3.5 h-3.5" />
              {passwordSaving ? 'Saving...' : 'Update Password'}
            </button>
          </div>
        </section>

        {/* ─── Section: Two-Factor Auth & Passkeys ─── */}
        <SecuritySettings />

        {/* ─── Section: Notifications ─── */}
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Bell} title="Notifications" desc="Control what alerts you receive" />
          <div className="space-y-1">
            {[
              { label: 'Event eligibility changes', field: 'notifyEventEligibility' as const, value: form.notifyEventEligibility },
              { label: 'Team roster locks', field: 'notifyRosterLocks' as const, value: form.notifyRosterLocks },
            ].map(({ label, field, value }) => (
              <div key={field} className="flex items-center justify-between py-3 border-b border-zinc-800/50 last:border-b-0">
                <span className="text-sm text-zinc-300 font-medium">{label}</span>
                <button
                  type="button"
                  onClick={() => updateToggle(field, !value)}
                  className={`flex items-center gap-2 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${
                    value ? 'bg-green-500/10 text-green-400' : 'bg-red-500/10 text-red-400'
                  }`}
                >
                  {value ? 'Enabled' : 'Disabled'}
                </button>
              </div>
            ))}
          </div>
        </section>

        {/* Status messages */}
        {error && (
          <div className="flex items-center gap-2 px-4 py-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-sm">
            <AlertTriangle className="w-4 h-4 flex-shrink-0" />
            {error}
          </div>
        )}
        {saved && (
          <div className="flex items-center gap-2 px-4 py-3 bg-green-500/10 border border-green-500/20 rounded-xl text-green-400 text-sm">
            <CheckCircle className="w-4 h-4 flex-shrink-0" />
            Profile and settings saved successfully!
          </div>
        )}

        {/* Save button */}
        <button
          type="submit"
          disabled={saving}
          className="w-full py-4 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
        >
          <Save className="w-4 h-4" />
          {saving ? 'Saving...' : 'Save All Settings'}
        </button>
      </form>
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
