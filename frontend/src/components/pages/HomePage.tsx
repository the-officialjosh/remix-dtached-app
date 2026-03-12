import React, { useState, useEffect } from 'react';
import {
  Trophy, Zap, Shield, Star, Search, ChevronRight, MapPin, Calendar,
  Users, Play, ArrowRight, Flame, Target, Medal, Clock, Sparkles, Camera, Radio
} from 'lucide-react';
import { motion } from 'motion/react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import type { Player, TeamStandings } from '../../types';

interface HomePageProps {
  players: Player[];
  teams: TeamStandings[];
  publishedEvents: any[];
  expandedCategories: Record<string, boolean>;
  toggleCategory: (key: string) => void;
  onPlayerClick: (player: Player) => void;
  onTeamClick: (team: TeamStandings) => void;
  onRegister: (eventType?: 'camp' | 'tournament') => void;
}

/* ─── Animated Counter ─── */
function AnimatedNumber({ target, duration = 2000, suffix = '' }: { target: number; duration?: number; suffix?: string }) {
  const [value, setValue] = useState(0);
  useEffect(() => {
    let start = 0;
    const step = target / (duration / 16);
    const timer = setInterval(() => {
      start += step;
      if (start >= target) { setValue(target); clearInterval(timer); }
      else setValue(Math.floor(start));
    }, 16);
    return () => clearInterval(timer);
  }, [target, duration]);
  return <>{value}{suffix}</>;
}

