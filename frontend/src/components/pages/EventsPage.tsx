import type { Division, EventPackage } from '../../types';
import React, { useState, useEffect } from 'react';
import {
  Calendar, MapPin, Users, Trophy, Clock, DollarSign,
  ChevronRight, ChevronLeft, Tent, Award, Shield, Check,
  AlertTriangle, Zap,
} from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { cn } from '../../lib/utils';
import { API_URL as API } from '../../lib/api';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';

/* ──────────────────────────── Types ──────────────────────────── */

interface Event {
  id: number; name: string; nameFr?: string;
  description?: string; descriptionFr?: string;
  location?: string; city?: string; provinceState?: string;
  startDate: string; endDate: string;
  registrationDeadline?: string; format: string; status: string;
  maxTeams?: number; entryFee?: number; bannerUrl?: string;
  registeredTeams?: number; eventType?: string;
  requiredFields?: string; divisions?: Division[]; packages?: EventPackage[];
}

/* ──────────────────────────── Helpers ─────────────────────────── */

/** Stagger delay for card entrance animations */
const stagger = (i: number) => i * 0.08;

/** Registration-status derived from deadline */
function getRegStatus(deadline?: string) {
  if (!deadline) return 'open' as const;
  const dl = new Date(deadline + 'T23:59:59');
  const now = new Date();
  if (dl < now) return 'closed' as const;
  const daysLeft = Math.ceil((dl.getTime() - now.getTime()) / 86_400_000);
  if (daysLeft <= 5) return 'closing_soon' as const;
  return 'open' as const;
}

/* ──────────────────────────── Component ──────────────────────── */

