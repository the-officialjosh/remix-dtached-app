import React, { useState, useEffect, useRef, useCallback } from 'react';
import {
  Trophy, Zap, Shield, Star, Search, ChevronRight, MapPin, Calendar,
  Users, Play, ArrowRight, Target, Medal, Clock, Sparkles, Camera, Radio
} from 'lucide-react';
import { motion, useInView } from 'motion/react';
import { gsap } from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import { useSmoothScroll } from '../../lib/useSmoothScroll';
import type { Player, TeamStandings, TournamentEvent } from '../../types';

gsap.registerPlugin(ScrollTrigger);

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

/* ─── Animated Counter (GSAP-powered, triggers on scroll) ─── */
function AnimatedNumber({ target, suffix = '' }: { target: number; suffix?: string }) {
  const ref = useRef<HTMLSpanElement>(null);
  const isInView = useInView(ref, { once: true, margin: '-50px' });
  const [value, setValue] = useState(0);

  useEffect(() => {
    if (!isInView) return;
    const obj = { val: 0 };
    gsap.to(obj, {
      val: target,
      duration: 2,
      ease: 'power2.out',
      onUpdate: () => setValue(Math.floor(obj.val)),
    });
  }, [isInView, target]);

  return <span ref={ref}>{value}{suffix}</span>;
}

