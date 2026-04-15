import React, { useState, useEffect, useRef } from 'react';
import {
  Trophy, Shield, MapPin, Calendar,
  Users, Play, ArrowRight, Target, Medal, Sparkles, Camera, Radio
} from 'lucide-react';
import { motion, useInView } from 'motion/react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import type { Player, TeamStandings, TournamentEvent } from '../../types';
import SectionHeader from '../landing/SectionHeader';
import FeatureCard from '../landing/FeatureCard';
import { withDevEventsFallback } from '../../lib/devSeed/mockEvents';

interface HomePageProps {
  players: Player[];
  teams: TeamStandings[];
  publishedEvents: TournamentEvent[];
  expandedCategories: Record<string, boolean>;
  toggleCategory: (key: string) => void;
  onPlayerClick: (player: Player) => void;
  onTeamClick: (team: TeamStandings) => void;
  onRegister: (eventType?: 'camp' | 'tournament') => void;
  onNavigate: (tab: string, eventId?: number) => void;
}

/* ─── Highlights accent lookup ───
   Static class lookup so Tailwind's JIT sees complete class names at build
   time — dynamic `from-${accent}-500/20` would be purged. Used by the
   Platform Highlights section to colour each card's imagery slot. */
type HighlightAccent = 'yellow' | 'cyan' | 'red' | 'purple';
const HIGHLIGHT_ACCENTS: Record<
  HighlightAccent,
  { gradient: string; border: string; iconOnSlot: string; hoverBorder: string; topBar: string }
> = {
  yellow: {
    gradient: 'from-yellow-500/20 via-yellow-500/5 to-transparent',
    border: 'border-yellow-500/20',
    iconOnSlot: 'text-yellow-400/50',
    hoverBorder: 'hover:border-yellow-500/30',
    topBar: 'from-yellow-500 to-transparent',
  },
  cyan: {
    gradient: 'from-cyan-500/20 via-cyan-500/5 to-transparent',
    border: 'border-cyan-500/20',
    iconOnSlot: 'text-cyan-400/50',
    hoverBorder: 'hover:border-cyan-500/30',
    topBar: 'from-cyan-500 to-transparent',
  },
  red: {
    gradient: 'from-red-500/20 via-red-500/5 to-transparent',
    border: 'border-red-500/20',
    iconOnSlot: 'text-red-400/50',
    hoverBorder: 'hover:border-red-500/30',
    topBar: 'from-red-500 to-transparent',
  },
  purple: {
    gradient: 'from-purple-500/20 via-purple-500/5 to-transparent',
    border: 'border-purple-500/20',
    iconOnSlot: 'text-purple-400/50',
    hoverBorder: 'hover:border-purple-500/30',
    topBar: 'from-purple-500 to-transparent',
  },
};

/* ─── Animated Counter (RAF-based, counts only when visible) ─── */
function AnimatedNumber({ target, duration = 2000, suffix = '' }: { target: number; duration?: number; suffix?: string }) {
  const [value, setValue] = useState(0);
  const ref = useRef<HTMLSpanElement>(null);
  const isInView = useInView(ref, { once: true, margin: '-50px' });
  const hasAnimated = useRef(false);

  useEffect(() => {
    if (!isInView || hasAnimated.current) return;
    hasAnimated.current = true;
    let startTime: number | null = null;
    const animate = (timestamp: number) => {
      if (!startTime) startTime = timestamp;
      const progress = Math.min((timestamp - startTime) / duration, 1);
      // Ease-out cubic for a satisfying deceleration
      const eased = 1 - Math.pow(1 - progress, 3);
      setValue(Math.floor(eased * target));
      if (progress < 1) requestAnimationFrame(animate);
      else setValue(target);
    };
    requestAnimationFrame(animate);
  }, [isInView, target, duration]);

  return <span ref={ref}>{value}{suffix}</span>;
}