export default function EventsPage({ preSelectedEventId }: { preSelectedEventId?: number | null }) {
  const { isAuthenticated, user, token } = useAuth();
  const { t, language } = useLanguage();

  const eventName = (e: Event) => (language === 'fr' && e.nameFr) ? e.nameFr : e.name;
  const eventDesc = (e: Event) => (language === 'fr' && e.descriptionFr) ? e.descriptionFr : e.description;

  const [events, setEvents] = useState<Event[]>([]);
  const [loading, setLoading] = useState(true);
  const [selectedEvent, setSelectedEvent] = useState<Event | null>(null);
  const [regStep, setRegStep] = useState(0); // 0=browse, 1=intent, 2=submitting, 3=done
  const [submitting, setSubmitting] = useState(false);
  const [regMessage, setRegMessage] = useState('');

  const [form, setForm] = useState({
    firstName: '', lastName: '', dob: '', gender: '', position: '',
    height: '', weight: '', city: '', provinceState: '',
    jerseySize: '', shortsSize: '', hasTeam: false, teamName: '',
    category: '', videoUrl: '', photo: '', playerPhoto: '',
    divisionId: '', packageId: '',
  });

  /* ── Fetch published events ── */
  useEffect(() => {
    fetch(`${API}/events/published`)
      .then(r => r.ok ? r.json() : [])
      .then(setEvents)
      .catch((err) => { console.warn('Failed to load events:', err.message); })
      .finally(() => setLoading(false));
  }, []);

  /* ── Auto-select from landing page link ── */
  useEffect(() => {
    if (!preSelectedEventId || events.length === 0) return;
    const match = events.find(e => e.id === preSelectedEventId);
    if (match) selectEvent(match);
  }, [preSelectedEventId, events]);

  /* ── Autofill profile data when entering registration ── */
  useEffect(() => {
    if (!isAuthenticated || !token || regStep !== 1) return;
    fetch(`${API}/my/profile`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : null)
      .then(data => {
        if (!data) return;
        setForm(prev => ({
          ...prev,
          firstName: prev.firstName || data.firstName || '',
          lastName: prev.lastName || data.lastName || '',
          position: prev.position || data.position || '',
          height: prev.height || data.height || '',
          weight: prev.weight || data.weight || '',
          city: prev.city || data.city || '',
          provinceState: prev.provinceState || data.province || '',
          dob: prev.dob || data.dob || '',
          gender: prev.gender || data.gender || '',
        }));
      })
      .catch((err) => { console.warn('Failed to load profile:', err.message); });
  }, [isAuthenticated, token, regStep]);

  /* ── Select event + fetch full detail ── */
  const selectEvent = async (event: Event) => {
    try {
      const res = await fetch(`${API}/events/${event.id}`);
      if (res.ok) {
        const detail = await res.json();
        setSelectedEvent({ ...event, ...detail });
      } else {
        setSelectedEvent(event);
      }
    } catch {
      setSelectedEvent(event);
    }
  };

  const startRegistration = () => {
    if (!isAuthenticated) return;
    setRegStep(1);
    setRegMessage('');
  };

  const handleSubmit = async () => {
    if (!selectedEvent || !token) return;
    setRegStep(2);
    setSubmitting(true);
    try {
      const body: Record<string, unknown> = {
        divisionId: form.divisionId ? parseInt(form.divisionId) : null,
      };
      const res = await fetch(`${API}/events/${selectedEvent.id}/register/player`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify(body),
      });
      const data = await res.json();
      if (res.ok) {
        setTimeout(() => { setRegStep(3); setSubmitting(false); }, 1500);
      } else {
        setRegMessage(data.message || data.error || 'Registration failed');
        setRegStep(1);
        setSubmitting(false);
      }
    } catch {
      setRegMessage('Registration failed');
      setRegStep(1);
      setSubmitting(false);
    }
  };

  const closeRegistration = () => {
    setSelectedEvent(null);
    setRegStep(0);
    setRegMessage('');
    setForm({
      firstName: '', lastName: '', dob: '', gender: '', position: '',
      height: '', weight: '', city: '', provinceState: '',
      jerseySize: '', shortsSize: '', hasTeam: false, teamName: '',
      category: '', videoUrl: '', photo: '', playerPhoto: '',
      divisionId: '', packageId: '',
    });
  };

  const getEventIcon = (name: string, eventType?: string) => {
    if (eventType === 'CAMP' || name.toLowerCase().includes('camp')) return Tent;
    if (eventType === 'TOURNAMENT' || name.toLowerCase().includes('tournament')) return Trophy;
    return Award;
  };

  const formatDate = (d: string) => {
    try {
      return new Date(d + 'T00:00:00').toLocaleDateString(
        language === 'fr' ? 'fr-CA' : 'en-US',
        { month: 'short', day: 'numeric', year: 'numeric' },
      );
    } catch { return d; }
  };

  /* ──────────── Loading skeleton ──────────── */
  if (loading) {
    return (
      <div className="flex justify-center py-24">
        <div className="w-10 h-10 border-4 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  /* ================================================================
     REGISTRATION FLOW — Declare Intent
     ================================================================ */
  if (selectedEvent && regStep > 0) {
    return (
      <div className="max-w-2xl mx-auto px-4 py-8 md:py-12">
        <AnimatePresence mode="wait">

          {/* ───── Step 1: Declare Intent ───── */}
          {regStep === 1 && (
            <motion.div
              key="intent"
              initial={{ opacity: 0, y: 24 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -16 }}
              transition={{ duration: 0.35, ease: [.22,1,.36,1] }}
              className="space-y-6"
            >
              {/* Header */}
              <div className="text-center space-y-1">
                <h2 className="text-3xl sm:text-4xl font-black text-white italic uppercase tracking-tighter">
                  {t('events.reg.declare_intent')}
                </h2>
                <p className="text-zinc-500 text-sm">{eventName(selectedEvent)}</p>
              </div>

              {/* Event summary card — glass */}
              <div className="bg-white/[0.04] backdrop-blur-xl border border-white/[0.06] rounded-2xl p-5 space-y-3">
                <div className="flex items-center gap-3 text-sm text-zinc-400">
                  <Calendar className="w-4 h-4 text-yellow-500 shrink-0" />
                  <span>
                    {formatDate(selectedEvent.startDate)}
                    {selectedEvent.endDate && selectedEvent.endDate !== selectedEvent.startDate
                      ? ` — ${formatDate(selectedEvent.endDate)}`
                      : ''}
                  </span>
                </div>
                {selectedEvent.city && (
                  <div className="flex items-center gap-3 text-sm text-zinc-400">
                    <MapPin className="w-4 h-4 text-yellow-500 shrink-0" />
                    <span>{selectedEvent.city}{selectedEvent.provinceState ? `, ${selectedEvent.provinceState}` : ''}</span>
                  </div>
                )}
                <div className="flex items-center gap-3 text-sm text-zinc-400">
                  <Users className="w-4 h-4 text-yellow-500 shrink-0" />
                  <span>
                    {t('events.reg.registering_as')}: <span className="text-white font-bold">{user?.firstName} {user?.lastName}</span>
                  </span>
                </div>
              </div>

              {/* Division selector */}
              {selectedEvent.divisions && selectedEvent.divisions.length > 0 && (
                <div>
                  <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-2 block">
                    {t('events.reg.division_preference')}
                  </label>
                  <div className="grid grid-cols-2 gap-3">
                    {selectedEvent.divisions.map((d: Division) => {
                      const selected = form.divisionId === String(d.id);
                      return (
                        <button
                          key={d.id}
                          onClick={() => setForm({ ...form, divisionId: String(d.id) })}
                          className={cn(
                            'relative p-4 rounded-2xl border-2 transition-all duration-200 text-left overflow-hidden',
                            selected
                              ? 'border-yellow-500 bg-yellow-500/10 shadow-[0_0_24px_-6px_rgba(234,179,8,0.25)]'
                              : 'border-white/[0.06] bg-white/[0.03] hover:border-white/[0.12]',
                          )}
                        >
                          {selected && (
                            <div className="absolute top-2 right-2 w-5 h-5 bg-yellow-500 rounded-full flex items-center justify-center">
                              <Check className="w-3 h-3 text-black" />
                            </div>
                          )}
                          <p className="text-white font-bold text-sm">{language === 'fr' && d.nameFr ? d.nameFr : d.name}</p>
                          {d.ageGroup && <p className="text-zinc-500 text-xs mt-0.5">{d.ageGroup}</p>}
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}

              {/* Requirements */}
              <div className="bg-white/[0.03] border border-white/[0.06] rounded-xl p-4 space-y-2.5">
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest">
                  {t('events.reg.requirements')}
                </p>
                <div className="flex items-start gap-2.5 text-xs text-zinc-400">
                  <Shield className="w-3.5 h-3.5 text-yellow-500 shrink-0 mt-0.5" />
                  <span>{t('events.reg.req_id')}</span>
                </div>
                <div className="flex items-start gap-2.5 text-xs text-zinc-400">
                  <Shield className="w-3.5 h-3.5 text-yellow-500 shrink-0 mt-0.5" />
                  <span>{t('events.reg.req_waiver')}</span>
                </div>
              </div>

              {/* Team notice */}
              <div className="bg-yellow-500/[0.06] border border-yellow-500/20 rounded-xl p-4">
                <p className="text-xs text-yellow-500 text-center font-bold leading-relaxed">
                  {t('events.reg.team_notice')}
                </p>
              </div>

              {/* Error message */}
              {regMessage && (
                <div className="px-4 py-3 rounded-xl text-sm font-bold bg-red-500/10 text-red-400 border border-red-500/20">
                  {regMessage}
                </div>
              )}

              {/* Actions */}
              <div className="flex gap-3 pt-2">
                <button
                  onClick={closeRegistration}
                  className="flex-1 py-4 text-zinc-500 font-bold uppercase text-sm tracking-wider hover:text-white transition-colors"
                >
                  {t('common.cancel')}
                </button>
                <button
                  onClick={handleSubmit}
                  className="flex-[2] py-4 bg-yellow-500 text-black font-black uppercase text-sm tracking-widest rounded-2xl hover:bg-yellow-400 active:scale-[0.98] transition-all"
                >
                  {t('events.reg.declare_intent_cta')}
                </button>
              </div>
            </motion.div>
          )}

          {/* ───── Step 2: Submitting animation ───── */}
          {regStep === 2 && (
            <motion.div
              key="submitting"
              initial={{ opacity: 0, scale: 0.92 }}
              animate={{ opacity: 1, scale: 1 }}
              transition={{ duration: 0.4, ease: [.22,1,.36,1] }}
              className="text-center space-y-8 py-12"
            >
              <div className="relative w-36 h-36 mx-auto">
                <div className="absolute inset-0 border-4 border-yellow-500 rounded-full animate-ping opacity-20" />
                <div className="absolute inset-0 border-4 border-yellow-500/40 rounded-full animate-pulse" />
                <div className="absolute inset-0 flex items-center justify-center">
                  <Shield className="w-14 h-14 text-yellow-500" />
                </div>
              </div>
              <div>
                <h2 className="text-2xl sm:text-3xl font-black text-white italic uppercase tracking-tighter mb-2">
                  {t('events.reg.processing')}
                </h2>
                <p className="text-zinc-500 text-sm">{t('events.reg.submitting')}</p>
              </div>
              <div className="w-full max-w-xs mx-auto bg-zinc-800 h-1.5 rounded-full overflow-hidden">
                <motion.div
                  initial={{ width: 0 }}
                  animate={{ width: '100%' }}
                  transition={{ duration: 1.5, ease: 'easeInOut' }}
                  className="bg-yellow-500 h-full rounded-full"
                />
              </div>
            </motion.div>
          )}

          {/* ───── Step 3: Success / celebratory ───── */}
          {regStep === 3 && (
            <motion.div
              key="success"
              initial={{ opacity: 0, scale: 0.9 }}
              animate={{ opacity: 1, scale: 1 }}
              transition={{ duration: 0.5, ease: [.22,1,.36,1] }}
              className="text-center space-y-8 py-12"
            >
              {/* Celebratory ring */}
              <div className="relative w-28 h-28 mx-auto">
                <motion.div
                  initial={{ scale: 0, opacity: 0 }}
                  animate={{ scale: 1, opacity: 1 }}
                  transition={{ delay: 0.2, duration: 0.6, ease: [.22,1,.36,1] }}
                  className="absolute inset-0 rounded-full bg-yellow-500/20 blur-xl"
                />
                <motion.div
                  initial={{ scale: 0 }}
                  animate={{ scale: 1 }}
                  transition={{ delay: 0.1, type: 'spring', stiffness: 200, damping: 15 }}
                  className="relative w-28 h-28 bg-yellow-500 rounded-full flex items-center justify-center shadow-[0_0_60px_-10px_rgba(234,179,8,0.5)]"
                >
                  <Check className="w-12 h-12 text-black" strokeWidth={3} />
                </motion.div>
              </div>

              <div className="space-y-2">
                <motion.h2
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: 0.3 }}
                  className="text-3xl sm:text-4xl font-black text-white italic uppercase tracking-tighter"
                >
                  {t('events.reg.intent_registered')}
                </motion.h2>
                <motion.p
                  initial={{ opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: 0.4 }}
                  className="text-zinc-500 max-w-md mx-auto text-sm leading-relaxed"
                >
                  {t('events.reg.intent_desc')}{' '}
                  <span className="text-white font-bold">{eventName(selectedEvent)}</span>.
                </motion.p>
              </div>

              {/* Next steps card */}
              <motion.div
                initial={{ opacity: 0, y: 12 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.5 }}
                className="bg-white/[0.04] backdrop-blur-xl border border-white/[0.06] rounded-xl p-5 max-w-sm mx-auto text-left"
              >
                <p className="text-[10px] text-yellow-500 uppercase font-black tracking-widest mb-1.5">
                  {t('events.reg.next_step')}
                </p>
                <p className="text-xs text-zinc-400 leading-relaxed">
                  {t('events.reg.next_step_desc')}
                </p>
              </motion.div>

              <motion.button
                initial={{ opacity: 0, y: 12 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.6 }}
                onClick={closeRegistration}
                className="w-full max-w-sm mx-auto block py-4 bg-yellow-500 text-black font-black uppercase text-sm tracking-widest rounded-2xl hover:bg-yellow-400 active:scale-[0.98] transition-all"
              >
                {t('events.back_to_events')}
              </motion.button>
            </motion.div>
          )}
        </AnimatePresence>
      </div>
    );
  }

  /* ================================================================
     EVENT DETAIL VIEW
     ================================================================ */
  if (selectedEvent && regStep === 0) {
    const regStatus = getRegStatus(selectedEvent.registrationDeadline);

    return (
      <motion.div
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        transition={{ duration: 0.35 }}
        className="max-w-3xl mx-auto px-4 py-6 md:py-12 space-y-6"
      >
        {/* Back button */}
        <button
          onClick={closeRegistration}
          className="flex items-center gap-1.5 text-zinc-500 hover:text-white text-xs font-bold uppercase tracking-widest transition-colors"
        >
          <ChevronLeft className="w-4 h-4" /> {t('events.back_to_events')}
        </button>

        {/* ── Hero banner ── */}
        <div className="preserve-overlay relative rounded-2xl sm:rounded-3xl overflow-hidden">
          <div className="relative h-52 sm:h-64 md:h-72">
            {(() => {
              const bannerSrc = selectedEvent.bannerUrl || '/tournoi.png';
              return (
                <img
                  src={bannerSrc}
                  alt={selectedEvent.name}
                  className="absolute inset-0 w-full h-full object-cover"
                />
              );
            })()}
            <div className="absolute inset-0 bg-gradient-to-t from-black via-black/50 to-transparent" />

            {/* Status badge — top left */}
            <div className="absolute top-4 left-4">
              <StatusIndicator status={regStatus} t={t} />
            </div>

            {/* Event type — top right */}
            <div className="absolute top-4 right-4">
              <span className={cn(
                'text-[10px] font-black uppercase tracking-widest px-3 py-1.5 rounded-lg backdrop-blur-md',
                selectedEvent.eventType === 'CAMP'
                  ? 'bg-orange-500/20 text-orange-400 border border-orange-500/20'
                  : 'bg-blue-500/20 text-blue-400 border border-blue-500/20',
              )}>
                {selectedEvent.eventType || 'EVENT'}
              </span>
            </div>

            {/* Title + price overlay */}
            <div className="absolute bottom-0 left-0 right-0 p-5 sm:p-8">
              <div className="flex items-end justify-between gap-4">
                <div className="flex-1 min-w-0">
                  <h1 className="text-2xl sm:text-3xl md:text-4xl font-black text-white uppercase italic tracking-tighter leading-[0.95]">
                    {eventName(selectedEvent)}
                  </h1>
                </div>
                {(() => {
                  const pkgs = selectedEvent.packages || [];
                  const minPrice = pkgs.length > 0 ? Math.min(...pkgs.map(p => (p.priceCents || 0) / 100)) : selectedEvent.entryFee;
                  return minPrice != null && minPrice > 0 ? (
                    <div className="shrink-0 text-right">
                      <p className="text-2xl sm:text-3xl font-black text-yellow-500">${minPrice}</p>
                      <p className="text-[10px] text-zinc-400 uppercase tracking-wider">{pkgs.length > 0 ? 'per team' : t('events.per_player')}</p>
                    </div>
                  ) : null;
                })()}
              </div>
            </div>
          </div>
        </div>

        {/* ── Description ── */}
        {eventDesc(selectedEvent) && (
          <motion.p
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.1 }}
            className="text-zinc-400 text-sm sm:text-base leading-relaxed"
          >
            {eventDesc(selectedEvent)}
          </motion.p>
        )}

        {/* ── Key info grid ── */}
        <motion.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.15 }}
          className="grid grid-cols-2 gap-3"
        >
          <InfoTile
            icon={<Calendar className="w-4 h-4 text-yellow-500" />}
            label={t('events.dates')}
            value={`${formatDate(selectedEvent.startDate)} — ${formatDate(selectedEvent.endDate)}`}
          />
          {selectedEvent.city && (
            <InfoTile
              icon={<MapPin className="w-4 h-4 text-yellow-500" />}
              label={t('events.location')}
              value={`${selectedEvent.city}${selectedEvent.provinceState ? `, ${selectedEvent.provinceState}` : ''}`}
            />
          )}
          <InfoTile
            icon={<Users className="w-4 h-4 text-yellow-500" />}
            label={t('events.format')}
            value={selectedEvent.format}
          />
          {selectedEvent.registrationDeadline && (
            <InfoTile
              icon={<Clock className="w-4 h-4 text-yellow-500" />}
              label={t('events.deadline')}
              value={formatDate(selectedEvent.registrationDeadline)}
            />
          )}
        </motion.div>

        {/* ── Divisions ── */}
        {selectedEvent.divisions && selectedEvent.divisions.length > 0 && (
          <motion.div
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.2 }}
          >
            <h3 className="text-[10px] font-black text-zinc-500 uppercase tracking-widest mb-3">
              {t('events.divisions')}
            </h3>
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
              {selectedEvent.divisions.map((d: Division) => (
                <div
                  key={d.id}
                  className="bg-white/[0.04] border border-white/[0.06] rounded-xl px-4 py-3"
                >
                  <span className="text-white font-bold text-sm">
                    {language === 'fr' && d.nameFr ? d.nameFr : d.name}
                  </span>
                  {d.ageGroup && (
                    <span className="text-zinc-500 text-xs block mt-0.5">{d.ageGroup}</span>
                  )}
                </div>
              ))}
            </div>
          </motion.div>
        )}

        {/* ── Packages / Pricing ── */}
        {selectedEvent.packages && selectedEvent.packages.length > 0 && (
          <motion.div
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.25 }}
          >
            <h3 className="text-[10px] font-black text-zinc-500 uppercase tracking-widest mb-3">
              {t('events.packages')}
            </h3>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
              {selectedEvent.packages.map((pkg: EventPackage) => (
                <div
                  key={pkg.id}
                  className="bg-white/[0.04] backdrop-blur-xl border border-white/[0.06] rounded-2xl p-5 space-y-2 hover:border-yellow-500/20 transition-colors"
                >
                  <p className="text-2xl font-black text-yellow-400">${pkg.price}</p>
                  <p className="text-white font-bold text-sm">
                    {language === 'fr' && pkg.nameFr ? pkg.nameFr : pkg.name}
                  </p>
                  <p className="text-zinc-500 text-xs leading-relaxed">
                    {language === 'fr' && pkg.descriptionFr ? pkg.descriptionFr : pkg.description}
                  </p>
                </div>
              ))}
            </div>
          </motion.div>
        )}

        {/* ── Requirements ── */}
        <motion.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.3 }}
          className="bg-white/[0.03] border border-white/[0.06] rounded-xl p-4 space-y-2.5"
        >
          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest">
            {t('events.reg.requirements')}
          </p>
          <div className="flex items-start gap-2.5 text-xs text-zinc-400">
            <Shield className="w-3.5 h-3.5 text-yellow-500 shrink-0 mt-0.5" />
            <span>{t('events.reg.req_id')}</span>
          </div>
          <div className="flex items-start gap-2.5 text-xs text-zinc-400">
            <Shield className="w-3.5 h-3.5 text-yellow-500 shrink-0 mt-0.5" />
            <span>{t('events.reg.req_waiver')}</span>
          </div>
        </motion.div>

        {/* ── CTA ── */}
        <motion.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.35 }}
          className="pt-2 pb-4"
        >
          {(() => {
            if (regStatus === 'closed') {
              return (
                <div className="text-center space-y-3">
                  <p className="text-zinc-500 font-medium text-sm">
                    {t('events.status.closed_on')} {formatDate(selectedEvent.registrationDeadline!)}
                  </p>
                  <div className="w-full py-4 bg-zinc-800/60 text-zinc-600 font-black uppercase text-sm tracking-widest rounded-2xl text-center cursor-not-allowed">
                    {t('events.status.closed')}
                  </div>
                </div>
              );
            }
            if (isAuthenticated) {
              return (
                <button
                  onClick={startRegistration}
                  className="group w-full py-4 bg-yellow-500 text-black font-black uppercase text-sm sm:text-base tracking-widest rounded-2xl hover:bg-yellow-400 active:scale-[0.98] transition-all flex items-center justify-center gap-2"
                >
                  <Zap className="w-5 h-5 transition-transform group-hover:rotate-12" />
                  {t('events.register_now')}
                </button>
              );
            }
            return (
              <div className="text-center space-y-3">
                <p className="text-zinc-500 text-sm">{t('events.sign_in_to_register')}</p>
                <div className="w-full py-4 bg-zinc-800/60 text-zinc-500 font-black uppercase text-sm tracking-widest rounded-2xl text-center">
                  {t('events.sign_in_required')}
                </div>
              </div>
            );
          })()}
        </motion.div>
      </motion.div>
    );
  }

  /* ================================================================
     EVENT LISTING — Browse all events
     ================================================================ */
  const now = new Date();
  const upcoming = events
    .filter(e => new Date(e.endDate) >= now)
    .sort((a, b) => new Date(a.startDate).getTime() - new Date(b.startDate).getTime());

  return (
    <div className="px-4 space-y-8">
      {/* ── Page header ── */}
      <motion.div
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.5, ease: [.22,1,.36,1] }}
        className="text-center space-y-3"
      >
        <h1 className="text-4xl sm:text-5xl md:text-6xl font-black text-white uppercase italic tracking-tighter leading-[0.95]">
          {t('events.title')}{' '}
          <span className="text-yellow-500">{t('events.tournaments')}</span>
        </h1>
        <p className="text-zinc-500 text-sm sm:text-base max-w-xl mx-auto leading-relaxed">
          {t('events.browse_desc')}
        </p>
      </motion.div>

      {/* ── Empty state ── */}
      {upcoming.length === 0 && (
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.1 }}
          className="text-center py-16 sm:py-20"
        >
          {/* Illustrative empty state */}
          <div className="relative w-32 h-32 mx-auto mb-6">
            <div className="absolute inset-0 bg-yellow-500/5 rounded-full" />
            <div className="absolute inset-0 flex items-center justify-center">
              <Calendar className="w-14 h-14 text-zinc-700" />
            </div>
            {/* Decorative dots */}
            <div className="absolute top-2 right-4 w-2 h-2 bg-yellow-500/30 rounded-full" />
            <div className="absolute bottom-6 left-2 w-1.5 h-1.5 bg-yellow-500/20 rounded-full" />
            <div className="absolute top-8 left-0 w-1 h-1 bg-yellow-500/15 rounded-full" />
          </div>
          <h3 className="text-xl sm:text-2xl font-black text-white uppercase italic tracking-tighter">
            {t('events.no_upcoming')}
          </h3>
          <p className="text-zinc-500 text-sm mt-2 max-w-xs mx-auto">
            {t('events.check_back')}
          </p>
        </motion.div>
      )}

      {/* ── Event cards grid ── */}
      {upcoming.length > 0 && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 sm:gap-5">
          {upcoming.map((event, i) => {
            const regStatus = getRegStatus(event.registrationDeadline);
            return (
              <motion.div
                key={event.id}
                initial={{ opacity: 0, y: 20 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: stagger(i), duration: 0.45, ease: [.22,1,.36,1] }}
              >
                <EventCard
                  event={event}
                  regStatus={regStatus}
                  eventName={eventName(event)}
                  eventDesc={eventDesc(event)}
                  formatDate={formatDate}
                  onClick={() => selectEvent(event)}
                  getEventIcon={getEventIcon}
                  t={t}
                />
              </motion.div>
            );
          })}
        </div>
      )}
    </div>
  );
}