export default function HomePage({
  players, teams, publishedEvents, expandedCategories, toggleCategory, onPlayerClick, onTeamClick, onRegister, onNavigate
}: HomePageProps) {
  const { t, language } = useLanguage();
  const flags = useFeatureFlags();
  const hasData = players.length > 0;

  // ── Lenis smooth scroll ──
  useSmoothScroll();

  // ── GSAP refs ──
  const heroRef = useRef<HTMLDivElement>(null);
  const heroBgRef = useRef<HTMLDivElement>(null);
  const heroContentRef = useRef<HTMLDivElement>(null);
  const statsRef = useRef<HTMLElement>(null);
  const expectRef = useRef<HTMLElement>(null);
  const highlightsRef = useRef<HTMLElement>(null);
  const howRef = useRef<HTMLElement>(null);
  const ctaRef = useRef<HTMLElement>(null);

  // ── Hero parallax + content fade on scroll (GSAP ScrollTrigger) ──
  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced) return;

    const ctx = gsap.context(() => {
      // Background parallax — image moves at 40% scroll speed
      if (heroBgRef.current) {
        gsap.to(heroBgRef.current, {
          yPercent: 30,
          ease: 'none',
          scrollTrigger: {
            trigger: heroRef.current,
            start: 'top top',
            end: 'bottom top',
            scrub: true,
          },
        });
      }

      // Hero content fades + scales down as you scroll past
      if (heroContentRef.current) {
        gsap.to(heroContentRef.current, {
          opacity: 0,
          scale: 0.92,
          y: -60,
          ease: 'none',
          scrollTrigger: {
            trigger: heroRef.current,
            start: 'top top',
            end: '60% top',
            scrub: true,
          },
        });
      }

      // Light streaks get a subtle horizontal drift
      const streaks = heroRef.current?.querySelectorAll('.light-streak');
      streaks?.forEach((streak, i) => {
        gsap.to(streak, {
          x: i % 2 === 0 ? 80 : -80,
          opacity: 0,
          ease: 'none',
          scrollTrigger: {
            trigger: heroRef.current,
            start: 'top top',
            end: '70% top',
            scrub: true,
          },
        });
      });
    }, heroRef);

    return () => ctx.revert();
  }, []);

  // ── Stats section: glow pulse on scroll entry ──
  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced || !statsRef.current) return;

    const ctx = gsap.context(() => {
      // Diagonal stripe pattern slides in
      gsap.from('.stats-stripe-bg', {
        xPercent: -20,
        opacity: 0,
        duration: 1.5,
        ease: 'power2.out',
        scrollTrigger: {
          trigger: statsRef.current,
          start: 'top 80%',
          toggleActions: 'play none none none',
        },
      });

      // Stat numbers stagger in
      gsap.from('.stat-item', {
        y: 40,
        opacity: 0,
        duration: 0.8,
        ease: 'power3.out',
        stagger: 0.15,
        scrollTrigger: {
          trigger: statsRef.current,
          start: 'top 75%',
          toggleActions: 'play none none none',
        },
      });
    }, statsRef);

    return () => ctx.revert();
  }, []);

  // ── What to Expect: staggered card cascade ──
  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced || !expectRef.current) return;

    const ctx = gsap.context(() => {
      gsap.from('.expect-card', {
        y: 60,
        opacity: 0,
        scale: 0.95,
        duration: 0.7,
        ease: 'back.out(1.4)',
        stagger: {
          each: 0.08,
          from: 'start',
        },
        scrollTrigger: {
          trigger: expectRef.current,
          start: 'top 80%',
          toggleActions: 'play none none none',
        },
      });
    }, expectRef);

    return () => ctx.revert();
  }, []);

  // ── Highlights: slide in from sides ──
  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced || !highlightsRef.current) return;

    const ctx = gsap.context(() => {
      gsap.from('.highlight-card', {
        y: 50,
        opacity: 0,
        duration: 0.8,
        ease: 'power3.out',
        stagger: 0.12,
        scrollTrigger: {
          trigger: highlightsRef.current,
          start: 'top 80%',
          toggleActions: 'play none none none',
        },
      });
    }, highlightsRef);

    return () => ctx.revert();
  }, []);

  // ── How It Works: sequential timeline ──
  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced || !howRef.current) return;

    const ctx = gsap.context(() => {
      const tl = gsap.timeline({
        scrollTrigger: {
          trigger: howRef.current,
          start: 'top 75%',
          toggleActions: 'play none none none',
        },
      });

      tl.from('.how-step', {
        y: 40,
        opacity: 0,
        duration: 0.6,
        ease: 'power3.out',
        stagger: 0.2,
      });

      // Connector lines scale in after cards appear
      tl.from('.how-connector', {
        scaleX: 0,
        transformOrigin: 'left center',
        duration: 0.5,
        ease: 'power2.out',
        stagger: 0.15,
      }, '-=0.4');
    }, howRef);

    return () => ctx.revert();
  }, []);

  // ── Final CTA: dramatic entrance ──
  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced || !ctaRef.current) return;

    const ctx = gsap.context(() => {
      const tl = gsap.timeline({
        scrollTrigger: {
          trigger: ctaRef.current,
          start: 'top 85%',
          toggleActions: 'play none none none',
        },
      });

      tl.from('.cta-glow', {
        scale: 0.5,
        opacity: 0,
        duration: 1.2,
        ease: 'power2.out',
      });

      tl.from('.cta-title', {
        y: 60,
        opacity: 0,
        duration: 0.8,
        ease: 'power3.out',
      }, '-=0.8');

      tl.from('.cta-desc', {
        y: 30,
        opacity: 0,
        duration: 0.6,
        ease: 'power2.out',
      }, '-=0.4');

      tl.from('.cta-buttons', {
        y: 20,
        opacity: 0,
        duration: 0.5,
        ease: 'power2.out',
      }, '-=0.2');
    }, ctaRef);

    return () => ctx.revert();
  }, []);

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
          HERO — Full-viewport cinematic landing w/ parallax
      ═══════════════════════════════════════════════ */}
      <div ref={heroRef} className="preserve-overlay relative mb-0 overflow-hidden" style={{ height: 'calc(100vh - 73px)', marginLeft: 'calc(-50vw + 50%)', marginRight: 'calc(-50vw + 50%)', marginTop: '-3rem', width: '100vw' }}>
        {/* Parallax background — GSAP drives yPercent on scroll */}
        <div ref={heroBgRef} className="hero-bg absolute inset-0 bg-cover bg-center bg-no-repeat will-change-transform" style={{ backgroundImage: `url('/tournoi.png')`, top: '-15%', height: '130%' }} />
        <div className="absolute inset-0 bg-black/60" />
        <div className="absolute inset-0 bg-gradient-to-b from-black/80 via-transparent to-black" />

        {/* Animated light streaks — GSAP drifts them on scroll */}
        <div className="absolute inset-0 overflow-hidden pointer-events-none">
          <div className="light-streak absolute top-1/4 -left-20 w-96 h-px bg-gradient-to-r from-transparent via-yellow-500/30 to-transparent rotate-12 animate-pulse" />
          <div className="light-streak absolute top-1/3 -right-20 w-80 h-px bg-gradient-to-r from-transparent via-yellow-500/20 to-transparent -rotate-12 animate-pulse" style={{ animationDelay: '1s' }} />
          <div className="light-streak absolute bottom-1/3 left-1/4 w-64 h-px bg-gradient-to-r from-transparent via-white/10 to-transparent rotate-45 animate-pulse" style={{ animationDelay: '2s' }} />
        </div>

        <div ref={heroContentRef} className="relative h-full flex flex-col items-center justify-center text-center px-6 will-change-transform">

          {/* Main title — spring-eased entrance */}
          <motion.h1
            initial={{ opacity: 0, y: 40, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            transition={{ duration: 0.8, ease: [0.16, 1, 0.3, 1] }}
            className="text-white"
          >
            <span className="block text-xl md:text-3xl font-bold uppercase tracking-[0.3em] text-zinc-300">{t('home.hero.title1')}</span>
            <span className="block text-6xl md:text-9xl font-black uppercase tracking-tighter italic mt-2 leading-none">
              {t('home.hero.title2')} <span className="text-yellow-500">2026</span>
            </span>
          </motion.h1>

          {/* Subtitle */}
          <motion.p
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.3, duration: 0.6, ease: [0.16, 1, 0.3, 1] }}
            className="mt-6 text-zinc-400 text-base md:text-lg font-medium max-w-xl"
          >
            {t('home.hero.subtitle')}
          </motion.p>

          {/* Event details pills */}
          <motion.div
            initial={{ opacity: 0, y: 15 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.45, duration: 0.6, ease: [0.16, 1, 0.3, 1] }}
            className="flex flex-wrap items-center justify-center gap-3 mt-8"
          >
            <div className="flex items-center gap-2 px-4 py-2 bg-zinc-900/60 backdrop-blur-md border border-zinc-700/50 rounded-full">
              <Calendar className="w-3.5 h-3.5 text-yellow-500" />
              <span className="text-xs font-bold text-zinc-300 uppercase tracking-wider">{t('home.hero.date')}</span>
            </div>
            <div className="flex items-center gap-2 px-4 py-2 bg-zinc-900/60 backdrop-blur-md border border-zinc-700/50 rounded-full">
              <MapPin className="w-3.5 h-3.5 text-yellow-500" />
              <span className="text-xs font-bold text-zinc-300 uppercase tracking-wider">Montréal, QC</span>
            </div>
            <div className="flex items-center gap-2 px-4 py-2 bg-zinc-900/60 backdrop-blur-md border border-zinc-700/50 rounded-full">
              <Users className="w-3.5 h-3.5 text-yellow-500" />
              <span className="text-xs font-bold text-zinc-300 uppercase tracking-wider">7v7 • Flag Football</span>
            </div>
          </motion.div>

          {/* CTA buttons */}
          <motion.div
            initial={{ opacity: 0, y: 25 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.6, duration: 0.6, ease: [0.16, 1, 0.3, 1] }}
            className="flex flex-col sm:flex-row gap-4 mt-10"
          >
            <button
              onClick={() => onRegister()}
              className="group relative px-10 py-4 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-2xl hover:bg-yellow-400 transition-all shadow-[0_0_60px_rgba(234,179,8,0.25)] hover:shadow-[0_0_80px_rgba(234,179,8,0.4)] hover:scale-[1.02] active:scale-[0.98]"
            >
              <span className="relative z-10 flex items-center gap-2">
                {t('home.hero.register')}
                <ArrowRight className="w-4 h-4 group-hover:translate-x-1 transition-transform" />
              </span>
            </button>
            <button
              onClick={() => onNavigate('signup')}
              className="px-10 py-4 border-2 border-zinc-600 text-white font-black uppercase tracking-widest rounded-2xl hover:border-yellow-500/50 hover:bg-yellow-500/5 transition-all backdrop-blur-sm active:scale-[0.98]"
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
        {publishedEvents.length > 0 && (
          <section className="space-y-8">
            <motion.div
              initial={{ opacity: 0, x: -30 }}
              whileInView={{ opacity: 1, x: 0 }}
              viewport={{ once: true }}
              transition={{ duration: 0.6, ease: [0.16, 1, 0.3, 1] }}
              className="flex items-end justify-between"
            >
              <div>
                <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-2">{t('home.events.upcoming')}</p>
                <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase">{t('home.events')}</h2>
              </div>
            </motion.div>
            <div className={cn("grid gap-8", publishedEvents.length === 1 ? "grid-cols-1" : "grid-cols-1 md:grid-cols-2")}>
              {publishedEvents.map((event: TournamentEvent, idx: number) => {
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
                    initial={{ opacity: 0, x: idx % 2 === 0 ? -50 : 50, scale: 0.95 }}
                    whileInView={{ opacity: 1, x: 0, scale: 1 }}
                    viewport={{ once: true }}
                    transition={{ duration: 0.7, ease: [0.16, 1, 0.3, 1], delay: idx * 0.15 }}
                    className={cn(
                      "preserve-overlay relative rounded-3xl overflow-hidden group cursor-pointer",
                      publishedEvents.length === 1 ? "aspect-[21/9]" : "aspect-[4/3]"
                    )}
                    onClick={() => onNavigate('register', event.id)}
                  >
                    <img src={bannerSrc} alt={event.name} className="absolute inset-0 w-full h-full object-cover transition-transform duration-700 group-hover:scale-105" />
                    <div className="absolute inset-0 bg-gradient-to-t from-black via-black/60 to-black/10" />

                    <div className="relative h-full flex flex-col justify-between p-6 md:p-8">
                      {/* Top — badges */}
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2 flex-wrap">
                          <span className="inline-flex items-center gap-1.5 bg-yellow-500 text-zinc-950 text-[10px] font-black uppercase tracking-widest px-3 py-1.5 rounded-full shadow-lg">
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

                        <button className="inline-flex items-center gap-2 px-8 py-3.5 bg-yellow-500 text-black font-black uppercase tracking-widest text-xs rounded-xl hover:bg-yellow-400 transition-all shadow-[0_0_40px_rgba(234,179,8,0.2)] group/btn active:scale-[0.97]">
                          {t('home.hero.details_btn')}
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
            SECTION 2 — What to Expect (GSAP staggered cascade)
        ═══════════════════════════════════════════════ */}
        <section ref={expectRef} className="space-y-10">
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
              <div
                key={i}
                className={cn("expect-card group relative rounded-2xl border overflow-hidden transition-all duration-300 hover:scale-[1.02]", feature.border)}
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
              </div>
            ))}
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 3 — By the Numbers / Stats (GSAP stagger + animated counters)
        ═══════════════════════════════════════════════ */}
        <section
          ref={statsRef}
          className="stats-section relative overflow-hidden rounded-3xl bg-zinc-900 border border-zinc-800 p-10 md:p-14"
        >
          {/* Diagonal stripe pattern background */}
          <div className="stats-stripe-bg absolute inset-0 bg-[repeating-linear-gradient(45deg,transparent,transparent_40px,rgba(246,216,6,0.03)_40px,rgba(246,216,6,0.03)_41px)]" />
          <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/5 via-transparent to-transparent" />

          <div className="relative">
            <div className="w-12 h-0.5 bg-yellow-500 mb-6" />
            <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-2">{t('home.stats.label')}</p>
            <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase mb-10">{t('home.stats.title')}</h2>

            <div className="grid grid-cols-2 md:grid-cols-4 gap-8">
              {[
                { value: 200, suffix: '+', label: t('home.stats.athletes'), color: 'text-yellow-500' },
                { value: 30, suffix: '+', label: t('home.stats.teams'), color: 'text-cyan-400' },
                { value: 5, suffix: '+', label: t('home.stats.events'), color: 'text-green-400' },
                { value: 3, suffix: '', label: t('home.stats.cities'), color: 'text-pink-400' },
              ].map((stat, i) => (
                <div key={stat.label} className={cn("stat-item text-center space-y-2", i > 0 && "md:border-l md:border-zinc-800")}>
                  <p className={cn("text-5xl md:text-7xl font-black tracking-tight stat-number", stat.color)}>
                    <AnimatedNumber target={stat.value} suffix={stat.suffix} />
                  </p>
                  <p className="text-[10px] font-bold text-zinc-500 uppercase tracking-[0.3em]">{stat.label}</p>
                </div>
              ))}
            </div>
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 4 — Platform Highlights (GSAP slide-in)
        ═══════════════════════════════════════════════ */}
        <section
          ref={highlightsRef}
          className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6"
        >
          {[
            { icon: Target, title: t('home.highlights.competition.title'), desc: t('home.highlights.competition.desc'), color: 'text-yellow-500', bg: 'bg-yellow-500/5 border-yellow-500/20' },
            { icon: Medal, title: t('home.highlights.scouting.title'), desc: t('home.highlights.scouting.desc'), color: 'text-cyan-400', bg: 'bg-cyan-500/5 border-cyan-500/20' },
            { icon: Play, title: t('home.highlights.coverage.title'), desc: t('home.highlights.coverage.desc'), color: 'text-red-400', bg: 'bg-red-500/5 border-red-500/20' },
            { icon: Sparkles, title: t('home.highlights.showcase.title'), desc: t('home.highlights.showcase.desc'), color: 'text-purple-400', bg: 'bg-purple-500/5 border-purple-500/20' },
          ].map((feature, i) => (
            <div
              key={feature.title}
              className={`highlight-card ${feature.bg} border rounded-3xl p-6 space-y-4 hover:scale-[1.02] transition-all group`}
            >
              <div className="w-12 h-12 rounded-2xl bg-zinc-900 flex items-center justify-center">
                <feature.icon className={`w-6 h-6 ${feature.color}`} />
              </div>
              <h3 className="text-lg font-black text-white uppercase tracking-tight">{feature.title}</h3>
              <p className="text-sm text-zinc-500 leading-relaxed">{feature.desc}</p>
            </div>
          ))}
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 5 — How It Works (GSAP timeline + connectors)
        ═══════════════════════════════════════════════ */}
        <section ref={howRef} className="space-y-10">
          <div className="text-center">
            <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-3">{t('home.how.label')}</p>
            <h2 className="text-4xl md:text-5xl font-black text-white tracking-tighter italic uppercase">{t('home.how.title')}</h2>
          </div>

          <div className="relative max-w-4xl mx-auto">
            {/* Desktop connector lines */}
            <div className="hidden md:block absolute top-1/2 left-0 right-0 -translate-y-1/2 px-8">
              <div className="how-connector h-px bg-gradient-to-r from-yellow-500/40 via-cyan-500/40 to-green-500/40 mx-auto" style={{ width: '80%' }} />
            </div>

            <div className="grid grid-cols-1 md:grid-cols-3 gap-6 relative">
              {[
                { step: '01', title: t('home.how.step1_title'), desc: t('home.how.step1_desc'), accent: 'text-yellow-500', border: 'border-yellow-500/20', glow: 'shadow-yellow-500/5' },
                { step: '02', title: t('home.how.step2_title'), desc: t('home.how.step2_desc'), accent: 'text-cyan-400', border: 'border-cyan-500/20', glow: 'shadow-cyan-500/5' },
                { step: '03', title: t('home.how.step3_title'), desc: t('home.how.step3_desc'), accent: 'text-green-400', border: 'border-green-500/20', glow: 'shadow-green-500/5' },
              ].map((item, i) => (
                <div
                  key={i}
                  className={cn("how-step relative bg-zinc-900/60 backdrop-blur-sm border rounded-2xl p-8 text-center space-y-4 shadow-2xl", item.border, item.glow)}
                >
                  {/* Watermark number */}
                  <span className={cn("absolute top-2 right-4 text-[80px] md:text-[100px] font-black italic opacity-[0.04] leading-none select-none pointer-events-none", item.accent)}>
                    {item.step}
                  </span>
                  <span className={cn("text-5xl font-black italic relative", item.accent, "opacity-20")}>{item.step}</span>
                  <h3 className="text-base font-black text-white uppercase tracking-wider">{item.title}</h3>
                  <p className="text-xs text-zinc-400 leading-relaxed">{item.desc}</p>
                </div>
              ))}
            </div>
          </div>
        </section>

        {/* ═══════════════════════════════════════════════
            SECTION 6 — Final CTA (GSAP timeline entrance)
        ═══════════════════════════════════════════════ */}
        <section
          ref={ctaRef}
          className="relative overflow-hidden rounded-3xl p-12 md:p-20 text-center"
        >
          <div className="cta-glow absolute inset-0 bg-gradient-to-br from-yellow-500/10 via-zinc-900 to-zinc-900 border border-yellow-500/10 rounded-3xl" />
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(246,216,6,0.08),_transparent_60%)]" />

          {/* Decorative diagonal accent lines */}
          <div className="absolute inset-0 overflow-hidden pointer-events-none">
            <div className="absolute top-1/4 -left-20 w-[400px] h-px bg-gradient-to-r from-transparent via-yellow-500/10 to-transparent rotate-[20deg]" />
            <div className="absolute bottom-1/3 -right-20 w-[300px] h-px bg-gradient-to-r from-transparent via-yellow-500/5 to-transparent -rotate-[15deg]" />
          </div>

          <div className="relative space-y-6">
            <h2 className="cta-title text-4xl md:text-6xl font-black text-white tracking-tighter italic uppercase">
              {t('home.cta.title')}
            </h2>
            <p className="cta-desc text-zinc-400 text-base md:text-lg max-w-lg mx-auto">
              {t('home.cta.desc')}
            </p>
            <div className="cta-buttons flex flex-col sm:flex-row gap-4 justify-center mt-8">
              <button
                onClick={() => onRegister()}
                className="px-10 py-4 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-2xl hover:bg-yellow-400 transition-all shadow-[0_0_60px_rgba(234,179,8,0.2)] hover:shadow-[0_0_80px_rgba(234,179,8,0.35)] hover:scale-[1.02] active:scale-[0.98]"
              >
                {t('home.cta.register')}
              </button>
              <button
                onClick={() => onNavigate('signup')}
                className="px-10 py-4 border-2 border-zinc-700 text-white font-black uppercase tracking-widest rounded-2xl hover:border-yellow-500/50 transition-all active:scale-[0.98]"
              >
                {t('home.cta.events')}
              </button>
            </div>
          </div>
        </section>
      </div>
    </div>
  );
}
