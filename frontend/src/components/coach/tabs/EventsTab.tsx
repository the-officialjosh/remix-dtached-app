import type { Division, Team, Player, TeamStaffMember, EventRegistration, TournamentEvent, PaymentTier, EventPackage } from '../../../types';
import React, { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import {
  CalendarCheck, ArrowRight, MapPin,
  Clock, Trophy, Sparkles, Star, ChevronLeft,
  CircleCheck,
} from 'lucide-react';
import { api } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { useLanguage } from '../../../lib/LanguageContext';
import { cn, eventIsCurrent } from '../../../lib/utils';
import { useListContainerVariants, useListItemVariants } from '../../../lib/motionPresets';
import RegisteredView from './events/RegisteredView';
import RegistrationFlow from './events/RegistrationFlow';

export const STEPS = ['Division', 'Roster', 'Package', 'Assign', 'Review'];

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

/**
 * True when the player holds an ACTIVE assignment to `divisionName` (#962).
 * Matches against the full `divisionNames` set so a multi-division player shows
 * under each of their divisions; falls back to the single `divisionName` for
 * payloads that predate the set.
 */
export function playerMatchesDivision(
  p: Pick<Player, 'divisionNames' | 'divisionName'>,
  divisionName: string,
): boolean {
  const target = divisionName.toLowerCase();
  const names = p.divisionNames?.length
    ? p.divisionNames
    : (p.divisionName ? [p.divisionName] : []);
  return names.some(n => n.toLowerCase() === target);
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
    const s = new Date(start + 'T00:00:00');
    const startStr = s.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    if (!end || end === start) return startStr;
    const e = new Date(end + 'T00:00:00');
    const endStr = e.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
    return `${s.toLocaleDateString('en-US', { month: 'short', day: 'numeric' })} — ${endStr}, ${e.getFullYear()}`;
  } catch {
    return start;
  }
}

/* Stagger variants come from reduced-motion-aware hooks; see
 * `lib/motionPresets.ts`. Static slideUp variants for `<motion.div>` keys
 * still live here as they're not list-stagger related. */

export const slideUp = {
  initial: { opacity: 0, y: 20 },
  animate: { opacity: 1, y: 0, transition: { duration: 0.4, ease: [0.23, 1, 0.32, 1] as const } },
  exit: { opacity: 0, y: -12, transition: { duration: 0.2 } },
};