/* ══════════════════════════════════════════════════════════════════
   SUB-COMPONENTS
   ══════════════════════════════════════════════════════════════════ */

/** Glass-morphism event card */
function EventCard({
  event, regStatus, eventName, eventDesc, formatDate, onClick, getEventIcon, t,
}: {
  event: Event;
  regStatus: 'open' | 'closing_soon' | 'closed';
  eventName: string;
  eventDesc?: string;
  formatDate: (d: string) => string;
  onClick: () => void;
  getEventIcon: (name: string, eventType?: string) => React.ElementType;
  t: (key: string) => string;
}) {
  const Icon = getEventIcon(event.name, event.eventType);

  return (
    <button
      onClick={onClick}
      className="group w-full text-left bg-white/[0.03] backdrop-blur-xl border border-white/[0.06] rounded-2xl overflow-hidden hover:border-yellow-500/20 transition-all duration-300 hover:shadow-[0_8px_40px_-12px_rgba(234,179,8,0.12)]"
    >
      {/* Card banner */}
      <div className="preserve-overlay relative h-40 sm:h-44 overflow-hidden">
        {(() => {
          const bannerSrc = event.bannerUrl || '/tournoi.png';
          return (
            <>
              <img
                src={bannerSrc}
                alt={event.name}
                className="absolute inset-0 w-full h-full object-cover transition-transform duration-500 group-hover:scale-105"
              />
              <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/20 to-transparent" />
            </>
          );
        })()}

        {/* Status indicator — top left */}
        <div className="absolute top-3 left-3">
          <StatusIndicator status={regStatus} t={t} size="sm" />
        </div>

        {/* Price — top right (from packages or fallback to entryFee) */}
        {(() => {
          const pkgs = event.packages || [];
          const minPrice = pkgs.length > 0 ? Math.min(...pkgs.map(p => (p.priceCents || 0) / 100)) : event.entryFee;
          return minPrice != null && minPrice > 0 ? (
            <div className="absolute top-3 right-3 bg-black/50 backdrop-blur-md rounded-lg px-2.5 py-1 flex items-center gap-1">
              <DollarSign className="w-3 h-3 text-yellow-500" />
              <span className="text-yellow-500 text-xs font-black">{minPrice}</span>
            </div>
          ) : null;
        })()}

        {/* Event name on banner */}
        <div className="absolute bottom-3 left-3 right-3">
          <h3 className="text-lg sm:text-xl font-black text-white uppercase italic tracking-tight leading-[1.05]">
            {eventName}
          </h3>
        </div>
      </div>

      {/* Card body */}
      <div className="p-4 space-y-3">
        {/* Description (truncated) */}
        {eventDesc && (
          <p className="text-zinc-500 text-xs leading-relaxed line-clamp-2">{eventDesc}</p>
        )}

        {/* Meta info */}
        <div className="space-y-1.5">
          <div className="flex items-center gap-2 text-xs text-zinc-400">
            <Calendar className="w-3.5 h-3.5 text-yellow-500/60 shrink-0" />
            <span>{formatDate(event.startDate)} — {formatDate(event.endDate)}</span>
          </div>
          {event.city && (
            <div className="flex items-center gap-2 text-xs text-zinc-400">
              <MapPin className="w-3.5 h-3.5 text-yellow-500/60 shrink-0" />
              <span>{event.city}{event.provinceState ? `, ${event.provinceState}` : ''}</span>
            </div>
          )}
        </div>

        {/* Divisions inline */}
        {event.divisions && event.divisions.length > 0 && (
          <div className="flex flex-wrap gap-1.5">
            {event.divisions.slice(0, 3).map((d: Division) => (
              <span
                key={d.id}
                className="text-[10px] text-zinc-400 font-semibold bg-white/[0.05] rounded-lg px-2 py-0.5"
              >
                {d.name}
              </span>
            ))}
            {event.divisions.length > 3 && (
              <span className="text-[10px] text-zinc-500 font-semibold bg-white/[0.05] rounded-lg px-2 py-0.5">
                +{event.divisions.length - 3}
              </span>
            )}
          </div>
        )}

        {/* CTA bar */}
        <div className="flex items-center justify-between pt-1">
          <span className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">
            {event.eventType || 'EVENT'}
          </span>
          <span className="flex items-center gap-1 text-yellow-500 text-xs font-bold group-hover:gap-2 transition-all">
            {t('events.view_details')} <ChevronRight className="w-3.5 h-3.5" />
          </span>
        </div>
      </div>
    </button>
  );
}