export default function HomePage({
  players, teams, publishedEvents, expandedCategories, toggleCategory, onPlayerClick, onTeamClick, onRegister
}: HomePageProps) {
  const { t, language } = useLanguage();
  const flags = useFeatureFlags();
  const hasData = players.length > 0;

  // ── Derive event info dynamically from published events ──
  const mainEvent = publishedEvents[0]; // First published event is the featured one

  const FR_MONTHS = ['', 'Janvier', 'Février', 'Mars', 'Avril', 'Mai', 'Juin', 'Juillet', 'Août', 'Septembre', 'Octobre', 'Novembre', 'Décembre'];
  const EN_MONTHS = ['', 'January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

  const formatDateRange = (startDate?: string, endDate?: string, uppercase = false) => {
    if (!startDate) return t('home.hero.date');
    const s = new Date(startDate + 'T00:00:00');
    const e = endDate ? new Date(endDate + 'T00:00:00') : s;
    const sDay = s.getDate();
    const eDay = e.getDate();
    const sMonth = s.getMonth() + 1;
    const sYear = s.getFullYear();
    const months = language === 'fr' ? FR_MONTHS : EN_MONTHS;
    const monthName = months[sMonth];
    if (sDay === eDay || startDate === endDate) {
      const str = language === 'fr' ? `${sDay} ${monthName}, ${sYear}` : `${monthName} ${sDay}, ${sYear}`;
      return uppercase ? str.toUpperCase() : str;
    }
    const str = language === 'fr'
      ? `${sDay}–${eDay} ${monthName}, ${sYear}`
      : `${monthName} ${sDay}–${eDay}, ${sYear}`;
    return uppercase ? str.toUpperCase() : str;
  };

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

  // Hero content — derived from the main published event
  const heroDate = mainEvent
    ? `${formatDateRange(mainEvent.startDate, mainEvent.endDate, true)} • ${(mainEvent.city || 'MONTRÉAL').toUpperCase()}`
    : t('home.hero.date');

  // Hero title: extract a meaningful display name from the event
  const heroEventName = mainEvent?.name || 'Tournoi Dtached';
  // Split name for two-line display (e.g. "Tournoi Dtached 2026" -> "TOURNOI" / "DTACHED")
  const heroNameParts = heroEventName.replace(/\s*\d{4}\s*$/, '').split(/\s+/);
  const heroLine1 = heroNameParts.length > 1 ? heroNameParts[0] : '';
  const heroLine2 = heroNameParts.length > 1 ? heroNameParts.slice(1).join(' ') : heroNameParts[0];
  const heroYear = mainEvent?.startDate ? new Date(mainEvent.startDate + 'T00:00:00').getFullYear() : 2026;
  const heroCity = mainEvent?.city || 'Montréal';
  const heroFormat = mainEvent?.format || '7v7';
  const heroDescription = mainEvent?.description || '';

  // Badge text
  const heroBadge = mainEvent
    ? `${t('home.hero.edition')} • ${heroCity}`
    : `${t('home.hero.edition')} • Montréal`;

  return (
    <div>
      {/* ═══════════════════════════════════════════════
          HERO — Full-viewport cinematic landing
      ═══════════════════════════════════════════════ */}
      <div className="relative mb-0" style={{ height: 'calc(100vh - 73px)', marginLeft: 'calc(-50vw + 50%)', marginRight: 'calc(-50vw + 50%)', marginTop: '-3rem', width: '100vw' }}>
        <div className="absolute inset-0 bg-cover bg-center bg-no-repeat" style={{ backgroundImage: `url('/tournoi.png')` }} />
        <div className="absolute inset-0 bg-black/60" />
        <div className="absolute inset-0 bg-gradient-to-b from-black/80 via-transparent to-black" />

        {/* Animated light streaks */}
        <div className="absolute inset-0 overflow-hidden pointer-events-none">
          <div className="absolute top-1/4 -left-20 w-96 h-px bg-gradient-to-r from-transparent via-yellow-500/30 to-transparent rotate-12 animate-pulse" />
          <div className="absolute top-1/3 -right-20 w-80 h-px bg-gradient-to-r from-transparent via-yellow-500/20 to-transparent -rotate-12 animate-pulse" style={{ animationDelay: '1s' }} />
          <div className="absolute bottom-1/3 left-1/4 w-64 h-px bg-gradient-to-r from-transparent via-white/10 to-transparent rotate-45 animate-pulse" style={{ animationDelay: '2s' }} />
        </div>

        <div className="relative h-full flex flex-col items-center justify-center text-center px-6">
          {/* Event badge */}
          <motion.div
            initial={{ opacity: 0, y: -30 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5 }}
            className="mb-6"
          >
            <span className="inline-flex items-center gap-2 px-5 py-2 bg-yellow-500/10 border border-yellow-500/30 rounded-full text-yellow-500 text-[10px] font-black uppercase tracking-[0.3em] backdrop-blur-sm">
              <Flame className="w-3.5 h-3.5" /> {heroBadge}
            </span>
          </motion.div>

          {/* Main title — dynamic from event name */}
          <motion.h1
            initial={{ opacity: 0, y: 30 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.7, delay: 0.1 }}
            className="text-white"
          >
            {heroLine1 && (
              <span className="block text-xl md:text-3xl font-bold uppercase tracking-[0.3em] text-zinc-300">{heroLine1}</span>
            )}
            <span className="block text-6xl md:text-9xl font-black uppercase tracking-tighter italic mt-2 leading-none">
              {heroLine2} <span className="text-yellow-500">{heroYear}</span>
            </span>
          </motion.h1>

          {/* Subtitle — from event description */}
          <motion.p
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ delay: 0.4 }}
            className="mt-6 text-zinc-400 text-base md:text-lg font-medium max-w-xl"
          >
            {heroDescription || t('home.hero.subtitle')}
          </motion.p>

          {/* Event details pills */}
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ delay: 0.5 }}
            className="flex flex-wrap items-center justify-center gap-3 mt-8"
          >
            <div className="flex items-center gap-2 px-4 py-2 bg-zinc-900/60 backdrop-blur-md border border-zinc-700/50 rounded-full">
              <Calendar className="w-3.5 h-3.5 text-yellow-500" />
              <span className="text-xs font-bold text-zinc-300 uppercase tracking-wider">{heroDate}</span>
            </div>
            <div className="flex items-center gap-2 px-4 py-2 bg-zinc-900/60 backdrop-blur-md border border-zinc-700/50 rounded-full">
              <MapPin className="w-3.5 h-3.5 text-yellow-500" />
              <span className="text-xs font-bold text-zinc-300 uppercase tracking-wider">{heroCity}, QC</span>
            </div>
            <div className="flex items-center gap-2 px-4 py-2 bg-zinc-900/60 backdrop-blur-md border border-zinc-700/50 rounded-full">
              <Users className="w-3.5 h-3.5 text-yellow-500" />
              <span className="text-xs font-bold text-zinc-300 uppercase tracking-wider">{heroFormat} • Flag Football</span>
            </div>
          </motion.div>

          {/* CTA buttons */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.6 }}
            className="flex flex-col sm:flex-row gap-4 mt-10"
          >
            <button
              onClick={() => onRegister()}
              className="group relative px-10 py-4 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-2xl hover:bg-yellow-400 transition-all shadow-[0_0_60px_rgba(234,179,8,0.25)] hover:shadow-[0_0_80px_rgba(234,179,8,0.4)] hover:scale-[1.02]"
            >
              <span className="relative z-10 flex items-center gap-2">
                {t('home.hero.register')}
                <ArrowRight className="w-4 h-4 group-hover:translate-x-1 transition-transform" />
              </span>
            </button>
            <button
              onClick={() => onRegister()}
              className="px-10 py-4 border-2 border-zinc-600 text-white font-black uppercase tracking-widest rounded-2xl hover:border-yellow-500/50 hover:bg-yellow-500/5 transition-all backdrop-blur-sm"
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
            SECTION 1 — Platform Highlights
        ═══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0 }}
          whileInView={{ opacity: 1 }}
          viewport={{ once: true, margin: "-100px" }}
          className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6"
        >
          {[
            { icon: Target, title: t('home.highlights.competition.title'), desc: t('home.highlights.competition.desc'), color: 'text-yellow-500', bg: 'bg-yellow-500/5 border-yellow-500/20' },
            { icon: Medal, title: t('home.highlights.scouting.title'), desc: t('home.highlights.scouting.desc'), color: 'text-cyan-400', bg: 'bg-cyan-500/5 border-cyan-500/20' },
            { icon: Play, title: t('home.highlights.coverage.title'), desc: t('home.highlights.coverage.desc'), color: 'text-red-400', bg: 'bg-red-500/5 border-red-500/20' },
            { icon: Sparkles, title: t('home.highlights.showcase.title'), desc: t('home.highlights.showcase.desc'), color: 'text-purple-400', bg: 'bg-purple-500/5 border-purple-500/20' },
          ].map((feature, i) => (
            <motion.div
              key={feature.title}
              initial={{ opacity: 0, y: 40 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true }}
              transition={{ delay: i * 0.1 }}
              className={`${feature.bg} border rounded-3xl p-6 space-y-4 hover:scale-[1.02] transition-all group`}
            >
              <div className={`w-12 h-12 rounded-2xl bg-zinc-900 flex items-center justify-center`}>
                <feature.icon className={`w-6 h-6 ${feature.color}`} />
              </div>
              <h3 className="text-lg font-black text-white uppercase tracking-tight">{feature.title}</h3>
              <p className="text-sm text-zinc-500 leading-relaxed">{feature.desc}</p>
            </motion.div>
          ))}
        </motion.section>

        {/* ═══════════════════════════════════════════════
            SECTION 2 — Events (Dynamic from Backend)
        ═══════════════════════════════════════════════ */}
        {publishedEvents.length > 0 && (
          <section className="space-y-8">
            <div className="flex items-end justify-between">
              <div>
                <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-2">{t('home.events.upcoming')}</p>
                <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase">{t('home.events')}</h2>
              </div>
            </div>
            <div className={cn("grid gap-8", publishedEvents.length === 1 ? "grid-cols-1" : "grid-cols-1 md:grid-cols-2")}>
              {publishedEvents.map((event: any, idx: number) => {
                const eventDate = formatShortDate(event.startDate, event.endDate);
                const eventCity = event.city || 'Montréal';
                const displayName = (event.name || '').replace(/\s*\d{4}\s*$/, '');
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
                      "relative rounded-3xl overflow-hidden group cursor-pointer",
                      publishedEvents.length === 1 ? "aspect-[21/9]" : "aspect-[4/3]"
                    )}
                    onClick={() => onRegister(isCamp ? 'camp' : 'tournament')}
                  >
                    <img src={bannerSrc} alt={event.name} className="absolute inset-0 w-full h-full object-cover transition-transform duration-700 group-hover:scale-110" />
                    <div className="absolute inset-0 bg-gradient-to-t from-black via-black/60 to-black/10" />

                    <div className="relative h-full flex flex-col justify-between p-6 md:p-8">
                      {/* Top — badges */}
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2 flex-wrap">
                          <span className="inline-flex items-center gap-1.5 bg-yellow-500 text-black text-[10px] font-black uppercase tracking-widest px-3 py-1.5 rounded-full shadow-lg">
                            <Calendar className="w-3 h-3" /> {eventDate}
                          </span>
                          <span className={cn(
                            "px-3 py-1.5 rounded-full text-[10px] font-black uppercase tracking-widest backdrop-blur-sm",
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
                        <h3 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic leading-none">
                          {line1}{line2 && <><br />{line2}</>}
                        </h3>

                        <div className="flex flex-wrap items-center gap-3">
                          <div className="flex items-center gap-1.5 text-zinc-300">
                            <MapPin className="w-3.5 h-3.5 text-yellow-500" />
                            <span className="text-xs font-bold">{eventCity}</span>
                          </div>
                          {event.format && (
                            <div className="flex items-center gap-1.5 text-zinc-300">
                              <Users className="w-3.5 h-3.5 text-yellow-500" />
                              <span className="text-xs font-bold">{event.format}</span>
                            </div>
                          )}
                          {event.entryFee != null && (
                            <div className="flex items-center gap-1.5 text-zinc-300">
                              <span className="text-xs font-bold text-yellow-500">${event.entryFee}</span>
                              <span className="text-xs font-bold text-zinc-500">{t('home.events.per_player')}</span>
                            </div>
                          )}
                        </div>

                        {/* Capacity bar */}
                        {maxTeams > 0 && (
                          <div className="max-w-xs">
                            <div className="flex justify-between mb-1">
                              <span className="text-[9px] font-bold text-zinc-400 uppercase tracking-widest">{registeredTeams}/{maxTeams} {t('home.events.teams_registered')}</span>
                              <span className="text-[9px] font-bold text-zinc-500">{fillPercent}%</span>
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

                        <button className="inline-flex items-center gap-2 px-8 py-3.5 bg-yellow-500 text-black font-black uppercase tracking-widest text-xs rounded-xl hover:bg-yellow-400 transition-all shadow-[0_0_40px_rgba(234,179,8,0.2)] group/btn">
                          {t('home.hero.register')}
                          <ArrowRight className="w-3.5 h-3.5 group-hover/btn:translate-x-1 transition-transform" />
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
            SECTION 3 — By the Numbers / Stats
        ═══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0 }}
          whileInView={{ opacity: 1 }}
          viewport={{ once: true }}
          className="relative overflow-hidden rounded-3xl bg-zinc-900 border border-zinc-800 p-10 md:p-14"
        >
          <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/5 via-transparent to-transparent" />
          <div className="relative">
            <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-2">{t('home.stats.label')}</p>
            <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase mb-10">{t('home.stats.title')}</h2>
            <div className="grid grid-cols-2 md:grid-cols-4 gap-8">
              {[
                { value: players.length || 0, suffix: players.length > 0 ? '+' : '', label: t('home.stats.athletes'), color: 'text-yellow-500' },
                { value: teams.length || 0, suffix: teams.length > 0 ? '+' : '', label: t('home.stats.teams'), color: 'text-cyan-400' },
                { value: publishedEvents.length || 0, suffix: '', label: t('home.stats.events'), color: 'text-green-400' },
                { value: new Set(publishedEvents.map((e: any) => e.city).filter(Boolean)).size || 0, suffix: '', label: t('home.stats.cities'), color: 'text-pink-400' },
              ].map((stat) => (
                <div key={stat.label} className="text-center space-y-2">
                  <p className={`text-5xl md:text-6xl font-black ${stat.color} tracking-tight`}>
                    <AnimatedNumber target={stat.value} suffix={stat.suffix} />
                  </p>
                  <p className="text-xs font-bold text-zinc-500 uppercase tracking-widest">{stat.label}</p>
                </div>
              ))}
            </div>
          </div>
        </motion.section>

        {/* ═══════════════════════════════════════════════
            SECTION 4 — What to Expect
        ═══════════════════════════════════════════════ */}
        <section className="space-y-10">
          <div className="text-center max-w-2xl mx-auto">
            <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-3">{t('home.expect.label')}</p>
            <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase">{t('home.expect.title')}</h2>
            <p className="text-zinc-400 mt-3 text-sm md:text-base">{t('home.expect.desc')}</p>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {[
              { icon: Trophy, label: t('home.expect.leaderboard'), desc: t('home.expect.leaderboard_desc'), accent: 'from-yellow-500 to-amber-400', bg: 'bg-yellow-500/8', border: 'border-yellow-500/15', text: 'text-yellow-500' },
              { icon: Users, label: t('home.expect.standings'), desc: t('home.expect.standings_desc'), accent: 'from-cyan-500 to-blue-400', bg: 'bg-cyan-500/8', border: 'border-cyan-500/15', text: 'text-cyan-400' },
              { icon: Calendar, label: t('home.expect.schedule'), desc: t('home.expect.schedule_desc'), accent: 'from-green-500 to-emerald-400', bg: 'bg-green-500/8', border: 'border-green-500/15', text: 'text-green-400' },
              { icon: Camera, label: t('home.expect.media'), desc: t('home.expect.media_desc'), accent: 'from-purple-500 to-violet-400', bg: 'bg-purple-500/8', border: 'border-purple-500/15', text: 'text-purple-400' },
              { icon: Radio, label: t('home.expect.livestream'), desc: t('home.expect.livestream_desc'), accent: 'from-red-500 to-rose-400', bg: 'bg-red-500/8', border: 'border-red-500/15', text: 'text-red-400' },
              { icon: Shield, label: t('home.expect.compete'), desc: t('home.expect.compete_desc'), accent: 'from-pink-500 to-rose-400', bg: 'bg-pink-500/8', border: 'border-pink-500/15', text: 'text-pink-400' },
            ].map((feature, i) => (
              <motion.div
                key={i}
                initial={{ opacity: 0, y: 20 }}
                whileInView={{ opacity: 1, y: 0 }}
                viewport={{ once: true }}
                transition={{ delay: i * 0.08 }}
                className={cn("group relative rounded-2xl border overflow-hidden transition-all duration-300 hover:scale-[1.02]", feature.border)}
              >
                <div className={cn("absolute top-0 left-0 right-0 h-0.5 bg-gradient-to-r", feature.accent)} />
                <div className={cn("absolute inset-0", feature.bg)} />
                <div className="relative p-6 space-y-4">
                  <div className="flex items-center gap-3">
                    <div className="w-10 h-10 rounded-xl flex items-center justify-center bg-zinc-800/60 border border-zinc-700/30">
                      <feature.icon className={cn("w-5 h-5", feature.text)} />
                    </div>
                    <h3 className="text-sm font-black text-white uppercase tracking-wider">{feature.label}</h3>
                  </div>
                  <p className="text-xs text-zinc-400 leading-relaxed">{feature.desc}</p>
                </div>
              </motion.div>
            ))}
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 5 — How It Works
        ═══════════════════════════════════════════════ */}
        <section className="space-y-10">
          <div className="text-center">
            <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-3">{t('home.how.label')}</p>
            <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase">{t('home.how.title')}</h2>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-6 max-w-4xl mx-auto">
            {[
              { step: '01', title: t('home.how.step1_title'), desc: t('home.how.step1_desc'), accent: 'text-yellow-500', border: 'border-yellow-500/20' },
              { step: '02', title: t('home.how.step2_title'), desc: t('home.how.step2_desc'), accent: 'text-cyan-400', border: 'border-cyan-500/20' },
              { step: '03', title: t('home.how.step3_title'), desc: t('home.how.step3_desc'), accent: 'text-green-400', border: 'border-green-500/20' },
            ].map((item, i) => (
              <motion.div
                key={i}
                initial={{ opacity: 0, y: 20 }}
                whileInView={{ opacity: 1, y: 0 }}
                viewport={{ once: true }}
                transition={{ delay: i * 0.1 }}
                className={cn("relative bg-zinc-900/40 border rounded-2xl p-8 text-center space-y-4", item.border)}
              >
                <span className={cn("text-5xl font-black italic", item.accent, "opacity-20")}>{item.step}</span>
                <h3 className="text-base font-black text-white uppercase tracking-wider">{item.title}</h3>
                <p className="text-xs text-zinc-400 leading-relaxed">{item.desc}</p>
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
          className="relative overflow-hidden rounded-3xl p-12 md:p-20 text-center"
        >
          <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/10 via-zinc-900 to-zinc-900 border border-yellow-500/10 rounded-3xl" />
          <div className="absolute inset-0 bg-[radial-gradient(circle_at_top_right,_rgba(234,179,8,0.08),_transparent_50%)]" />
          <div className="relative space-y-6">
            <h2 className="text-4xl md:text-6xl font-black text-white tracking-tighter italic uppercase">
              {t('home.cta.title')}
            </h2>
            <p className="text-zinc-400 text-base md:text-lg max-w-lg mx-auto">
              {t('home.cta.desc')}
            </p>
            <div className="flex flex-col sm:flex-row gap-4 justify-center mt-8">
              <button
                onClick={() => onRegister()}
                className="px-10 py-4 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-2xl hover:bg-yellow-400 transition-all shadow-[0_0_60px_rgba(234,179,8,0.2)] hover:shadow-[0_0_80px_rgba(234,179,8,0.35)] hover:scale-[1.02]"
              >
                {t('home.cta.register')}
              </button>
              <button
                onClick={() => onRegister()}
                className="px-10 py-4 border-2 border-zinc-700 text-white font-black uppercase tracking-widest rounded-2xl hover:border-yellow-500/50 transition-all"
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
