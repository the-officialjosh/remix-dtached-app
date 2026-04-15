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
            SECTION 2 — What to Expect
        ═══════════════════════════════════════════════ */}
        <section className="relative space-y-10">
          {/* Decorative diagonal line */}
          <div className="absolute top-12 right-0 w-[200px] h-px bg-gradient-to-r from-transparent via-yellow-500/10 to-transparent rotate-12 pointer-events-none" />

          <SectionHeader
            label={t('home.expect.label')}
            title={t('home.expect.title')}
            description={t('home.expect.desc')}
          />

          {/* Clean 3×2 grid — equal-weight tiles with accent borders */}
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {([
              { icon: Trophy, label: t('home.expect.leaderboard'), desc: t('home.expect.leaderboard_desc'), accent: 'yellow' },
              { icon: Users, label: t('home.expect.standings'), desc: t('home.expect.standings_desc'), accent: 'cyan' },
              { icon: Calendar, label: t('home.expect.schedule'), desc: t('home.expect.schedule_desc'), accent: 'green' },
              { icon: Camera, label: t('home.expect.media'), desc: t('home.expect.media_desc'), accent: 'purple' },
              { icon: Radio, label: t('home.expect.livestream'), desc: t('home.expect.livestream_desc'), accent: 'red' },
              { icon: Shield, label: t('home.expect.compete'), desc: t('home.expect.compete_desc'), accent: 'pink' },
            ] as const).map((feature, i) => (
              <motion.div
                key={feature.label}
                initial={{ opacity: 0, y: 20 }}
                whileInView={{ opacity: 1, y: 0 }}
                viewport={{ once: true }}
                transition={{ delay: i * 0.06 }}
              >
                <FeatureCard
                  icon={feature.icon}
                  title={feature.label}
                  description={feature.desc}
                  accent={feature.accent}
                  className="h-full"
                />
              </motion.div>
            ))}
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 3 — By the Numbers / Stats (editorial inline strip)
        ═══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0 }}
          whileInView={{ opacity: 1 }}
          viewport={{ once: true }}
          className="stats-section space-y-10"
        >
          <SectionHeader
            align="left"
            label={t('home.stats.label')}
            title={t('home.stats.title')}
          />

          {/* Contained editorial strip */}
          <div className="relative rounded-3xl bg-zinc-900 border border-zinc-800 p-10 md:p-16 overflow-hidden">
            {/* Diagonal stripe pattern */}
            <div className="absolute inset-0 bg-[repeating-linear-gradient(45deg,transparent,transparent_40px,rgba(246,216,6,0.02)_40px,rgba(246,216,6,0.02)_41px)] pointer-events-none" />

            {/* Decorative yellow bar */}
            <div className="w-12 h-0.5 bg-yellow-500 mb-8" />

            <div className="relative grid grid-cols-2 md:grid-cols-4 gap-y-10 gap-x-6">
              {[
                { value: 200, suffix: '+', label: t('home.stats.athletes') },
                { value: 30, suffix: '+', label: t('home.stats.teams') },
                { value: 5, suffix: '+', label: t('home.stats.events') },
                { value: 3, suffix: '', label: t('home.stats.cities') },
              ].map((stat, idx) => (
                <div
                  key={stat.label}
                  className={cn(
                    'flex flex-col items-center justify-center gap-3 text-center',
                    idx > 0 && 'md:border-l md:border-zinc-800',
                  )}
                >
                  <p
                    className="font-heading text-6xl md:text-8xl font-black text-white tracking-tighter leading-none"
                    style={{ animation: 'statPulse 3s ease-in-out infinite' }}
                  >
                    <AnimatedNumber target={stat.value} suffix={stat.suffix} />
                  </p>
                  <p className="font-heading text-[10px] font-bold uppercase tracking-[0.3em] text-zinc-500">
                    {stat.label}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </motion.section>

        {/* ═══════════════════════════════════════════════
            SECTION 4 — Platform Highlights
            Mobile: horizontal scroll-snap carousel (swipe one card at a time).
            Desktop (lg+): 4-up grid with taller editorial tiles, each with a
            gradient imagery slot keyed to the card's accent colour.
        ═══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0 }}
          whileInView={{ opacity: 1 }}
          viewport={{ once: true, margin: "-100px" }}
          className="space-y-10"
        >
          {/* Section header — uses new translation keys */}
          <SectionHeader
            label={t('home.highlights.label')}
            title={t('home.highlights.title')}
          />

          <div className="flex lg:grid lg:grid-cols-4 gap-5 overflow-x-auto lg:overflow-visible snap-x snap-mandatory scroll-px-6 -mx-6 px-6 pb-6 lg:mx-0 lg:px-0 lg:pb-0 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
            {([
              { icon: Target, title: t('home.highlights.competition.title'), desc: t('home.highlights.competition.desc'), accent: 'yellow' },
              { icon: Medal, title: t('home.highlights.scouting.title'), desc: t('home.highlights.scouting.desc'), accent: 'cyan' },
              { icon: Play, title: t('home.highlights.coverage.title'), desc: t('home.highlights.coverage.desc'), accent: 'red' },
              { icon: Sparkles, title: t('home.highlights.showcase.title'), desc: t('home.highlights.showcase.desc'), accent: 'purple' },
            ] as const).map((feature, i) => {
              const tone = HIGHLIGHT_ACCENTS[feature.accent];
              const Icon = feature.icon;
              return (
                <motion.div
                  key={feature.title}
                  initial={{ opacity: 0, y: 40 }}
                  whileInView={{ opacity: 1, y: 0 }}
                  viewport={{ once: true }}
                  transition={{ delay: i * 0.08 }}
                  className="snap-start shrink-0 w-[85%] sm:w-[60%] md:w-[45%] lg:w-auto lg:shrink"
                >
                  <div className={cn(
                    'h-full min-h-[360px] rounded-3xl bg-surface-card border border-edge overflow-hidden transition-colors',
                    tone.hoverBorder,
                  )}>
                    {/* Accent gradient bar at top */}
                    <div className={cn('h-1 bg-gradient-to-r', tone.topBar)} />

                    <div className="p-6 lg:p-7 space-y-5">
                      <div className={cn(
                        'h-48 lg:h-52 rounded-2xl bg-gradient-to-br border relative overflow-hidden flex items-center justify-center',
                        tone.gradient,
                        tone.border,
                      )}>
                        <Icon className={cn('w-16 h-16', tone.iconOnSlot)} />
                        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_rgba(255,255,255,0.03),_transparent_70%)]" />
                      </div>
                      <div className="space-y-2">
                        <h3 className="font-heading text-xl font-bold uppercase tracking-tight text-content-heading">
                          {feature.title}
                        </h3>
                        <p className="font-body text-sm text-content-muted leading-relaxed">
                          {feature.desc}
                        </p>
                      </div>
                    </div>
                  </div>
                </motion.div>
              );
            })}
          </div>
        </motion.section>

        {/* ═══════════════════════════════════════════════
            SECTION 5 — How It Works (numbered horizontal timeline)
            Desktop (md+): 3 nodes connected by a horizontal yellow gradient
            line. Mobile: stacked vertical flow; the zero-padded numerals
            carry the directional cue so we skip an explicit connector to
            keep the mobile layout airy.
        ═══════════════════════════════════════════════ */}
        <section className="space-y-10">
          <SectionHeader
            label={t('home.how.label')}
            title={t('home.how.title')}
          />

          <div className="relative grid grid-cols-1 md:grid-cols-3 gap-10 md:gap-6 max-w-4xl mx-auto">
            {/* Desktop connector — animated scaleX on viewport entry */}
            <motion.div
              initial={{ scaleX: 0 }}
              whileInView={{ scaleX: 1 }}
              viewport={{ once: true }}
              transition={{ duration: 0.8, ease: [0.16, 1, 0.3, 1], delay: 0.3 }}
              className="hidden md:block absolute top-8 left-[calc(16.67%+1rem)] right-[calc(16.67%+1rem)] h-px bg-gradient-to-r from-yellow-500/40 via-yellow-500/60 to-yellow-500/40 origin-left"
            />

            {[
              { step: '01', title: t('home.how.step1_title'), desc: t('home.how.step1_desc') },
              { step: '02', title: t('home.how.step2_title'), desc: t('home.how.step2_desc') },
              { step: '03', title: t('home.how.step3_title'), desc: t('home.how.step3_desc') },
            ].map((item, i) => (
              <motion.div
                key={item.step}
                initial={{ opacity: 0, y: 20 }}
                whileInView={{ opacity: 1, y: 0 }}
                viewport={{ once: true }}
                transition={{ delay: i * 0.1 }}
                className="relative flex flex-col items-center text-center md:items-start md:text-left"
              >
                {/* Massive watermark number behind content */}
                <span className="absolute -top-6 left-1/2 -translate-x-1/2 md:left-0 md:translate-x-0 font-heading text-[80px] md:text-[100px] font-black italic text-content-heading opacity-[0.06] leading-none pointer-events-none select-none">
                  {item.step}
                </span>

                <div className="relative z-10 w-16 h-16 rounded-full bg-yellow-500 text-zinc-950 flex items-center justify-center font-heading font-black text-2xl italic shadow-[0_0_40px_rgba(246,216,6,0.25)]">
                  {item.step}
                </div>
                <div className="mt-6 space-y-2 max-w-xs md:max-w-none">
                  <h3 className="font-heading text-xl md:text-2xl font-black italic text-content-heading">
                    {item.title}
                  </h3>
                  <p className="font-body text-sm text-content-muted leading-relaxed">
                    {item.desc}
                  </p>
                </div>
              </motion.div>
            ))}
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 6 — Final CTA
        ═══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0 }}
          whileInView={{ opacity: 1 }}
          viewport={{ once: true }}
          className="relative overflow-hidden rounded-3xl px-6 py-16 md:px-12 md:py-20 lg:py-28 text-center"
        >
          {/* Background layers */}
          <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/10 via-zinc-900 to-zinc-900 border border-yellow-500/10 rounded-3xl" />
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(246,216,6,0.08),_transparent_60%)]" />

          {/* Thin diagonal yellow accent lines */}
          <div className="absolute top-16 left-0 w-[40%] h-px bg-gradient-to-r from-yellow-500/5 to-transparent rotate-6 pointer-events-none" />
          <div className="absolute bottom-20 right-0 w-[35%] h-px bg-gradient-to-l from-yellow-500/5 to-transparent -rotate-6 pointer-events-none" />

          <div className="relative space-y-6 md:space-y-8">
            <h2 className="font-heading text-5xl md:text-7xl font-black text-white tracking-tighter italic uppercase">
              {t('home.cta.title')}
            </h2>
            <p className="font-body text-content-muted text-base md:text-lg max-w-lg mx-auto leading-relaxed">
              {t('home.cta.desc')}
            </p>
            <div className="flex flex-col sm:flex-row gap-4 justify-center pt-2">
              <button
                onClick={() => onRegister()}
                className="group w-full sm:w-auto px-12 py-4 bg-yellow-500 text-black font-heading font-bold text-sm uppercase tracking-[0.2em] rounded-xl hover:bg-yellow-400 transition-all shadow-[0_0_60px_rgba(234,179,8,0.25)] hover:shadow-[0_0_80px_rgba(234,179,8,0.4)] hover:scale-[1.02] cursor-pointer"
              >
                <span className="flex items-center justify-center gap-2">
                  {t('home.cta.register')}
                  <ArrowRight className="w-4 h-4 group-hover:translate-x-1 transition-transform" />
                </span>
              </button>
              <button
                onClick={() => onNavigate('signup')}
                className="w-full sm:w-auto px-12 py-4 border-2 border-zinc-600 text-white font-heading font-bold text-sm uppercase tracking-[0.2em] rounded-xl hover:border-yellow-500/50 hover:bg-yellow-500/5 transition-all backdrop-blur-sm cursor-pointer"
              >
                {t('home.cta.events')}
              </button>
            </div>
          </div>
        </motion.section>
      </div>
    </div>
  );
}