/** Status indicator — no pills/chips, uses icon + text inline */
function StatusIndicator({
  status, t, size = 'md',
}: {
  status: 'open' | 'closing_soon' | 'closed';
  t: (key: string) => string;
  size?: 'sm' | 'md';
}) {
  const small = size === 'sm';

  if (status === 'closed') {
    return (
      <div className={cn(
        'flex items-center gap-1.5 bg-black/50 backdrop-blur-md rounded-lg',
        small ? 'px-2 py-1' : 'px-3 py-1.5',
      )}>
        <div className="w-1.5 h-1.5 bg-zinc-500 rounded-full" />
        <span className={cn('text-zinc-400 font-bold uppercase tracking-wider', small ? 'text-[9px]' : 'text-[10px]')}>
          {t('events.status.closed')}
        </span>
      </div>
    );
  }

  if (status === 'closing_soon') {
    return (
      <div className={cn(
        'flex items-center gap-1.5 bg-black/50 backdrop-blur-md rounded-lg',
        small ? 'px-2 py-1' : 'px-3 py-1.5',
      )}>
        <AlertTriangle className={cn('text-amber-400', small ? 'w-3 h-3' : 'w-3.5 h-3.5')} />
        <span className={cn('text-amber-400 font-bold uppercase tracking-wider', small ? 'text-[9px]' : 'text-[10px]')}>
          {t('events.status.closing_soon')}
        </span>
      </div>
    );
  }

  return (
    <div className={cn(
      'flex items-center gap-1.5 bg-black/50 backdrop-blur-md rounded-lg',
      small ? 'px-2 py-1' : 'px-3 py-1.5',
    )}>
      <div className="relative">
        <div className="w-1.5 h-1.5 bg-emerald-500 rounded-full" />
        <div className="absolute inset-0 w-1.5 h-1.5 bg-emerald-500 rounded-full animate-ping" />
      </div>
      <span className={cn('text-emerald-400 font-bold uppercase tracking-wider', small ? 'text-[9px]' : 'text-[10px]')}>
        {t('events.status.open')}
      </span>
    </div>
  );
}

/** Info tile used in detail view grid */
function InfoTile({
  icon, label, value,
}: {
  icon: React.ReactNode;
  label: string;
  value: string;
}) {
  return (
    <div className="bg-white/[0.04] border border-white/[0.06] rounded-xl p-3.5">
      <div className="flex items-center gap-1.5 mb-1.5">
        {icon}
        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest">{label}</p>
      </div>
      <p className="text-white font-bold text-sm leading-snug">{value}</p>
    </div>
  );
}