export default function HomePage({
  players, teams, publishedEvents, expandedCategories, toggleCategory, onPlayerClick, onTeamClick, onRegister, onNavigate
}: HomePageProps) {
  const { t, language } = useLanguage();
  const flags = useFeatureFlags();
  const hasData = players.length > 0;
  // In dev, render seeded mock events when the DB is empty so the
  // Events section is always present in local preview. In prod this
  // is a no-op and the seed data tree-shakes out via `import.meta.env.DEV`.
  const displayEvents = withDevEventsFallback(publishedEvents);

  // ── Date formatting for event cards ──
  const FR_MONTHS = ['', 'Janvier', 'Février', 'Mars', 'Avril', 'Mai', 'Juin', 'Juillet', 'Août', 'Septembre', 'Octobre', 'Novembre', 'Décembre'];
  const EN_MONTHS = ['', 'January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

  const formatShortDate = (startDate?: string, endDate?: string) => {
    if (!startDate) return '';
    const s = new Date(startDate + 'T00:00:00');
    const e = endDate ? new Date(endDate + 'T00:00:00') : s;
    const sDay = s.getDate();
    const eDay = e.getDate();
    const sMonth = s.getMonth() + 1;
    const months = language === 'fr' ? FR_MONTHS : EN_MONTHS;
    const monthName = months[sMonth];
    if (sDay === eDay || startDate === endDate) {
      return language === 'fr' ? `${sDay} ${monthName}` : `${monthName} ${sDay}`;
    }
    return language === 'fr' ? `${sDay}–${eDay} ${monthName}` : `${monthName} ${sDay}–${eDay}`;
  };

  return (
    <div>
      {/* ═══════════════════════════════════════════════
          HERO — Cinematic opener with Ken Burns pan
      ═══════════════════════════════════════════════ */}
      <div className="hero-section preserve-overlay relative mb-0" style={{ height: 'calc(100vh - 73px)', marginLeft: 'calc(-50vw + 50%)', marginRight: 'calc(-50vw + 50%)', marginTop: '-3rem', width: '100vw' }}>
        <div className="hero-bg absolute inset-0 bg-cover bg-center bg-no-repeat opacity-80" style={{ backgroundImage: `url('/tournoi.png')`, animation: 'heroPan 25s ease-in-out infinite' }} />
        <div className="absolute inset-0 bg-black/60" />
        <div className="absolute inset-0 bg-gradient-to-b from-black/80 via-transparent to-black" />
        {/* Radial vignette */}
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_transparent_40%,_rgba(0,0,0,0.4))]" />

        {/* Diagonal sweep light streaks */}
        <div className="absolute inset-0 overflow-hidden pointer-events-none">
          <div className="absolute top-1/4 -left-20 w-96 h-px bg-gradient-to-r from-transparent via-yellow-500/30 to-transparent" style={{ animation: 'diagonalSweep 8s linear infinite' }} />
          <div className="absolute top-1/3 -right-20 w-80 h-px bg-gradient-to-r from-transparent via-yellow-500/20 to-transparent" style={{ animation: 'diagonalSweep 8s linear infinite 2s' }} />
          <div className="absolute bottom-1/3 left-1/4 w-64 h-px bg-gradient-to-r from-transparent via-white/10 to-transparent" style={{ animation: 'diagonalSweep 8s linear infinite 4s' }} />
        </div>

        <div className="relative h-full flex flex-col items-center justify-center text-center px-6">
          {/* Radial text-floor */}
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_rgba(0,0,0,0.55),_transparent_70%)] pointer-events-none" />

          {/* Diagonal yellow accent bar behind title */}
          <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-[60%] h-1 bg-yellow-500/15 -rotate-3 pointer-events-none" />

          {/* Main title — Barlow Condensed display */}
          <motion.h1
            initial={{ opacity: 0, y: 40 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.6, ease: [0.16, 1, 0.3, 1], delay: 0.1 }}
            className="text-white relative z-10"
          >
            <span className="section-label block text-base md:text-xl tracking-[0.5em]">{t('home.hero.title1')}</span>
            <span className="block font-heading text-7xl md:text-[10rem] font-black uppercase tracking-tighter italic mt-2 leading-none">
              {t('home.hero.title2')} <span className="text-yellow-500">2026</span>
            </span>
          </motion.h1>

          {/* Subtitle */}
          <motion.p
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ delay: 0.3, duration: 0.5 }}
            className="font-body mt-6 text-zinc-100/95 drop-shadow-sm text-base md:text-lg font-light max-w-xl relative z-10"
          >
            {t('home.hero.subtitle')}
          </motion.p>

          {/* Event details pills */}
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ delay: 0.4, duration: 0.5 }}
            className="flex flex-wrap items-center justify-center gap-3 mt-8 relative z-10"
          >
            <div className="flex items-center gap-2 px-4 py-2 bg-black/40 backdrop-blur-md border border-white/20 rounded-full">
              <Calendar className="w-3.5 h-3.5 text-yellow-500" />
              <span className="font-heading text-xs font-semibold text-zinc-300 uppercase tracking-wider">{t('home.hero.date')}</span>
            </div>
            <div className="flex items-center gap-2 px-4 py-2 bg-black/40 backdrop-blur-md border border-white/20 rounded-full">
              <MapPin className="w-3.5 h-3.5 text-yellow-500" />
              <span className="font-heading text-xs font-semibold text-zinc-300 uppercase tracking-wider">Montréal, QC</span>
            </div>
            <div className="flex items-center gap-2 px-4 py-2 bg-black/40 backdrop-blur-md border border-white/20 rounded-full">
              <Users className="w-3.5 h-3.5 text-yellow-500" />
              <span className="font-heading text-xs font-semibold text-zinc-300 uppercase tracking-wider">7v7 • Flag Football</span>
            </div>
          </motion.div>

          {/* CTA buttons */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.5, duration: 0.6, ease: [0.16, 1, 0.3, 1] }}
            className="flex flex-col sm:flex-row gap-4 mt-10 relative z-10"
          >
            <button
              onClick={() => onRegister()}
              className="group relative px-12 py-4 bg-yellow-500 text-black font-heading font-bold text-sm uppercase tracking-[0.2em] rounded-xl hover:bg-yellow-400 transition-all shadow-[0_0_60px_rgba(234,179,8,0.25)] hover:shadow-[0_0_80px_rgba(234,179,8,0.4)] hover:scale-[1.02] cursor-pointer"
            >
              <span className="relative z-10 flex items-center gap-2">
                {t('home.hero.register')}
                <ArrowRight className="w-4 h-4 group-hover:translate-x-1 transition-transform" />
              </span>
            </button>
            <button
              onClick={() => onNavigate('signup')}
              className="px-12 py-4 border-2 border-zinc-600 text-white font-heading font-bold text-sm uppercase tracking-[0.2em] rounded-xl hover:border-yellow-500/50 hover:bg-yellow-500/5 transition-all backdrop-blur-sm cursor-pointer"
            >
              {t('home.hero.details')}
            </button>
          </motion.div>

          {/* Scroll indicator */}
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ delay: 1.5 }}
            className="absolute bottom-8 left-1/2 -translate-x-1/2"
            aria-hidden="true"
          >
            <div className="w-6 h-10 border-2 border-zinc-600 rounded-full flex justify-center pt-2">
              <motion.div
                animate={{ y: [0, 12, 0] }}
                transition={{ repeat: Infinity, duration: 1.5 }}
                className="w-1.5 h-1.5 bg-yellow-500 rounded-full"
              />
            </div>
          </motion.div>
        </div>
      </div>

      <div className="space-y-24 mt-16">

        {/* ═══════════════════════════════════════════════
            SECTION 1 — Events (Dynamic from Backend)
        ═══════════════════════════════════════════════ */}
        {displayEvents.length > 0 && (
          <section className="space-y-8">
            <SectionHeader
              align="left"
              label={t('home.events.upcoming')}
              title={t('home.events')}
            />
            <div className={cn("grid gap-8", displayEvents.length === 1 ? "grid-cols-1" : "grid-cols-1 md:grid-cols-2")}>
              {displayEvents.map((event: TournamentEvent, idx: number) => {
                const eventDate = formatShortDate(event.startDate, event.endDate);
                const eventCity = event.city || 'Montréal';
                const rawName = (language === 'fr' && event.nameFr) ? event.nameFr : (event.name || '');
                const displayName = rawName.replace(/\s*\d{4}\s*$/, '');
                const nameParts = displayName.split(/\s+/);
                const line1 = nameParts.length > 1 ? nameParts.slice(0, Math.ceil(nameParts.length / 2)).join(' ') : displayName;
                const line2 = nameParts.length > 1 ? nameParts.slice(Math.ceil(nameParts.length / 2)).join(' ') : '';
                const isCamp = event.eventType === 'CAMP';
                const bannerFallback = isCamp ? '/camp.png' : '/tournoi.png';
                const bannerSrc = event.bannerUrl || bannerFallback;
                const maxTeams = event.maxTeams || 64;
                const registeredTeams = event.registeredTeams ?? 0;
                const spotsLeft = maxTeams - registeredTeams;
                const fillPercent = Math.min(100, Math.round((registeredTeams / maxTeams) * 100));

                return (
                  <motion.div
                    key={event.id}
                    initial={{ opacity: 0, x: idx % 2 === 0 ? -40 : 40 }}
                    whileInView={{ opacity: 1, x: 0 }}
                    viewport={{ once: true }}
                    className={cn(
                      "preserve-overlay relative rounded-3xl overflow-hidden group cursor-pointer",
                      displayEvents.length === 1 ? "aspect-[21/9]" : "aspect-[4/3]"
                    )}
                    onClick={() => onNavigate('register', event.id)}
                  >
                    {/* Yellow accent line — editorial top bar */}
                    <div className="absolute top-0 left-0 right-0 h-1 bg-yellow-500 z-10" />
                    <img src={bannerSrc} alt={event.name} className="absolute inset-0 w-full h-full object-cover transition-transform duration-700 group-hover:scale-105" />
                    <div className="absolute inset-0 bg-gradient-to-t from-black via-black/70 to-transparent" />

                    <div className="relative h-full flex flex-col justify-between p-6 md:p-8">
                      {/* Top — badges */}
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2 flex-wrap">
                          <span className="inline-flex items-center gap-1.5 bg-yellow-500 text-zinc-950 text-[10px] font-heading font-bold uppercase tracking-widest px-3 py-1.5 rounded-full shadow-lg">
                            <Calendar className="w-3 h-3" /> {eventDate}
                          </span>
                          <span className={cn(
                            "px-3 py-1.5 rounded-full text-[10px] font-heading font-bold uppercase tracking-widest backdrop-blur-sm",
                            isCamp
                              ? "bg-orange-500/20 text-orange-400 border border-orange-500/30"
                              : "bg-blue-500/20 text-blue-400 border border-blue-500/30"
                          )}>
                            {event.eventType === 'CAMP' ? t('home.events.camp') : t('home.events.tournament')}
                          </span>
                        </div>
                        {spotsLeft <= 5 && spotsLeft > 0 && (
                          <span className="px-3 py-1.5 rounded-full text-[10px] font-black uppercase tracking-widest bg-red-500/20 text-red-400 border border-red-500/30 animate-pulse">
                            {spotsLeft} {t('home.events.spots_left')}
                          </span>
                        )}
                      </div>

                      {/* Bottom — event info + CTA */}
                      <div className="space-y-4">
                        <h3 className="font-heading text-4xl md:text-5xl font-black text-white uppercase tracking-tighter italic leading-none">
                          {line1}{line2 && <><br />{line2}</>}
                        </h3>

                        <div className="flex flex-wrap items-center gap-3">
                          <div className="flex items-center gap-1.5 text-zinc-300">
                            <MapPin className="w-3.5 h-3.5 text-yellow-500" />
                            <span className="font-heading text-xs font-semibold uppercase tracking-wider">{eventCity}</span>
                          </div>
                          {event.format && (
                            <div className="flex items-center gap-1.5 text-zinc-300">
                              <Users className="w-3.5 h-3.5 text-yellow-500" />
                              <span className="font-heading text-xs font-semibold uppercase tracking-wider">{event.format}</span>
                            </div>
                          )}
                        </div>

                        {/* Capacity bar */}
                        {maxTeams > 0 && (
                          <div className="max-w-xs">
                            <div className="flex justify-between mb-1">
                              <span className="font-heading text-[9px] font-bold text-zinc-400 uppercase tracking-[0.3em]">{registeredTeams}/{maxTeams} {t('home.events.teams_registered')}</span>
                              <span className="font-heading text-[9px] font-bold text-zinc-500">{fillPercent}%</span>
                            </div>
                            <div className="w-full h-1.5 bg-zinc-800 rounded-full overflow-hidden">
                              <div
                                className={cn("h-full rounded-full transition-all duration-700",
                                  fillPercent >= 80 ? "bg-red-500" : fillPercent >= 50 ? "bg-yellow-500" : "bg-green-500"
                                )}
                                style={{ width: `${fillPercent}%` }}
                              />
                            </div>
                          </div>
                        )}

                        <button className="inline-flex items-center gap-2 px-10 py-4 bg-yellow-500 text-black font-heading font-bold uppercase tracking-[0.2em] text-sm rounded-xl hover:bg-yellow-400 transition-all shadow-[0_0_40px_rgba(234,179,8,0.2)] hover:shadow-[0_0_60px_rgba(234,179,8,0.35)] hover:scale-[1.02] cursor-pointer group/btn">
                          {t('home.hero.details_btn')}
                          <ArrowRight className="w-4 h-4 group-hover/btn:translate-x-1 transition-transform" />
                        </button>
                      </div>
                    </div>
                  </motion.div>
                );
              })}
            </div>
          </section>
        )}

        {/* ═══════════════════════════════════════════════
            SECTION 2 — What to Expect (Magazine layout)
            Two hero cards at top with vivid gradient panels,
            four compact feature strips below.
        ═══════════════════════════════════════════════ */}
        <section className="space-y-10">
          <SectionHeader
            label={t('home.expect.label')}
            title={t('home.expect.title')}
            description={t('home.expect.desc')}
          />

          {/* Hero feature row — 2 large cards with vivid gradient panels */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
            {([
              { icon: Trophy, label: t('home.expect.leaderboard'), desc: t('home.expect.leaderboard_desc'), gradient: 'from-yellow-500/30 via-yellow-600/20 to-amber-900/10', iconColor: 'text-yellow-400', borderColor: 'border-yellow-500/20' },
              { icon: Users, label: t('home.expect.standings'), desc: t('home.expect.standings_desc'), gradient: 'from-cyan-500/30 via-cyan-600/20 to-blue-900/10', iconColor: 'text-cyan-400', borderColor: 'border-cyan-500/20' },
            ] as const).map((feature, i) => {
              const Icon = feature.icon;
              return (
                <motion.div
                  key={feature.label}
                  initial={{ opacity: 0, y: 30 }}
                  whileInView={{ opacity: 1, y: 0 }}
                  viewport={{ once: true }}
                  transition={{ delay: i * 0.1 }}
                  className={cn('rounded-2xl border overflow-hidden bg-surface-card', feature.borderColor)}
                >
                  {/* Vivid gradient panel — visual weight */}
                  <div className={cn('relative h-40 md:h-48 bg-gradient-to-br flex items-center justify-center', feature.gradient)}>
                    <Icon className={cn('w-16 h-16 md:w-20 md:h-20 opacity-60', feature.iconColor)} />
                    <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_rgba(255,255,255,0.04),_transparent_70%)]" />
                  </div>
                  {/* Text content */}
                  <div className="p-6 md:p-8 space-y-2">
                    <h3 className="font-heading text-xl md:text-2xl font-bold uppercase tracking-tight text-content-heading">{feature.label}</h3>
                    <p className="font-body text-sm text-content-muted leading-relaxed">{feature.desc}</p>
                  </div>
                </motion.div>
              );
            })}
          </div>

          {/* Compact feature strip — 4 items, horizontal on desktop */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            {([
              { icon: Calendar, label: t('home.expect.schedule'), desc: t('home.expect.schedule_desc'), color: 'bg-emerald-500', iconColor: 'text-emerald-950' },
              { icon: Camera, label: t('home.expect.media'), desc: t('home.expect.media_desc'), color: 'bg-purple-500', iconColor: 'text-purple-950' },
              { icon: Radio, label: t('home.expect.livestream'), desc: t('home.expect.livestream_desc'), color: 'bg-red-500', iconColor: 'text-red-950' },
              { icon: Shield, label: t('home.expect.compete'), desc: t('home.expect.compete_desc'), color: 'bg-pink-500', iconColor: 'text-pink-950' },
            ] as const).map((feature, i) => {
              const Icon = feature.icon;
              return (
                <motion.div
                  key={feature.label}
                  initial={{ opacity: 0, y: 20 }}
                  whileInView={{ opacity: 1, y: 0 }}
                  viewport={{ once: true }}
                  transition={{ delay: 0.2 + i * 0.06 }}
                  className="flex items-start gap-4 p-5 rounded-2xl bg-surface-card border border-edge"
                >
                  <div className={cn('shrink-0 w-10 h-10 rounded-xl flex items-center justify-center', feature.color)}>
                    <Icon className={cn('w-5 h-5', feature.iconColor)} />
                  </div>
                  <div className="space-y-1 min-w-0">
                    <h3 className="font-heading text-sm font-bold uppercase tracking-wider text-content-heading">{feature.label}</h3>
                    <p className="font-body text-xs text-content-muted leading-relaxed">{feature.desc}</p>
                  </div>
                </motion.div>
              );
            })}
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 3 — By the Numbers / Stats (editorial inline strip)
        ═══════════════════════════════════════════════ */}
        {/* ═══════════════════════════════════════════════
            SECTION 3 — Stats (Full-bleed scoreboard)
            Breaks out of the container like a stadium jumbotron.
            Angled top/bottom edges via clip-path. Massive numbers.
        ═══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0 }}
          whileInView={{ opacity: 1 }}
          viewport={{ once: true }}
          className="stats-section preserve-overlay relative -mx-6 md:-mx-10 lg:-mx-16"
        >
          <div className="relative bg-zinc-950 py-20 md:py-28" style={{ clipPath: 'polygon(0 4%, 100% 0, 100% 96%, 0 100%)' }}>
            {/* Diagonal stripe texture */}
            <div className="absolute inset-0 bg-[repeating-linear-gradient(45deg,transparent,transparent_40px,rgba(246,216,6,0.03)_40px,rgba(246,216,6,0.03)_41px)] pointer-events-none" />
            {/* Radial glow behind numbers */}
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_rgba(246,216,6,0.06),_transparent_60%)] pointer-events-none" />

            <div className="relative max-w-5xl mx-auto px-6">
              {/* Section label */}
              <div className="text-center mb-12">
                <span className="section-label">{t('home.stats.label')}</span>
                <h2 className="font-heading text-4xl md:text-6xl font-black text-white tracking-tighter italic uppercase mt-2">{t('home.stats.title')}</h2>
              </div>

              {/* Stat panels */}
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4 md:gap-6">
                {[
                  { value: 200, suffix: '+', label: t('home.stats.athletes') },
                  { value: 30, suffix: '+', label: t('home.stats.teams') },
                  { value: 5, suffix: '+', label: t('home.stats.events') },
                  { value: 3, suffix: '', label: t('home.stats.cities') },
                ].map((stat, idx) => (
                  <motion.div
                    key={stat.label}
                    initial={{ opacity: 0, scale: 0.9 }}
                    whileInView={{ opacity: 1, scale: 1 }}
                    viewport={{ once: true }}
                    transition={{ delay: idx * 0.1 }}
                    className="relative bg-zinc-900/80 border border-zinc-800 rounded-2xl p-6 md:p-8 text-center overflow-hidden"
                  >
                    {/* Yellow accent top edge */}
                    <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-yellow-500/60 via-yellow-500 to-yellow-500/60" />
                    <p
                      className="font-heading text-5xl sm:text-6xl md:text-7xl lg:text-8xl font-black text-white tracking-tighter leading-none"
                      style={{ animation: 'statPulse 3s ease-in-out infinite' }}
                    >
                      <AnimatedNumber target={stat.value} suffix={stat.suffix} />
                    </p>
                    <p className="font-heading text-[10px] md:text-xs font-bold uppercase tracking-[0.3em] text-zinc-500 mt-3">
                      {stat.label}
                    </p>
                  </motion.div>
                ))}
              </div>
            </div>
          </div>
        </motion.section>

        {/* ═══════════════════════════════════════════════
            SECTION 4 — Platform Highlights
            Mobile: horizontal scroll-snap carousel (swipe one card at a time).
            Desktop (lg+): 4-up grid with taller editorial tiles, each with a
            gradient imagery slot keyed to the card's accent colour.
        ═══════════════════════════════════════════════ */}
        {/* ═══════════════════════════════════════════════
            SECTION 4 — Platform Highlights (Alternating strips)
            Full-width horizontal cards that alternate icon/text
            direction, creating a zigzag visual pattern.
        ═══════════════════════════════════════════════ */}
        <section className="space-y-10">
          <SectionHeader
            label={t('home.highlights.label')}
            title={t('home.highlights.title')}
          />

          <div className="space-y-5">
            {([
              { icon: Target, title: t('home.highlights.competition.title'), desc: t('home.highlights.competition.desc'), accent: 'yellow' as HighlightAccent },
              { icon: Medal, title: t('home.highlights.scouting.title'), desc: t('home.highlights.scouting.desc'), accent: 'cyan' as HighlightAccent },
              { icon: Play, title: t('home.highlights.coverage.title'), desc: t('home.highlights.coverage.desc'), accent: 'red' as HighlightAccent },
              { icon: Sparkles, title: t('home.highlights.showcase.title'), desc: t('home.highlights.showcase.desc'), accent: 'purple' as HighlightAccent },
            ]).map((feature, i) => {
              const tone = HIGHLIGHT_ACCENTS[feature.accent];
              const Icon = feature.icon;
              const isReversed = i % 2 === 1;
              return (
                <motion.div
                  key={feature.title}
                  initial={{ opacity: 0, x: isReversed ? 40 : -40 }}
                  whileInView={{ opacity: 1, x: 0 }}
                  viewport={{ once: true }}
                  transition={{ delay: i * 0.08 }}
                  className={cn(
                    'rounded-2xl border overflow-hidden bg-surface-card flex flex-col md:flex-row',
                    isReversed && 'md:flex-row-reverse',
                    tone.border,
                  )}
                >
                  {/* Vivid gradient panel — large visual area */}
                  <div className={cn(
                    'relative w-full md:w-2/5 min-h-[160px] md:min-h-[200px] bg-gradient-to-br flex items-center justify-center shrink-0',
                    tone.gradient.replace('/20', '/30').replace('/5', '/15'),
                  )}>
                    <Icon className={cn('w-16 h-16 md:w-20 md:h-20 opacity-50', tone.iconOnSlot.replace('/50', ''))} />
                    <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_rgba(255,255,255,0.05),_transparent_70%)]" />
                  </div>
                  {/* Text content */}
                  <div className="flex-1 p-6 md:p-8 flex flex-col justify-center space-y-3">
                    <h3 className="font-heading text-xl md:text-2xl font-bold uppercase tracking-tight text-content-heading">
                      {feature.title}
                    </h3>
                    <p className="font-body text-sm md:text-base text-content-muted leading-relaxed">
                      {feature.desc}
                    </p>
                  </div>
                </motion.div>
              );
            })}
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 5 — How It Works (Vertical timeline)
            Left-edge timeline line with numbered node circles.
            Cards extend to the right with title + description.
        ═══════════════════════════════════════════════ */}
        <section className="space-y-10">
          <SectionHeader
            label={t('home.how.label')}
            title={t('home.how.title')}
          />

          <div className="relative max-w-2xl mx-auto pl-16 md:pl-24">
            {/* Vertical timeline line */}
            <motion.div
              initial={{ scaleY: 0 }}
              whileInView={{ scaleY: 1 }}
              viewport={{ once: true }}
              transition={{ duration: 1, ease: [0.16, 1, 0.3, 1] }}
              className="absolute left-6 md:left-10 top-0 bottom-0 w-px bg-gradient-to-b from-yellow-500 via-yellow-500/40 to-transparent origin-top"
            />

            <div className="space-y-12">
              {[
                { step: '01', title: t('home.how.step1_title'), desc: t('home.how.step1_desc') },
                { step: '02', title: t('home.how.step2_title'), desc: t('home.how.step2_desc') },
                { step: '03', title: t('home.how.step3_title'), desc: t('home.how.step3_desc') },
              ].map((item, i) => (
                <motion.div
                  key={item.step}
                  initial={{ opacity: 0, x: -30 }}
                  whileInView={{ opacity: 1, x: 0 }}
                  viewport={{ once: true }}
                  transition={{ delay: 0.2 + i * 0.15 }}
                  className="relative"
                >
                  {/* Node circle on the timeline */}
                  <div className="absolute -left-16 md:-left-24 top-0 w-12 h-12 md:w-14 md:h-14 rounded-full bg-yellow-500 text-zinc-950 flex items-center justify-center font-heading font-black text-lg md:text-xl italic shadow-[0_0_30px_rgba(246,216,6,0.3)] z-10">
                    {item.step}
                  </div>

                  {/* Card content */}
                  <div className="relative bg-surface-card border border-edge rounded-2xl p-6 md:p-8 overflow-hidden">
                    {/* Giant watermark number */}
                    <span className="absolute -top-4 -right-2 font-heading text-[120px] md:text-[160px] font-black italic text-content-heading opacity-[0.04] leading-none pointer-events-none select-none">
                      {item.step}
                    </span>
                    <div className="relative space-y-2">
                      <h3 className="font-heading text-xl md:text-2xl font-black italic text-content-heading uppercase">
                        {item.title}
                      </h3>
                      <p className="font-body text-sm md:text-base text-content-muted leading-relaxed">
                        {item.desc}
                      </p>
                    </div>
                  </div>
                </motion.div>
              ))}
            </div>
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 6 — Final CTA (Image-backed bookend)
            Reuses tournoi.png to create a cinematic closer
            that mirrors the hero. Full-bleed with dark overlay.
        ═══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0 }}
          whileInView={{ opacity: 1 }}
          viewport={{ once: true }}
          className="preserve-overlay relative -mx-6 md:-mx-10 lg:-mx-16 overflow-hidden"
        >
          <div className="relative py-24 md:py-32 lg:py-40">
            {/* Background image — same as hero for bookend effect */}
            <div className="absolute inset-0 bg-cover bg-center bg-no-repeat" style={{ backgroundImage: "url('/tournoi.png')" }} />
            <div className="absolute inset-0 bg-black/80" />
            <div className="absolute inset-0 bg-gradient-to-b from-black/40 via-transparent to-black/60" />
            {/* Radial yellow glow */}
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_rgba(246,216,6,0.08),_transparent_50%)] pointer-events-none" />

            <div className="relative text-center px-6 space-y-8">
              <h2 className="font-heading text-5xl md:text-7xl lg:text-8xl font-black text-white tracking-tighter italic uppercase">
                {t('home.cta.title')}
              </h2>
              <p className="font-body text-zinc-300 text-base md:text-lg max-w-lg mx-auto leading-relaxed">
                {t('home.cta.desc')}
              </p>
              <div className="flex flex-col sm:flex-row gap-4 justify-center pt-4">
                <button
                  onClick={() => onRegister()}
                  className="group w-full sm:w-auto px-12 py-4 bg-yellow-500 text-black font-heading font-bold text-sm uppercase tracking-[0.2em] rounded-xl hover:bg-yellow-400 transition-all shadow-[0_0_60px_rgba(234,179,8,0.3)] hover:shadow-[0_0_80px_rgba(234,179,8,0.5)] hover:scale-[1.02] cursor-pointer"
                >
                  <span className="flex items-center justify-center gap-2">
                    {t('home.cta.register')}
                    <ArrowRight className="w-4 h-4 group-hover:translate-x-1 transition-transform" />
                  </span>
                </button>
                <button
                  onClick={() => onNavigate('signup')}
                  className="w-full sm:w-auto px-12 py-4 border-2 border-zinc-500 text-white font-heading font-bold text-sm uppercase tracking-[0.2em] rounded-xl hover:border-yellow-500/50 hover:bg-yellow-500/5 transition-all backdrop-blur-sm cursor-pointer"
                >
                  {t('home.cta.events')}
                </button>
              </div>
            </div>
          </div>
        </motion.section>
      </div>
    </div>
  );
}