export default function EventsTab({ team }: { team: Team }) {
  const containerVariants = useListContainerVariants(0.08);
  const cardVariants = useListItemVariants();
  const [publishedEvents, setEvents] = useState<TournamentEvent[]>([]);
  const [loading, setLoading] = useState(true);
  const [activeEvent, setActiveEvent] = useState<TournamentEvent | null>(null);
  const [registrations, setRegistrations] = useState<EventRegistration[]>([]);
  const [regStep, setRegStep] = useState(0);
  const [isEditMode, setIsEditMode] = useState(false);
  const [tiers, setTiers] = useState<PaymentTier[]>([]);
  const [regError, setRegError] = useState('');

  // Division selection
  const [options, setOptions] = useState<{ eventId: number; divisions: Division[]; packages: EventPackage[] } | null>(null);
  const [optionsFailed, setOptionsFailed] = useState(false);
  const [selectedDivisionId, setSelectedDivisionId] = useState<number | null>(null);

  // Package selection
  const [selectedPackageId, setSelectedPackageId] = useState<number | null>(null);
  const [assignedPlayers, setAssignedPlayers] = useState<number[]>([]);

  const { token } = useAuth();
  const { t } = useLanguage();

  useEffect(() => {
    const load = async () => {
      try {
        const [evData, tiersData] = await Promise.all([
          api.events.getPublished().catch(() => []),
          api.payments.getTiers().catch(() => []),
        ]);
        setEvents(evData);
        setTiers(Array.isArray(tiersData) ? tiersData : []);

        if (token && team?.id) {
          const regsData = await api.events.getTeamRegistrations(team.id).catch(() => []);
          setRegistrations(regsData);
        }
      } catch (err) { console.warn('Failed to load events/tiers:', (err as Error).message); }
      setLoading(false);
    };
    load();
  }, [token, team?.id]);

  // The registration API expects event division IDs. Team divisions use a separate ID space.
  const eventId = activeEvent?.id;
  useEffect(() => {
    setOptions(null);
    setOptionsFailed(false);
    if (!eventId) return;
    let cancelled = false;
    Promise.all([api.events.getById(eventId), api.events.getTeamPackages(eventId)])
      .then(([event, packages]) => {
        if (!cancelled) setOptions({ eventId, divisions: event.divisions ?? [], packages });
      })
      .catch(() => { if (!cancelled) setOptionsFailed(true); });
    return () => { cancelled = true; };
  }, [eventId]);

  if (!team) return null;

  const divisions = options?.divisions ?? [];
  const teamPackages = options?.packages ?? [];
  const fullRoster = team.roster || [];
  const playersForDivision = (name: string) => fullRoster.filter(p => playerMatchesDivision(p, name));
  const selectedDivisionName = divisions.find(d => d.id === selectedDivisionId)?.name;
  const roster = selectedDivisionName ? playersForDivision(selectedDivisionName) : fullRoster;

  const unverified = roster.filter((p: Player) => !p.isVerified);
  const verified = roster.filter((p: Player) => p.isVerified);

  const getRegistration = (eventId: number) =>
    registrations.find((r: EventRegistration) => r.eventId === eventId || r.event_id === eventId);

  const isRegistered = (eventId: number) => !!getRegistration(eventId);

  const events = publishedEvents.filter(ev => isRegistered(ev.id) ||
    (eventIsCurrent(ev.endDate) && (!ev.registrationDeadline || eventIsCurrent(ev.registrationDeadline))));

  const openRegistration = (ev: TournamentEvent) => {
    setRegError('');
    setActiveEvent(ev);
    setIsEditMode(false);
    setRegStep(0);
    setSelectedDivisionId(null);
    setSelectedPackageId(null);
    setAssignedPlayers([]);
  };

  const openEditRegistration = (ev: TournamentEvent) => {
    const reg = getRegistration(ev.id);
    if (!reg) return;
    setRegError('');
    setActiveEvent(ev);
    setIsEditMode(true);
    setRegStep(0);
    setSelectedDivisionId(divisions.find(d => d.id === reg.divisionId)?.id ?? null);
    setSelectedPackageId(reg.packageId || null);
    setAssignedPlayers(reg.assignedPlayerIds ?? reg.assignedPlayers ?? []);
  };

  const toggleAssignedPlayer = (id: number) => {
    setAssignedPlayers(prev =>
      prev.includes(id) ? prev.filter(p => p !== id) : [...prev, id]
    );
  };

  const selectedPackage = teamPackages.find(p => p.id === selectedPackageId);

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

      const apiCall = isEditMode
        ? api.events.updateTeamRegistration(activeEvent.id, payload)
        : api.events.registerTeam(activeEvent.id, payload);
      const newReg = await apiCall;
      setRegStep(5);
      setRegError('');
      setRegistrations(prev => {
        const filtered = prev.filter(r => r.eventId !== newReg.eventId);
        return [...filtered, newReg];
      });
    } catch (err: unknown) {
      setRegError(err instanceof Error ? err.message : 'Failed to register/update team.');
    }
  };

  const handleDivisionSelect = (divId: number | null) => {
    if (divId === selectedDivisionId) return;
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
                                <Clock className="w-3 h-3" /> {(reg?.packagePrice ?? 0) > 0 ? t('coach.payments.due') : t('coach.payments.checkout_unavailable')}
                              </span>
                            )
                          ) : (
                            <span className="inline-flex items-center gap-1 text-[10px] font-black uppercase tracking-widest text-white/70 bg-content-heading/10 backdrop-blur-md px-2.5 py-1 rounded-lg">
                              {t('events.status.open')}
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
                        </div>

                        {/* CTA */}
                        <button
                          onClick={() => openRegistration(ev)}
                          className={cn(
                            'w-full py-3 rounded-xl text-xs font-black uppercase tracking-widest',
                            'flex items-center justify-center gap-2 transition-all duration-200',
                            registered
                              ? 'bg-zinc-800/80 text-white hover:bg-zinc-700 border border-zinc-700/60'
                              : 'bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/10 hover:shadow-yellow-500/20',
                          )}
                        >
                          {registered ? t('events.view_details') : t('coach.events.register_team')}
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
                {optionsFailed ? (
                  <p role="alert">{t('coach.events.options_error')}</p>
                ) : options?.eventId !== activeEvent.id ? (
                  <p role="status">{t('common.loading')}</p>
                ) : isRegistered(activeEvent.id) && !isEditMode ? (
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
                    playersForDivision={playersForDivision}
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
