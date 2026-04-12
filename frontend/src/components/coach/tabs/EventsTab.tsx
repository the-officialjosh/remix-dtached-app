import type { Team, Player, TeamStaffMember, EventRegistration, TournamentEvent, PaymentTier, EventPackage } from '../../../types';
import React, { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import {
  CalendarCheck, ArrowRight, ShieldCheck, AlertTriangle, MapPin,
  DollarSign, Users, Check, ChevronLeft, Layers, Package,
  Clock, Trophy, Sparkles, Star, ChevronRight, ArrowUpRight,
  CreditCard, CircleCheck, X,
} from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { cn } from '../../../lib/utils';

const STEPS = ['Division', 'Roster', 'Package', 'Assign', 'Review'];

interface TeamDivision {
  id: number;
  name: string;
  playerInviteCode?: string;
}

/* ─── Glass-card base ─── */
const glass = 'bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl';

/* ─── Gradient palette for event cards without banners ─── */
const EVENT_GRADIENTS = [
  'from-amber-600/80 via-orange-700/60 to-zinc-900',
  'from-violet-600/80 via-indigo-700/60 to-zinc-900',
  'from-emerald-600/80 via-teal-700/60 to-zinc-900',
  'from-rose-600/80 via-pink-700/60 to-zinc-900',
  'from-cyan-600/80 via-blue-700/60 to-zinc-900',
  'from-yellow-500/80 via-amber-700/60 to-zinc-900',
];

function getEventGradient(id: number) {
  return EVENT_GRADIENTS[id % EVENT_GRADIENTS.length];
}

/* ─── Event type icons ─── */
function EventTypeIcon({ type }: { type?: string }) {
  switch (type?.toUpperCase()) {
    case 'TOURNAMENT': return <Trophy className="w-4 h-4" />;
    case 'CAMP': return <Star className="w-4 h-4" />;
    case 'SHOWCASE': return <Sparkles className="w-4 h-4" />;
    default: return <CalendarCheck className="w-4 h-4" />;
  }
}

/* ─── Date formatter ─── */
function formatEventDate(start: string, end?: string) {
  try {
    const s = new Date(start);
    const startStr = s.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    if (!end || end === start) return startStr;
    const e = new Date(end);
    const endStr = e.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
    return `${s.toLocaleDateString('en-US', { month: 'short', day: 'numeric' })} — ${endStr}, ${e.getFullYear()}`;
  } catch {
    return start;
  }
}

/* ─── Stagger variants ─── */
const containerVariants = {
  hidden: {},
  show: {
    transition: { staggerChildren: 0.08 },
  },
};

const cardVariants = {
  hidden: { opacity: 0, y: 24, scale: 0.97 },
  show: { opacity: 1, y: 0, scale: 1, transition: { duration: 0.45, ease: [0.23, 1, 0.32, 1] } },
};

const slideUp = {
  initial: { opacity: 0, y: 20 },
  animate: { opacity: 1, y: 0, transition: { duration: 0.4, ease: [0.23, 1, 0.32, 1] } },
  exit: { opacity: 0, y: -12, transition: { duration: 0.2 } },
};

export default function EventsTab({ team }: { team: Team }) {
  const [events, setEvents] = useState<TournamentEvent[]>([]);
  const [loading, setLoading] = useState(true);
  const [activeEvent, setActiveEvent] = useState<TournamentEvent | null>(null);
  const [registrations, setRegistrations] = useState<EventRegistration[]>([]);
  const [regStep, setRegStep] = useState(0);
  const [isEditMode, setIsEditMode] = useState(false);
  const [tiers, setTiers] = useState<PaymentTier[]>([]);
  const [regError, setRegError] = useState('');

  // Division selection
  const [divisions, setDivisions] = useState<TeamDivision[]>([]);
  const [selectedDivisionId, setSelectedDivisionId] = useState<number | null>(null);

  // Package selection
  const [teamPackages, setTeamPackages] = useState<EventPackage[]>([]);
  const [selectedPackageId, setSelectedPackageId] = useState<number | null>(null);
  const [assignedPlayers, setAssignedPlayers] = useState<number[]>([]);

  const { token } = useAuth();

  const DIV_ORDER: Record<string, number> = { 'elite': 0, '18u': 1, '16u': 2, '14u': 3 };

  useEffect(() => {
    const load = async () => {
      try {
        const [evRes, tiersRes] = await Promise.all([
          fetch(`${API}/events/published`),
          fetch(`${API}/payments/tiers`),
        ]);
        if (evRes.ok) setEvents(await evRes.json());
        if (tiersRes.ok) setTiers(await tiersRes.json().then(d => Array.isArray(d) ? d : []));

        if (token && team?.id) {
          const regRes = await fetch(`${API}/events/team/${team.id}/registrations`, {
            headers: { Authorization: `Bearer ${token}` }
          });
          if (regRes.ok) setRegistrations(await regRes.json());
        }
      } catch (err) { console.warn('Failed to load events/tiers:', (err as Error).message); }
      setLoading(false);
    };
    load();
  }, [token, team?.id]);

  useEffect(() => {
    if (!token || !team?.id) return;
    const loadDivisions = async () => {
      try {
        const res = await fetch(`${API}/teams/${team.id}/divisions`, {
          headers: { Authorization: `Bearer ${token}` },
        });
        if (res.ok) {
          const data: TeamDivision[] = await res.json();
          data.sort((a, b) => (DIV_ORDER[a.name.toLowerCase()] ?? 99) - (DIV_ORDER[b.name.toLowerCase()] ?? 99));
          setDivisions(data);
        }
      } catch (err) { console.warn('Failed to load divisions:', (err as Error).message); }
    };
    loadDivisions();
  }, [team?.id, token]);

  if (!team) return null;

  const fullRoster = team.roster || [];
  const roster = selectedDivisionId
    ? fullRoster.filter((p: Player) => {
        const divName = p.divisionName || '';
        const selDiv = divisions.find(d => d.id === selectedDivisionId);
        return selDiv && divName.toLowerCase() === selDiv.name.toLowerCase();
      })
    : fullRoster;

  const unverified = roster.filter((p: Player) => !p.isVerified);
  const verified = roster.filter((p: Player) => p.isVerified);

  const getRegistration = (eventId: number) =>
    registrations.find((r: EventRegistration) => r.eventId === eventId || r.event_id === eventId);

  const isRegistered = (eventId: number) => !!getRegistration(eventId);

  const openRegistration = async (ev: TournamentEvent) => {
    setActiveEvent(ev);
    setIsEditMode(false);
    setRegStep(0);
    setSelectedDivisionId(null);
    setSelectedPackageId(null);
    setAssignedPlayers([]);
    try {
      const res = await fetch(`${API}/events/${ev.id}/packages/team`);
      if (res.ok) setTeamPackages(await res.json());
    } catch { setTeamPackages([]); }
  };

  const openEditRegistration = async (ev: TournamentEvent) => {
    const reg = getRegistration(ev.id);
    if (!reg) return;
    setActiveEvent(ev);
    setIsEditMode(true);
    setRegStep(0);
    setSelectedDivisionId(reg.divisionId || null);
    setSelectedPackageId(reg.packageId || null);
    setAssignedPlayers(reg.assignedPlayers || []);
    try {
      const res = await fetch(`${API}/events/${ev.id}/packages/team`);
      if (res.ok) setTeamPackages(await res.json());
    } catch { setTeamPackages([]); }
  };

  const toggleAssignedPlayer = (id: number) => {
    setAssignedPlayers(prev =>
      prev.includes(id) ? prev.filter(p => p !== id) : [...prev, id]
    );
  };

  const selectedPackage = teamPackages.find(p => p.id === selectedPackageId);

  useEffect(() => {
    if (!activeEvent?.id) return;
    fetch(`${API}/events/${activeEvent.id}/packages/team`)
      .then(r => r.ok ? r.json() : [])
      .then(setTeamPackages)
      .catch(() => setTeamPackages([]));
  }, [activeEvent?.id]);

  const handleRegister = async () => {
    if (!token || !team?.id || !activeEvent?.id) return;
    try {
      const payload: Record<string, unknown> = {
        teamId: team.id,
        packageId: selectedPackageId,
        assignedPlayers,
        notes: ''
      };
      if (selectedDivisionId) {
        payload.divisionId = selectedDivisionId;
      }

      const method = isEditMode ? 'PUT' : 'POST';
      const res = await fetch(`${API}/events/${activeEvent.id}/register`, {
        method,
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify(payload)
      });
      if (res.ok) {
        setRegStep(5);
        setRegError('');
        const newReg = await res.json();
        setRegistrations(prev => {
          const filtered = prev.filter(r => r.eventId !== newReg.eventId);
          return [...filtered, newReg];
        });
      } else {
        const d = await res.json().catch(() => ({}));
        setRegError(d.message || d.error || 'Failed to register/update team.');
      }
    } catch {
      setRegError('Network error while registering team.');
    }
  };

  const handleDivisionSelect = (divId: number | null) => {
    setSelectedDivisionId(divId);
    setAssignedPlayers([]);
    setSelectedPackageId(null);
  };

  if (loading) {
    return (
      <div className="flex flex-col items-center justify-center py-20 gap-3">
        <div className="w-8 h-8 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
        <p className="text-xs text-zinc-500 font-bold uppercase tracking-widest">Loading Events</p>
      </div>
    );
  }

  const selectedDivisionName = divisions.find(d => d.id === selectedDivisionId)?.name;

  return (
    <div className="space-y-6">
      {/* ─── Header ─── */}
      <div className="flex items-center justify-between">
        <h3 className="text-xl font-black text-white uppercase italic tracking-tighter">
          Team Events
        </h3>
        {events.length > 0 && (
          <span className="text-xs text-zinc-500 font-bold tabular-nums">
            {registrations.length}/{events.length} registered
          </span>
        )}
      </div>

      <AnimatePresence mode="wait">
        {!activeEvent ? (
          /* ─────────────────────────────── Event Cards Grid ─────────────────────────────── */
          events.length === 0 ? (
            <motion.div key="empty" {...slideUp} className="text-center py-16">
              <div className={cn(glass, 'inline-flex flex-col items-center gap-4 px-10 py-10')}>
                <div className="w-16 h-16 rounded-2xl bg-zinc-800 flex items-center justify-center">
                  <CalendarCheck className="w-8 h-8 text-zinc-600" />
                </div>
                <div>
                  <p className="text-zinc-400 text-sm font-bold">No events published yet</p>
                  <p className="text-zinc-600 text-xs mt-1">Check back soon for upcoming tournaments and camps</p>
                </div>
              </div>
            </motion.div>
          ) : (
            <motion.div
              key="grid"
              variants={containerVariants}
              initial="hidden"
              animate="show"
              className="grid grid-cols-1 md:grid-cols-2 gap-5"
            >
              {events.map((ev) => {
                const registered = isRegistered(ev.id);
                const reg = getRegistration(ev.id);
                const isPaid = reg?.paymentStatus === 'PAID';

                return (
                  <motion.div
                    key={ev.id}
                    variants={cardVariants}
                    className="group relative"
                  >
                    <div className={cn(
                      'relative overflow-hidden rounded-2xl',
                      'bg-zinc-900/60 backdrop-blur-sm border border-zinc-800/60',
                      'hover:border-zinc-700/80 transition-all duration-300',
                      'hover:shadow-lg hover:shadow-black/20',
                    )}>
                      {/* ── Banner / Gradient header ── */}
                      <div className="relative h-40 overflow-hidden">
                        {ev.bannerUrl ? (
                          <img
                            src={ev.bannerUrl}
                            alt={ev.name}
                            className="w-full h-full object-cover transition-transform duration-500 group-hover:scale-105"
                          />
                        ) : (
                          <div className={cn(
                            'w-full h-full bg-gradient-to-br',
                            getEventGradient(ev.id),
                          )}>
                            {/* Geometric accent */}
                            <div className="absolute inset-0 opacity-[0.07]"
                              style={{
                                backgroundImage: `url("data:image/svg+xml,%3Csvg width='60' height='60' viewBox='0 0 60 60' xmlns='http://www.w3.org/2000/svg'%3E%3Cg fill='none' fill-rule='evenodd'%3E%3Cg fill='%23ffffff' fill-opacity='1'%3E%3Cpath d='M36 34v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zm0-30V0h-2v4h-4v2h4v4h2V6h4V4h-4zM6 34v-4H4v4H0v2h4v4h2v-4h4v-2H6zM6 4V0H4v4H0v2h4v4h2V6h4V4H6z'/%3E%3C/g%3E%3C/g%3E%3C/svg%3E")`,
                              }}
                            />
                          </div>
                        )}

                        {/* Dark gradient overlay for text readability */}
                        <div className="absolute inset-0 bg-gradient-to-t from-zinc-900 via-zinc-900/40 to-transparent" />

                        {/* Event type + format floating info */}
                        <div className="absolute top-3 left-3 flex items-center gap-2">
                          {ev.eventType && (
                            <span className="inline-flex items-center gap-1 text-[10px] font-black uppercase tracking-widest text-white/90 bg-black/40 backdrop-blur-md px-2.5 py-1 rounded-lg">
                              <EventTypeIcon type={ev.eventType} />
                              {ev.eventType}
                            </span>
                          )}
                        </div>

                        {/* Registration status */}
                        <div className="absolute top-3 right-3">
                          {registered ? (
                            isPaid ? (
                              <span className="inline-flex items-center gap-1 text-[10px] font-black uppercase tracking-widest text-emerald-300 bg-emerald-500/20 backdrop-blur-md px-2.5 py-1 rounded-lg">
                                <CircleCheck className="w-3 h-3" /> Confirmed
                              </span>
                            ) : (
                              <span className="inline-flex items-center gap-1 text-[10px] font-black uppercase tracking-widest text-yellow-300 bg-yellow-500/20 backdrop-blur-md px-2.5 py-1 rounded-lg">
                                <Clock className="w-3 h-3" /> Payment Due
                              </span>
                            )
                          ) : (
                            <span className="inline-flex items-center gap-1 text-[10px] font-black uppercase tracking-widest text-white/70 bg-white/10 backdrop-blur-md px-2.5 py-1 rounded-lg">
                              Open
                            </span>
                          )}
                        </div>

                        {/* Event name over banner */}
                        <div className="absolute bottom-3 left-4 right-4">
                          <h4 className="text-lg font-black text-white uppercase italic tracking-tight leading-tight drop-shadow-lg">
                            {ev.name}
                          </h4>
                        </div>
                      </div>

                      {/* ── Card body ── */}
                      <div className="p-4 space-y-3">
                        {ev.description && (
                          <p className="text-xs text-zinc-400 leading-relaxed line-clamp-2">
                            {ev.description}
                          </p>
                        )}

                        {/* Info grid */}
                        <div className="space-y-2">
                          <div className="flex items-center gap-2 text-sm text-zinc-300">
                            <CalendarCheck className="w-3.5 h-3.5 text-zinc-500 shrink-0" />
                            <span className="font-medium">{formatEventDate(ev.startDate, ev.endDate)}</span>
                          </div>
                          {(ev.city || ev.location) && (
                            <div className="flex items-center gap-2 text-sm text-zinc-400">
                              <MapPin className="w-3.5 h-3.5 text-zinc-500 shrink-0" />
                              <span>{ev.city || ev.location}{ev.provinceState ? `, ${ev.provinceState}` : ''}</span>
                            </div>
                          )}
                          {ev.entryFee !== null && ev.entryFee !== undefined && (
                            <div className="flex items-center gap-2 text-sm">
                              <DollarSign className="w-3.5 h-3.5 text-zinc-500 shrink-0" />
                              <span className="text-yellow-500 font-bold">${ev.entryFee.toFixed(2)}</span>
                              <span className="text-zinc-500 text-xs">per team</span>
                            </div>
                          )}
                        </div>

                        {/* CTA */}
                        <button
                          onClick={() => registered ? setActiveEvent(ev) : openRegistration(ev)}
                          className={cn(
                            'w-full py-3 rounded-xl text-xs font-black uppercase tracking-widest',
                            'flex items-center justify-center gap-2 transition-all duration-200',
                            registered
                              ? 'bg-zinc-800/80 text-white hover:bg-zinc-700 border border-zinc-700/60'
                              : 'bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/10 hover:shadow-yellow-500/20',
                          )}
                        >
                          {registered ? 'View Details' : 'Register Team'}
                          <ArrowRight className="w-3.5 h-3.5 transition-transform group-hover:translate-x-0.5" />
                        </button>
                      </div>
                    </div>
                  </motion.div>
                );
              })}
            </motion.div>
          )
        ) : (
          /* ─────────────────────────────── Event Detail / Registration ─────────────────────────────── */
          <motion.div key="detail" {...slideUp}>
            <div className={cn(glass, 'overflow-hidden')}>
              {/* ── Event hero banner ── */}
              <div className="relative h-32 sm:h-44 overflow-hidden">
                {activeEvent.bannerUrl ? (
                  <img
                    src={activeEvent.bannerUrl}
                    alt={activeEvent.name}
                    className="w-full h-full object-cover"
                  />
                ) : (
                  <div className={cn(
                    'w-full h-full bg-gradient-to-br',
                    getEventGradient(activeEvent.id),
                  )}>
                    <div className="absolute inset-0 opacity-[0.07]"
                      style={{
                        backgroundImage: `url("data:image/svg+xml,%3Csvg width='60' height='60' viewBox='0 0 60 60' xmlns='http://www.w3.org/2000/svg'%3E%3Cg fill='none' fill-rule='evenodd'%3E%3Cg fill='%23ffffff' fill-opacity='1'%3E%3Cpath d='M36 34v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zm0-30V0h-2v4h-4v2h4v4h2V6h4V4h-4zM6 34v-4H4v4H0v2h4v4h2v-4h4v-2H6zM6 4V0H4v4H0v2h4v4h2V6h4V4H6z'/%3E%3C/g%3E%3C/g%3E%3C/svg%3E")`,
                      }}
                    />
                  </div>
                )}
                <div className="absolute inset-0 bg-gradient-to-t from-zinc-900 via-zinc-900/50 to-transparent" />

                {/* Back button */}
                <button
                  onClick={() => { setActiveEvent(null); setRegStep(0); }}
                  className="absolute top-3 left-3 inline-flex items-center gap-1.5 text-xs font-bold uppercase tracking-widest text-white/80 bg-black/30 backdrop-blur-md px-3 py-1.5 rounded-lg hover:bg-black/50 transition-colors"
                >
                  <ChevronLeft className="w-3.5 h-3.5" /> Back
                </button>

                {/* Event title overlay */}
                <div className="absolute bottom-4 left-5 right-5">
                  <h2 className="text-2xl sm:text-3xl font-black text-white italic uppercase tracking-tighter leading-none drop-shadow-lg">
                    {activeEvent.name}
                  </h2>
                  <p className="text-zinc-300 text-sm mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1">
                    <span className="inline-flex items-center gap-1">
                      <CalendarCheck className="w-3.5 h-3.5 text-zinc-400" />
                      {formatEventDate(activeEvent.startDate, activeEvent.endDate)}
                    </span>
                    {activeEvent.city && (
                      <span className="inline-flex items-center gap-1">
                        <MapPin className="w-3.5 h-3.5 text-zinc-400" />
                        {activeEvent.city}{activeEvent.provinceState ? `, ${activeEvent.provinceState}` : ''}
                      </span>
                    )}
                  </p>
                </div>
              </div>

              {/* ── Content body ── */}
              <div className="p-5 sm:p-6">
                {isRegistered(activeEvent.id) && !isEditMode ? (
                  /* ─── Registered view ─── */
                  <RegisteredView
                    activeEvent={activeEvent}
                    reg={getRegistration(activeEvent.id)!}
                    teamPackages={teamPackages}
                    token={token}
                    teamId={team.id}
                    regError={regError}
                    setRegError={setRegError}
                    onEdit={() => openEditRegistration(activeEvent)}
                  />
                ) : (
                  /* ─── Multi-step registration flow ─── */
                  <RegistrationFlow
                    regStep={regStep}
                    setRegStep={setRegStep}
                    activeEvent={activeEvent}
                    setActiveEvent={setActiveEvent}
                    divisions={divisions}
                    selectedDivisionId={selectedDivisionId}
                    handleDivisionSelect={handleDivisionSelect}
                    fullRoster={fullRoster}
                    roster={roster}
                    verified={verified}
                    unverified={unverified}
                    selectedDivisionName={selectedDivisionName}
                    teamPackages={teamPackages}
                    selectedPackageId={selectedPackageId}
                    setSelectedPackageId={setSelectedPackageId}
                    selectedPackage={selectedPackage}
                    assignedPlayers={assignedPlayers}
                    toggleAssignedPlayer={toggleAssignedPlayer}
                    registrations={registrations}
                    events={events}
                    handleRegister={handleRegister}
                    regError={regError}
                    isEditMode={isEditMode}
                  />
                )}
              </div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}


/* ═══════════════════════════════════════════════════════════════════════════════
   Registered View
   ═══════════════════════════════════════════════════════════════════════════════ */

function RegisteredView({
  activeEvent, reg, teamPackages, token, teamId, regError, setRegError, onEdit,
}: {
  activeEvent: TournamentEvent;
  reg: EventRegistration;
  teamPackages: EventPackage[];
  token: string | null;
  teamId: number;
  regError: string;
  setRegError: (e: string) => void;
  onEdit: () => void;
}) {
  const fullyPaid = reg.paymentStatus === 'PAID';

  return (
    <motion.div {...slideUp} className="space-y-5">
      {/* Status banner */}
      <div className={cn(
        'flex items-center gap-3 p-4 rounded-xl',
        fullyPaid
          ? 'bg-emerald-500/5 border border-emerald-500/15'
          : 'bg-yellow-500/5 border border-yellow-500/15',
      )}>
        <div className={cn(
          'w-10 h-10 rounded-xl flex items-center justify-center shrink-0',
          fullyPaid ? 'bg-emerald-500/10' : 'bg-yellow-500/10',
        )}>
          <ShieldCheck className={cn('w-5 h-5', fullyPaid ? 'text-emerald-400' : 'text-yellow-500')} />
        </div>
        <div className="min-w-0">
          <p className={cn('text-sm font-black uppercase tracking-widest', fullyPaid ? 'text-emerald-400' : 'text-yellow-500')}>
            {fullyPaid ? 'Registered & Paid' : 'Payment Required'}
          </p>
          <p className={cn('text-xs mt-0.5', fullyPaid ? 'text-emerald-500/60' : 'text-yellow-500/60')}>
            {fullyPaid
              ? 'Your team is confirmed for this event.'
              : 'Complete payment in the Payments tab to confirm.'}
          </p>
        </div>
      </div>

      {/* Summary card */}
      <div className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl p-4 space-y-3">
        <h4 className="text-xs font-black text-zinc-400 uppercase tracking-widest">Registration Summary</h4>
        <div className="space-y-2">
          {reg.packageName && (
            <SummaryRow
              icon={<Package className="w-3.5 h-3.5" />}
              label="Package"
              value={`${reg.packageName}${reg.packagePrice ? ` — $${reg.packagePrice.toFixed(2)}` : ''}`}
            />
          )}
          {!reg.packageName && activeEvent.entryFee && (
            <SummaryRow icon={<DollarSign className="w-3.5 h-3.5" />} label="Entry Fee" value={`$${activeEvent.entryFee.toFixed(2)}`} />
          )}
          {reg.divisionName && (
            <SummaryRow icon={<Layers className="w-3.5 h-3.5" />} label="Division" value={reg.divisionName} />
          )}
          <SummaryRow icon={<Trophy className="w-3.5 h-3.5" />} label="Format" value={activeEvent.format || 'N/A'} />
          <SummaryRow
            icon={<CreditCard className="w-3.5 h-3.5" />}
            label="Payment"
            value={reg.paymentStatus || 'UNPAID'}
            valueClass={fullyPaid ? 'text-emerald-400' : 'text-yellow-500'}
          />
        </div>
      </div>

      {/* Action buttons */}
      <div className="space-y-3">
        {!fullyPaid && (
          <button
            onClick={async () => {
              if (!token || !teamId || !reg.id) return;
              try {
                const res = await fetch(`${API}/payments/checkout/team-entry`, {
                  method: 'POST',
                  headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
                  body: JSON.stringify({ teamId, eventRegistrationId: reg.id }),
                });
                const data = await res.json();
                if (data.url) window.location.href = data.url;
                else setRegError(data.error || 'Checkout unavailable');
              } catch { setRegError('Failed to start checkout'); }
            }}
            className="w-full py-3.5 rounded-xl text-xs font-black uppercase tracking-widest bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/10 flex items-center justify-center gap-2 transition-all"
          >
            <DollarSign className="w-4 h-4" />
            Pay Team Entry {reg.packagePrice ? `($${reg.packagePrice.toFixed(2)})` : ''}
          </button>
        )}

        {/* Upgrade package button */}
        {fullyPaid && reg.packageId && teamPackages.length > 0 && (() => {
          const higherPkg = teamPackages.find(p => p.price && reg.packagePrice && p.price > reg.packagePrice);
          if (!higherPkg) return null;
          const diff = (higherPkg.price || 0) - (reg.packagePrice || 0);
          return (
            <button
              onClick={async () => {
                if (!token || !teamId || !reg.id) return;
                try {
                  const res = await fetch(`${API}/payments/checkout/upgrade-package`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
                    body: JSON.stringify({ teamId, eventRegistrationId: reg.id, newPackageId: higherPkg.id }),
                  });
                  const data = await res.json();
                  if (data.url) window.location.href = data.url;
                  else setRegError(data.error || 'Upgrade unavailable');
                } catch { setRegError('Failed to start upgrade checkout'); }
              }}
              className="w-full py-3 rounded-xl text-xs font-black uppercase tracking-widest bg-emerald-500/10 text-emerald-400 hover:bg-emerald-500/20 border border-emerald-500/20 flex items-center justify-center gap-2 transition-all"
            >
              <ArrowUpRight className="w-4 h-4" /> Upgrade to {higherPkg.name} (+${diff.toFixed(2)})
            </button>
          );
        })()}

        <button
          onClick={onEdit}
          className="w-full py-3 rounded-xl text-xs font-black uppercase tracking-widest bg-zinc-800/60 text-zinc-300 hover:bg-zinc-700 border border-zinc-700/60 flex items-center justify-center gap-2 transition-all"
        >
          Edit Event Roster <ArrowRight className="w-4 h-4" />
        </button>
      </div>

      {regError && (
        <div className="bg-red-500/10 border border-red-500/20 p-3 rounded-xl">
          <p className="text-xs text-red-400 font-bold text-center">{regError}</p>
        </div>
      )}
    </motion.div>
  );
}


/* ═══════════════════════════════════════════════════════════════════════════════
   Registration Flow (multi-step)
   ═══════════════════════════════════════════════════════════════════════════════ */

function RegistrationFlow({
  regStep, setRegStep, activeEvent, setActiveEvent,
  divisions, selectedDivisionId, handleDivisionSelect,
  fullRoster, roster, verified, unverified, selectedDivisionName,
  teamPackages, selectedPackageId, setSelectedPackageId, selectedPackage,
  assignedPlayers, toggleAssignedPlayer,
  registrations, events,
  handleRegister, regError, isEditMode,
}: {
  regStep: number;
  setRegStep: (s: number) => void;
  activeEvent: TournamentEvent;
  setActiveEvent: (e: TournamentEvent | null) => void;
  divisions: TeamDivision[];
  selectedDivisionId: number | null;
  handleDivisionSelect: (divId: number | null) => void;
  fullRoster: Player[];
  roster: Player[];
  verified: Player[];
  unverified: Player[];
  selectedDivisionName?: string;
  teamPackages: EventPackage[];
  selectedPackageId: number | null;
  setSelectedPackageId: (id: number | null) => void;
  selectedPackage?: EventPackage;
  assignedPlayers: number[];
  toggleAssignedPlayer: (id: number) => void;
  registrations: EventRegistration[];
  events: TournamentEvent[];
  handleRegister: () => void;
  regError: string;
  isEditMode: boolean;
}) {
  return (
    <div className="space-y-6">
      {/* ── Progress bar ── */}
      <ProgressIndicator current={regStep} steps={STEPS} />

      <AnimatePresence mode="wait">
        {/* ── Step 0: Division ── */}
        {regStep === 0 && (
          <motion.div key="step-0" {...slideUp} className="space-y-5">
            <StepHeader
              number={1}
              title="Select Division"
              subtitle="Choose the division you're registering. Only players in this division will be shown."
            />
            {divisions.length === 0 ? (
              <div className="bg-yellow-500/5 border border-yellow-500/15 p-5 rounded-xl text-center">
                <p className="text-sm text-yellow-500 font-bold">No divisions found</p>
                <p className="text-xs text-zinc-500 mt-1">Proceeding with full roster.</p>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                {divisions.map(div => {
                  const isSelected = selectedDivisionId === div.id;
                  const playerCount = fullRoster.filter((p: Player) => {
                    const dn = p.divisionName || '';
                    return dn.toLowerCase() === div.name.toLowerCase();
                  }).length;

                  return (
                    <motion.button
                      key={div.id}
                      whileTap={{ scale: 0.98 }}
                      onClick={() => handleDivisionSelect(div.id)}
                      className={cn(
                        'p-4 rounded-xl border text-left transition-all duration-200',
                        isSelected
                          ? 'bg-yellow-500/10 border-yellow-500/30 shadow-lg shadow-yellow-500/5'
                          : 'bg-zinc-800/40 border-zinc-700/50 hover:border-zinc-600',
                      )}
                    >
                      <div className="flex items-center gap-3">
                        <div className={cn(
                          'w-11 h-11 rounded-xl flex items-center justify-center transition-colors',
                          isSelected ? 'bg-yellow-500/20' : 'bg-zinc-700/50',
                        )}>
                          <Layers className={cn('w-5 h-5', isSelected ? 'text-yellow-500' : 'text-zinc-400')} />
                        </div>
                        <div className="flex-1 min-w-0">
                          <p className={cn('text-sm font-bold', isSelected ? 'text-yellow-500' : 'text-white')}>{div.name}</p>
                          <p className="text-[10px] text-zinc-500 mt-0.5">{playerCount} players</p>
                        </div>
                        {isSelected && (
                          <motion.div initial={{ scale: 0 }} animate={{ scale: 1 }}>
                            <CircleCheck className="w-5 h-5 text-yellow-500" />
                          </motion.div>
                        )}
                      </div>
                    </motion.button>
                  );
                })}
              </div>
            )}
            <StepNav
              onBack={() => { setActiveEvent(null); setRegStep(0); }}
              onNext={() => setRegStep(1)}
              backLabel="Cancel"
              nextDisabled={divisions.length > 0 && !selectedDivisionId}
            />
          </motion.div>
        )}

        {/* ── Step 1: Roster ── */}
        {regStep === 1 && (
          <motion.div key="step-1" {...slideUp} className="space-y-5">
            <StepHeader
              number={2}
              title="Roster Snapshot"
              subtitle={
                selectedDivisionName
                  ? `${selectedDivisionName} division: ${roster.length} players (${verified.length} verified)`
                  : `${roster.length} players (${verified.length} verified, ${unverified.length} unverified)`
              }
            />
            {roster.length > 0 ? (
              <div className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl overflow-hidden">
                <div className="max-h-56 overflow-y-auto divide-y divide-zinc-800/40">
                  {roster.map((p: Player) => (
                    <div key={p.id} className="flex items-center justify-between px-4 py-2.5">
                      <div className="flex items-center gap-3 min-w-0">
                        <div className="w-8 h-8 rounded-lg bg-zinc-800 flex items-center justify-center shrink-0">
                          <span className="text-xs font-black text-zinc-400 uppercase">
                            {(p.firstName || p.name || '?')[0]}
                          </span>
                        </div>
                        <span className="text-sm text-white font-bold truncate">
                          {p.name || `${p.firstName || ''} ${p.lastName || ''}`}
                        </span>
                      </div>
                      <span className={cn(
                        'text-[10px] font-black uppercase tracking-widest shrink-0 ml-2',
                        p.isVerified ? 'text-emerald-400' : 'text-red-400',
                      )}>
                        {p.isVerified ? 'Verified' : 'Unverified'}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            ) : (
              <div className="bg-red-500/5 border border-red-500/15 p-5 rounded-xl text-center">
                <p className="text-sm text-red-400 font-bold">No players found in this division</p>
                <p className="text-xs text-zinc-500 mt-1">Go back and select a different division.</p>
              </div>
            )}
            <StepNav onBack={() => setRegStep(0)} onNext={() => setRegStep(2)} nextDisabled={roster.length === 0} />
          </motion.div>
        )}

        {/* ── Step 2: Package ── */}
        {regStep === 2 && (
          <motion.div key="step-2" {...slideUp} className="space-y-5">
            <StepHeader
              number={3}
              title="Select Package"
              subtitle="Choose a registration package for your team."
            />
            {teamPackages.length === 0 ? (
              <div className="bg-yellow-500/5 border border-yellow-500/15 p-5 rounded-xl text-center">
                <p className="text-sm text-yellow-500 font-bold">No packages available</p>
                <p className="text-xs text-zinc-500 mt-1">Contact an admin to set up pricing packages.</p>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-3">
                {teamPackages.map((pkg: EventPackage) => {
                  const isSelected = selectedPackageId === pkg.id;
                  return (
                    <motion.button
                      key={pkg.id}
                      whileTap={{ scale: 0.98 }}
                      onClick={() => setSelectedPackageId(pkg.id)}
                      className={cn(
                        'relative p-5 rounded-xl border-2 text-left transition-all duration-200',
                        isSelected
                          ? 'border-yellow-500 bg-yellow-500/5 shadow-lg shadow-yellow-500/5'
                          : 'border-zinc-700/50 bg-zinc-800/30 hover:border-zinc-600',
                      )}
                    >
                      <div className="flex items-start justify-between gap-4">
                        <div className="flex-1 min-w-0">
                          <div className="flex items-center gap-2">
                            <h5 className="font-black text-white uppercase tracking-wider text-sm">{pkg.name}</h5>
                            {pkg.isDefault && (
                              <span className="text-[9px] font-bold uppercase tracking-widest text-yellow-500 bg-yellow-500/10 px-1.5 py-0.5 rounded">
                                Popular
                              </span>
                            )}
                          </div>
                          {pkg.description && <p className="text-xs text-zinc-400 mt-1.5 leading-relaxed">{pkg.description}</p>}
                          {pkg.includes && (
                            <div className="mt-3 space-y-1.5">
                              {pkg.includes.split(',').map((item: string, i: number) => (
                                <div key={i} className="flex items-center gap-2 text-xs text-zinc-400">
                                  <Check className="w-3 h-3 text-emerald-400 shrink-0" />
                                  <span>{item.trim()}</span>
                                </div>
                              ))}
                            </div>
                          )}
                        </div>
                        <div className="text-right shrink-0">
                          <p className="text-2xl font-black text-yellow-500">${(pkg.price || 0).toFixed(2)}</p>
                          <p className="text-[10px] text-zinc-500 mt-0.5">per team</p>
                        </div>
                      </div>
                      {isSelected && (
                        <motion.div
                          initial={{ scale: 0 }}
                          animate={{ scale: 1 }}
                          className="absolute top-3 right-3"
                        >
                          <CircleCheck className="w-5 h-5 text-yellow-500" />
                        </motion.div>
                      )}
                    </motion.button>
                  );
                })}
              </div>
            )}
            <StepNav onBack={() => setRegStep(1)} onNext={() => setRegStep(3)} nextDisabled={!selectedPackageId && teamPackages.length > 0} />
          </motion.div>
        )}

        {/* ── Step 3: Assign Players ── */}
        {regStep === 3 && (
          <motion.div key="step-3" {...slideUp} className="space-y-5">
            <StepHeader
              number={4}
              title="Assign Players"
              subtitle={`Select players for this event. ${assignedPlayers.length} assigned so far.`}
            />

            {/* Select all / clear */}
            <div className="flex items-center justify-between">
              <button
                onClick={() => {
                  if (assignedPlayers.length === roster.length) {
                    // Deselect all — call toggle for each
                    roster.forEach((p: Player) => {
                      if (assignedPlayers.includes(p.id)) toggleAssignedPlayer(p.id);
                    });
                  } else {
                    // Select all
                    roster.forEach((p: Player) => {
                      if (!assignedPlayers.includes(p.id)) toggleAssignedPlayer(p.id);
                    });
                  }
                }}
                className="text-xs font-bold text-yellow-500 hover:text-yellow-400 transition-colors uppercase tracking-widest"
              >
                {assignedPlayers.length === roster.length ? 'Deselect All' : 'Select All'}
              </button>
              <span className="text-xs text-zinc-500 font-bold tabular-nums">
                {assignedPlayers.length} / {roster.length}
              </span>
            </div>

            <div className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl overflow-hidden">
              <div className="max-h-64 overflow-y-auto divide-y divide-zinc-800/40">
                {roster.map((p: Player) => {
                  const isAssigned = assignedPlayers.includes(p.id);
                  const otherEvents = registrations.filter((r: EventRegistration) =>
                    (r.eventId || r.event_id) !== activeEvent.id &&
                    (r.assignedPlayers || []).includes(p.id)
                  );
                  const clashEventNames = otherEvents.map((r: EventRegistration) => {
                    const ev = events.find((e: TournamentEvent) => e.id === (r.eventId || r.event_id));
                    return ev?.name || 'another event';
                  });

                  return (
                    <label
                      key={p.id}
                      className={cn(
                        'flex items-center justify-between px-4 py-3 cursor-pointer transition-colors',
                        isAssigned ? 'bg-yellow-500/5' : 'hover:bg-zinc-800/50',
                      )}
                    >
                      <div className="flex items-center gap-3 min-w-0">
                        <div className={cn(
                          'w-5 h-5 rounded border-2 flex items-center justify-center shrink-0 transition-all',
                          isAssigned
                            ? 'bg-yellow-500 border-yellow-500'
                            : 'border-zinc-600 bg-transparent',
                        )}>
                          {isAssigned && <Check className="w-3 h-3 text-black" />}
                        </div>
                        <div className="min-w-0">
                          <span className="text-sm text-white font-bold block truncate">
                            {p.name || `${p.firstName || ''} ${p.lastName || ''}`}
                          </span>
                          {clashEventNames.length > 0 && (
                            <span className="text-[10px] text-orange-400 block mt-0.5">
                              Also assigned to: {clashEventNames.join(', ')}
                            </span>
                          )}
                        </div>
                      </div>
                      <span className={cn(
                        'text-[10px] font-bold uppercase shrink-0 ml-2',
                        p.isVerified ? 'text-emerald-400' : 'text-zinc-500',
                      )}>
                        {p.isVerified ? 'Verified' : 'Unverified'}
                      </span>
                      <input
                        type="checkbox"
                        checked={isAssigned}
                        onChange={() => toggleAssignedPlayer(p.id)}
                        className="sr-only"
                      />
                    </label>
                  );
                })}
              </div>
            </div>
            <StepNav onBack={() => setRegStep(2)} onNext={() => setRegStep(4)} />
          </motion.div>
        )}

        {/* ── Step 4: Review ── */}
        {regStep === 4 && (
          <motion.div key="step-4" {...slideUp} className="space-y-5">
            <StepHeader
              number={5}
              title="Review & Confirm"
              subtitle="Double-check your registration details before confirming."
            />

            <div className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl p-5 space-y-3">
              {selectedDivisionName && (
                <SummaryRow icon={<Layers className="w-3.5 h-3.5" />} label="Division" value={selectedDivisionName} />
              )}
              {selectedPackage && (
                <SummaryRow
                  icon={<Package className="w-3.5 h-3.5" />}
                  label="Package"
                  value={`${selectedPackage.name} — $${(selectedPackage.price || 0).toFixed(2)}`}
                  valueClass="text-yellow-500"
                />
              )}
              <SummaryRow
                icon={<Users className="w-3.5 h-3.5" />}
                label="Players Assigned"
                value={`${assignedPlayers.length}`}
              />
            </div>

            <div className="bg-blue-500/5 border border-blue-500/15 p-4 rounded-xl">
              <p className="text-xs text-blue-400 text-center leading-relaxed">
                <span className="font-bold">Payment is handled separately</span> in the Payments tab after registration.
              </p>
            </div>

            <StepNav
              onBack={() => setRegStep(3)}
              onNext={handleRegister}
              nextLabel={isEditMode ? 'Update Registration' : 'Confirm Registration'}
            />

            {regError && (
              <div className="bg-red-500/10 border border-red-500/20 p-3 rounded-xl">
                <p className="text-xs text-red-400 font-bold text-center">{regError}</p>
              </div>
            )}
          </motion.div>
        )}

        {/* ── Step 5: Success ── */}
        {regStep === 5 && (
          <motion.div
            key="step-5"
            initial={{ opacity: 0, scale: 0.95 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{ duration: 0.5, ease: [0.23, 1, 0.32, 1] }}
            className="text-center py-6 space-y-5"
          >
            {/* Animated success icon */}
            <motion.div
              initial={{ scale: 0, rotate: -180 }}
              animate={{ scale: 1, rotate: 0 }}
              transition={{ delay: 0.15, duration: 0.6, type: 'spring', stiffness: 200 }}
              className="mx-auto w-20 h-20 rounded-full bg-emerald-500/10 border-2 border-emerald-500/20 flex items-center justify-center"
            >
              <motion.div
                initial={{ scale: 0 }}
                animate={{ scale: 1 }}
                transition={{ delay: 0.4, duration: 0.3, type: 'spring' }}
              >
                <CircleCheck className="w-10 h-10 text-emerald-400" />
              </motion.div>
            </motion.div>

            <div>
              <h4 className="text-2xl font-black text-white uppercase italic tracking-tighter">
                Registration Complete
              </h4>
              <p className="text-sm text-zinc-400 mt-2 max-w-xs mx-auto">
                Your team has been registered for <span className="text-white font-bold">{activeEvent.name}</span>.
              </p>
            </div>

            <motion.div
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.3 }}
              className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl p-4 space-y-2 text-left max-w-sm mx-auto"
            >
              {selectedDivisionName && (
                <SummaryRow icon={<Layers className="w-3.5 h-3.5" />} label="Division" value={selectedDivisionName} />
              )}
              {selectedPackage && (
                <SummaryRow
                  icon={<Package className="w-3.5 h-3.5" />}
                  label="Package"
                  value={`${selectedPackage.name} — $${(selectedPackage.price || 0).toFixed(2)}`}
                />
              )}
              <SummaryRow icon={<Users className="w-3.5 h-3.5" />} label="Players" value={`${assignedPlayers.length} assigned`} valueClass="text-emerald-400" />
            </motion.div>

            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              transition={{ delay: 0.5 }}
              className="bg-yellow-500/5 border border-yellow-500/15 p-3 rounded-xl max-w-sm mx-auto"
            >
              <p className="text-xs text-yellow-500 font-bold text-center">
                Complete payment in Payments tab to confirm your spot.
              </p>
            </motion.div>

            <motion.button
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.6 }}
              whileTap={{ scale: 0.97 }}
              onClick={() => { setActiveEvent(null); setRegStep(0); }}
              className="px-8 py-3 rounded-xl text-xs font-black uppercase tracking-widest bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/10 transition-all"
            >
              Done
            </motion.button>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}


/* ═══════════════════════════════════════════════════════════════════════════════
   Sub-components
   ═══════════════════════════════════════════════════════════════════════════════ */

/* ─── Progress indicator ─── */
function ProgressIndicator({ current, steps }: { current: number; steps: string[] }) {
  // Show as visual progress bar on mobile, step labels on larger screens
  const progress = Math.min(current / (steps.length - 1), 1) * 100;

  return (
    <div className="space-y-2">
      {/* Mobile: slim bar */}
      <div className="sm:hidden">
        <div className="flex items-center justify-between mb-1.5">
          <span className="text-[10px] font-black uppercase tracking-widest text-zinc-400">
            Step {Math.min(current + 1, steps.length)} of {steps.length}
          </span>
          <span className="text-[10px] font-bold text-yellow-500">
            {current < steps.length ? steps[current] : 'Done'}
          </span>
        </div>
        <div className="h-1 bg-zinc-800 rounded-full overflow-hidden">
          <motion.div
            className="h-full bg-gradient-to-r from-yellow-500 to-yellow-400 rounded-full"
            initial={{ width: 0 }}
            animate={{ width: `${progress}%` }}
            transition={{ duration: 0.4, ease: 'easeOut' }}
          />
        </div>
      </div>

      {/* Desktop: step labels */}
      <div className="hidden sm:flex items-center gap-1">
        {steps.map((step, i) => {
          const isDone = i < current;
          const isCurrent = i === current;
          return (
            <React.Fragment key={i}>
              <div className={cn(
                'flex items-center gap-1.5 px-3 py-2 rounded-lg text-[10px] font-bold uppercase tracking-widest transition-all',
                isCurrent && 'bg-yellow-500 text-black',
                isDone && 'bg-emerald-500/10 text-emerald-400',
                !isCurrent && !isDone && 'bg-zinc-800/50 text-zinc-500',
              )}>
                {isDone ? <Check className="w-3 h-3" /> : <span>{i + 1}.</span>}
                <span>{step}</span>
              </div>
              {i < steps.length - 1 && (
                <ChevronRight className={cn('w-3 h-3 shrink-0', isDone ? 'text-emerald-500/40' : 'text-zinc-700')} />
              )}
            </React.Fragment>
          );
        })}
      </div>
    </div>
  );
}

/* ─── Step header ─── */
function StepHeader({ number, title, subtitle }: { number: number; title: string; subtitle: string }) {
  return (
    <div className="text-center space-y-1">
      <h4 className="text-lg font-black text-white uppercase italic tracking-tight">
        {title}
      </h4>
      <p className="text-sm text-zinc-400 max-w-md mx-auto leading-relaxed">{subtitle}</p>
    </div>
  );
}

/* ─── Step navigation ─── */
function StepNav({
  onBack, onNext, backLabel, nextLabel, nextDisabled,
}: {
  onBack: () => void;
  onNext: () => void;
  backLabel?: string;
  nextLabel?: string;
  nextDisabled?: boolean;
}) {
  return (
    <div className="pt-3 flex justify-center gap-3">
      <motion.button
        whileTap={{ scale: 0.97 }}
        onClick={onBack}
        className="px-5 py-2.5 rounded-xl text-xs font-bold uppercase tracking-widest bg-zinc-800/60 text-zinc-300 hover:bg-zinc-700 border border-zinc-700/60 flex items-center gap-1.5 transition-all"
      >
        <ChevronLeft className="w-3 h-3" /> {backLabel || 'Back'}
      </motion.button>
      <motion.button
        whileTap={{ scale: 0.97 }}
        onClick={onNext}
        disabled={nextDisabled}
        className={cn(
          'px-5 py-2.5 rounded-xl text-xs font-black uppercase tracking-widest flex items-center gap-1.5 transition-all',
          'bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/10',
          'disabled:opacity-40 disabled:cursor-not-allowed disabled:shadow-none',
        )}
      >
        {nextLabel || 'Continue'} <ArrowRight className="w-3 h-3" />
      </motion.button>
    </div>
  );
}

/* ─── Summary row ─── */
function SummaryRow({
  icon, label, value, valueClass,
}: {
  icon: React.ReactNode;
  label: string;
  value: string;
  valueClass?: string;
}) {
  return (
    <div className="flex items-center justify-between py-1.5">
      <span className="flex items-center gap-2 text-sm text-zinc-400">
        <span className="text-zinc-500">{icon}</span>
        {label}
      </span>
      <span className={cn('text-sm font-bold', valueClass || 'text-white')}>{value}</span>
    </div>
  );
}
