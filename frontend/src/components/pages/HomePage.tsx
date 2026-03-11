import React, { useState, useEffect } from 'react';
import {
  Trophy, Zap, Shield, Star, Search, ChevronRight, MapPin, Calendar,
  Users, Play, ArrowRight, Flame, Target, Medal, Clock, Sparkles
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
        <div className="absolute inset-0 bg-cover bg-center bg-no-repeat" style={{ backgroundImage: `url('/bg.png')` }} />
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
                // Split event name for display (remove trailing year)
                const displayName = (event.name || '').replace(/\s*\d{4}\s*$/, '');
                const nameParts = displayName.split(/\s+/);
                const line1 = nameParts.length > 1 ? nameParts.slice(0, Math.ceil(nameParts.length / 2)).join(' ') : displayName;
                const line2 = nameParts.length > 1 ? nameParts.slice(Math.ceil(nameParts.length / 2)).join(' ') : '';
                const isCamp = event.eventType === 'CAMP';
                const bannerFallback = isCamp ? '/camp.png' : '/tournoi.png';
                const bannerSrc = event.bannerUrl || bannerFallback;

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
                    <div className="absolute inset-0 bg-gradient-to-t from-black via-black/50 to-transparent" />
                    <div className={`absolute inset-0 bg-gradient-to-${idx % 2 === 0 ? 'r' : 'l'} from-black/40 to-transparent`} />
                    <div className="relative h-full flex flex-col justify-between p-8">
                      <div className="flex items-center gap-3">
                        <span className="inline-flex items-center gap-1.5 bg-yellow-500 text-black text-[10px] font-black uppercase tracking-widest px-3 py-1.5 rounded-full">
                          <Calendar className="w-3 h-3" /> {eventDate}
                        </span>
                        <span className={cn(
                          "px-3 py-1.5 rounded-full text-[10px] font-black uppercase tracking-widest",
                          isCamp
                            ? "bg-orange-500/20 text-orange-400 border border-orange-500/30"
                            : "bg-blue-500/20 text-blue-400 border border-blue-500/30"
                        )}>
                          {event.eventType === 'CAMP' ? t('home.events.camp') : t('home.events.tournament')}
                        </span>
                      </div>
                      <div className="space-y-4">
                        <h3 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic leading-none">
                          {line1}{line2 && <><br />{line2}</>}
                        </h3>
                        <p className="text-zinc-400 text-sm font-medium">{eventCity}</p>
                        <button className="inline-flex items-center gap-2 px-6 py-3 bg-white/10 backdrop-blur-md border border-white/20 text-white font-bold uppercase tracking-widest text-xs rounded-xl hover:bg-white/20 transition-all group/btn">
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
                { value: 200, suffix: '+', label: t('home.stats.athletes'), color: 'text-yellow-500' },
                { value: 16, suffix: '+', label: t('home.stats.teams'), color: 'text-cyan-400' },
                { value: 5, suffix: '', label: t('home.stats.editions'), color: 'text-green-400' },
                { value: 2, suffix: '', label: t('home.stats.days'), color: 'text-pink-400' },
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
            SECTION 4 — Leaderboard Preview or Coming Soon
        ═══════════════════════════════════════════════ */}
        {flags.leaderboard && (
          <section className="space-y-8">
            <div className="flex items-end justify-between">
              <div>
                <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-2">{t('home.leaderboard.performance')}</p>
                <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase">{t('leaderboard.stat_leaders')}</h2>
              </div>
            </div>

            {hasData ? (
              <>
                {/* Category leader mini-cards */}
                <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
                  {[
                    { label: t('leaderboard.passing'), key: 'total_pass_yards', icon: Zap, color: 'text-blue-400' },
                    { label: t('leaderboard.receiving'), key: 'total_yards', icon: Zap, color: 'text-yellow-400' },
                    { label: t('leaderboard.touchdowns'), key: 'total_touchdowns', icon: Trophy, color: 'text-amber-400' },
                    { label: t('leaderboard.receptions'), key: 'total_catches', icon: Star, color: 'text-pink-400' },
                    { label: t('leaderboard.interceptions'), key: 'total_interceptions', icon: Shield, color: 'text-purple-400' },
                    { label: t('leaderboard.sacks'), key: 'total_sacks', icon: Zap, color: 'text-red-400' },
                  ].map((cat) => {
                    const leader = [...players].sort((a, b) => (b[cat.key as keyof Player] as number || 0) - (a[cat.key as keyof Player] as number || 0))[0];
                    return (
                      <div
                        key={cat.key}
                        onClick={() => leader && onPlayerClick(leader)}
                        className="bg-zinc-900 border border-zinc-800 rounded-2xl p-4 hover:border-yellow-500/50 transition-all cursor-pointer group relative overflow-hidden"
                      >
                        <div className="absolute top-0 right-0 p-2 opacity-10 group-hover:opacity-20 transition-opacity">
                          <cat.icon className="w-12 h-12" />
                        </div>
                        <p className="text-[8px] font-black uppercase tracking-[0.2em] text-zinc-500 mb-2">{cat.label}</p>
                        {leader ? (
                          <div className="flex items-center gap-2 relative z-10">
                            <div className="w-8 h-8 rounded-lg overflow-hidden border border-zinc-800">
                              <img src={leader.photo || `https://picsum.photos/seed/${leader.id}/100/100`} className="w-full h-full object-cover" />
                            </div>
                            <div>
                              <p className="text-[10px] font-black text-white italic uppercase tracking-tighter truncate w-16">{leader.name}</p>
                              <p className={cn("text-lg font-mono font-black", cat.color)}>{leader[cat.key as keyof Player] as number || 0}</p>
                            </div>
                          </div>
                        ) : (
                          <p className="text-zinc-600 italic text-[8px]">{t('leaderboard.no_data')}</p>
                        )}
                      </div>
                    );
                  })}
                </div>

                {/* Top 3 leaderboard panels */}
                <div className="grid grid-cols-1 lg:grid-cols-2 gap-8">
                  {[
                    { title: t('leaderboard.passing_leaders'), key: 'total_pass_yards', icon: Zap, isQB: true },
                    { title: t('leaderboard.receiving_leaders'), key: 'total_yards', icon: Zap },
                    { title: t('leaderboard.touchdown_leaders'), key: 'total_touchdowns', icon: Trophy },
                    { title: t('leaderboard.reception_leaders'), key: 'total_catches', icon: Star },
                  ].map((category) => {
                    const isExpanded = expandedCategories[category.key];
                    const displayedPlayers = [...players]
                      .sort((a, b) => (b[category.key as keyof Player] as number || 0) - (a[category.key as keyof Player] as number || 0))
                      .slice(0, isExpanded ? 20 : 3);

                    return (
                      <div key={category.key} className="bg-zinc-900/50 rounded-3xl border border-zinc-800 overflow-hidden">
                        <div className="p-6 border-b border-zinc-800 flex items-center justify-between bg-zinc-800/20">
                          <h3 className="text-lg font-bold text-white flex items-center gap-2 uppercase tracking-tighter italic">
                            <category.icon className="w-5 h-5 text-yellow-500" />
                            {category.title}
                          </h3>
                          <button
                            onClick={() => toggleCategory(category.key)}
                            className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.2em] hover:text-yellow-400 transition-colors"
                          >
                            {isExpanded ? t('leaderboard.show_less') : t('leaderboard.view_all')}
                          </button>
                        </div>
                        <div className="divide-y divide-zinc-800">
                          {displayedPlayers.map((player, idx) => {
                            const cmpPct = player.total_pass_attempts ? Math.round((player.total_pass_completions || 0) / player.total_pass_attempts * 100) : 0;
                            return (
                              <div
                                key={player.id}
                                className="p-4 flex items-center justify-between hover:bg-zinc-800/30 transition-colors group cursor-pointer"
                                onClick={() => onPlayerClick(player)}
                              >
                                <div className="flex items-center gap-4">
                                  <span className="text-xl font-black text-zinc-800 italic w-6">{idx + 1 < 10 ? `0${idx + 1}` : idx + 1}</span>
                                  <div className="w-10 h-10 rounded-full overflow-hidden border border-zinc-800 group-hover:border-yellow-500/50 transition-all">
                                    <img
                                      src={player.photo || `https://picsum.photos/seed/${player.id}/100/100`}
                                      alt={player.name}
                                      className="w-full h-full object-cover grayscale group-hover:grayscale-0 transition-all"
                                      referrerPolicy="no-referrer"
                                    />
                                  </div>
                                  <div>
                                    <p className="font-bold text-white group-hover:text-yellow-400 transition-colors">{player.name}</p>
                                    <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">{player.team_name}</p>
                                  </div>
                                </div>
                                <div className="text-right">
                                  <div className="font-mono text-lg font-black text-yellow-400">
                                    {player[category.key as keyof Player] as number || 0}
                                  </div>
                                  {category.isQB && (
                                    <p className="text-[9px] text-zinc-500 font-bold uppercase">
                                      {player.total_pass_completions}/{player.total_pass_attempts} • {cmpPct}%
                                    </p>
                                  )}
                                </div>
                              </div>
                            );
                          })}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </>
            ) : (
              /* ── Empty state: no data yet ── */
              <motion.div
                initial={{ opacity: 0, y: 20 }}
                whileInView={{ opacity: 1, y: 0 }}
                viewport={{ once: true }}
                className="relative bg-zinc-900/50 border border-zinc-800 rounded-3xl p-12 md:p-16 text-center overflow-hidden"
              >
                <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/3 via-transparent to-cyan-500/3" />
                <div className="relative space-y-4">
                  <div className="w-16 h-16 mx-auto bg-zinc-800 rounded-2xl flex items-center justify-center">
                    <Trophy className="w-8 h-8 text-yellow-500/50" />
                  </div>
                  <h3 className="text-2xl font-black text-white uppercase tracking-tight italic">{t('home.leaderboard.coming_soon')}</h3>
                  <p className="text-sm text-zinc-500 max-w-md mx-auto">
                    {t('home.leaderboard.coming_soon_desc')}
                  </p>
                  <button
                    onClick={() => onRegister()}
                    className="inline-flex items-center gap-2 px-6 py-3 bg-yellow-500/10 border border-yellow-500/30 text-yellow-500 font-bold uppercase tracking-widest text-xs rounded-xl hover:bg-yellow-500/20 transition-all mt-4"
                  >
                    {t('home.leaderboard.register_team')} <ArrowRight className="w-3.5 h-3.5" />
                  </button>
                </div>
              </motion.div>
            )}
          </section>
        )}

        {/* ═══════════════════════════════════════════════
            SECTION 5 — Team Rankings (if data exists)
        ═══════════════════════════════════════════════ */}
        {flags.standings && teams.length > 0 && (
          <section className="space-y-6">
            <div>
               <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-2">{t('home.rankings.label')}</p>
              <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase">{t('leaderboard.team_rankings')}</h2>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
              {[...teams]
                .sort((a, b) => b.pts - a.pts || b.pd - a.pd)
                .map((team, idx) => (
                  <motion.div
                    key={team.id}
                    initial={{ opacity: 0, y: 20 }}
                    whileInView={{ opacity: 1, y: 0 }}
                    viewport={{ once: true }}
                    transition={{ delay: idx * 0.05 }}
                    onClick={() => onTeamClick(team)}
                    className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 hover:border-yellow-500/50 transition-all cursor-pointer group relative overflow-hidden"
                  >
                    <div className="absolute top-0 right-0 p-6 opacity-5 group-hover:opacity-10 transition-opacity">
                      <Trophy className="w-24 h-24" />
                    </div>

                    <div className="flex items-start justify-between mb-6">
                      <div className="flex items-center gap-4">
                        <div className="w-12 h-12 bg-zinc-800 rounded-2xl flex items-center justify-center text-xl font-black text-white border border-zinc-700 group-hover:border-yellow-500/50 transition-all">
                          {team.name[0]}
                        </div>
                        <div>
                          <h4 className="text-lg font-black text-white italic uppercase tracking-tighter">{team.name}</h4>
                          <p className="text-[10px] text-yellow-500 font-bold uppercase tracking-widest">{team.division} {t('home.rankings.division')}</p>
                        </div>
                      </div>
                      <div className="text-right">
                        <p className="text-2xl font-black text-zinc-800 italic group-hover:text-yellow-500/20 transition-colors">
                          {idx + 1}{idx === 0 ? 'st' : idx === 1 ? 'nd' : idx === 2 ? 'rd' : 'th'}
                        </p>
                      </div>
                    </div>

                    <div className="grid grid-cols-3 gap-2">
                      <div className="bg-zinc-800/50 p-3 rounded-xl border border-zinc-700/50 text-center">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">{t('leaderboard.record')}</p>
                        <p className="text-sm font-mono text-white font-bold">{team.wins}-{team.losses}</p>
                      </div>
                      <div className="bg-zinc-800/50 p-3 rounded-xl border border-zinc-700/50 text-center">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">{t('leaderboard.pts')}</p>
                        <p className="text-sm font-mono text-yellow-400 font-bold">{team.pf}</p>
                      </div>
                      <div className="bg-zinc-800/50 p-3 rounded-xl border border-zinc-700/50 text-center">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">{t('leaderboard.allowed')}</p>
                        <p className="text-sm font-mono text-red-400 font-bold">{team.pa}</p>
                      </div>
                    </div>
                  </motion.div>
                ))}
            </div>
          </section>
        )}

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
