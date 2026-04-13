import type { Team } from '../../../types';
import React, { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { cn } from '../../../lib/utils';
import {
  Users, UserPlus, CalendarCheck, ClipboardCheck, Shield,
  Copy, Check, ChevronDown, MapPin, Tag, ArrowRight, Sparkles,
  AlertCircle, Settings, BarChart3, Activity, Clock
} from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { useLanguage } from '../../../lib/LanguageContext';

/* ─── Division shape from /teams/:id/divisions ─── */
interface DivisionInfo {
  id: number;
  name: string;
  nameFr?: string;
  playerInviteCode?: string;
  playerCodeUseCount?: number;
}

export default function OverviewTab({
  team,
  pendingJoins,
  onNavigate,
}: {
  team: Team;
  pendingJoins: { id: number }[];
  onNavigate: (tab: string) => void;
}) {
  if (!team) return null;

  const { token } = useAuth();
  const { t, language } = useLanguage();
  const auth = { Authorization: `Bearer ${token}` };

  const rosterPlayers = team.roster || [];
  const rosterCount = rosterPlayers.length;

  const [myRegistrations, setMyRegistrations] = useState<{ id: number }[]>([]);
  const [divisions, setDivisions] = useState<DivisionInfo[]>([]);
  const [selectedDivIdx, setSelectedDivIdx] = useState(0);
  const [copied, setCopied] = useState(false);
  const [dropdownOpen, setDropdownOpen] = useState(false);

  useEffect(() => {
    if (!token) return;
    fetch(`${API}/events/my-registrations`, { headers: auth })
      .then((r) => (r.ok ? r.json() : []))
      .then(setMyRegistrations)
      .catch((err) => {
        console.warn('Failed to load registrations:', err.message);
      });
    fetch(`${API}/teams/${team.id}/divisions`, { headers: auth })
      .then((r) => (r.ok ? r.json() : []))
      .then((divs: DivisionInfo[]) => {
        setDivisions(divs);
      })
      .catch((err) => {
        console.warn('Failed to load divisions:', err.message);
      });
  }, [token, team.id]);

  // Profile completeness
  const hasLogo = !!(team.logo || team.logoUrl);
  const hasBio = !!(team.bio && team.bio.trim().length > 0);
  const hasCity = !!(team.city && team.city.trim().length > 0);
  const profileComplete = hasLogo && hasBio && hasCity;

  // Active division
  const activeDivision = divisions[selectedDivIdx] || null;
  const activeCode = activeDivision?.playerInviteCode || null;

  const copyInviteCode = () => {
    if (!activeCode) return;
    navigator.clipboard.writeText(activeCode);
    setCopied(true);
    setTimeout(() => setCopied(false), 2200);
  };

  const divisionName = (d: DivisionInfo) =>
    language === 'fr' && d.nameFr ? d.nameFr : d.name;

  const location = [team.city, team.provinceState].filter(Boolean).join(', ');

  /* ════════════════════════════════════════════════════════
     RENDER
  ════════════════════════════════════════════════════════ */
  return (
    <div className="space-y-5">

      {/* ═══════════════════════════════════════════════════
          1. INVITE PLAYERS HERO
      ═══════════════════════════════════════════════════ */}
      <motion.div
        data-tour="coach-invite-hero"
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.5, ease: [0.25, 0.46, 0.45, 0.94] }}
        className="relative overflow-hidden rounded-2xl border border-yellow-500/20 bg-gradient-to-br from-yellow-500/10 via-zinc-900/80 to-zinc-900/90 backdrop-blur-xl"
      >
        {/* Decorative glow */}
        <div className="pointer-events-none absolute -top-24 -right-24 h-48 w-48 rounded-full bg-yellow-500/10 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-16 -left-16 h-32 w-32 rounded-full bg-yellow-500/5 blur-2xl" />

        <div className="relative z-10 p-5 md:p-7">
          {/* Header row */}
          <div className="flex items-start gap-3 mb-5">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-yellow-500/15 border border-yellow-500/25">
              <UserPlus className="h-5 w-5 text-yellow-500" />
            </div>
            <div className="min-w-0 flex-1">
              <h2 className="text-base md:text-lg font-black text-white uppercase italic tracking-tight leading-tight">
                {t('coach.overview.invite_hero_title')}
              </h2>
              <p className="text-[11px] md:text-xs text-zinc-400 mt-0.5 leading-relaxed">
                {t('coach.overview.invite_hero_subtitle')}
              </p>
            </div>
          </div>

          {/* Code display or empty state */}
          {divisions.length > 0 ? (
            <>
              {/* Division selector (only if multiple) */}
              {divisions.length > 1 && (
                <div className="relative mb-4">
                  <button
                    onClick={() => setDropdownOpen(!dropdownOpen)}
                    className="flex items-center gap-2 px-3 py-1.5 rounded-lg bg-zinc-800/60 border border-zinc-700/50 hover:border-zinc-600 transition-colors text-xs"
                  >
                    <span className="text-zinc-400">{t('coach.overview.select_division')}:</span>
                    <span className="font-bold text-white">{activeDivision ? divisionName(activeDivision) : '—'}</span>
                    <ChevronDown className={cn(
                      "w-3.5 h-3.5 text-zinc-500 transition-transform",
                      dropdownOpen && "rotate-180"
                    )} />
                  </button>

                  <AnimatePresence>
                    {dropdownOpen && (
                      <motion.div
                        initial={{ opacity: 0, y: -4 }}
                        animate={{ opacity: 1, y: 0 }}
                        exit={{ opacity: 0, y: -4 }}
                        transition={{ duration: 0.15 }}
                        className="absolute z-20 mt-1 left-0 w-56 rounded-xl bg-zinc-800 border border-zinc-700/60 shadow-xl shadow-black/40 py-1 overflow-hidden"
                      >
                        {divisions.map((d, i) => (
                          <button
                            key={d.id}
                            onClick={() => { setSelectedDivIdx(i); setDropdownOpen(false); }}
                            className={cn(
                              "w-full text-left px-4 py-2 text-xs transition-colors flex items-center justify-between",
                              i === selectedDivIdx
                                ? "bg-yellow-500/10 text-yellow-500 font-bold"
                                : "text-zinc-300 hover:bg-zinc-700/50"
                            )}
                          >
                            <span>{divisionName(d)}</span>
                            {d.playerInviteCode && (
                              <span className="font-mono text-[10px] text-zinc-500">{d.playerInviteCode}</span>
                            )}
                          </button>
                        ))}
                      </motion.div>
                    )}
                  </AnimatePresence>
                </div>
              )}

              {/* The invite code — BIG and prominent */}
              {activeCode ? (
                <motion.button
                  onClick={copyInviteCode}
                  whileTap={{ scale: 0.97 }}
                  className="group relative w-full rounded-xl bg-zinc-800/50 border border-zinc-700/40 hover:border-yellow-500/40 transition-all duration-200 p-4 md:p-5"
                >
                  {/* Copied overlay */}
                  <AnimatePresence>
                    {copied && (
                      <motion.div
                        initial={{ opacity: 0, scale: 0.9 }}
                        animate={{ opacity: 1, scale: 1 }}
                        exit={{ opacity: 0, scale: 0.9 }}
                        className="absolute inset-0 z-10 flex items-center justify-center rounded-xl bg-green-500/15 border border-green-500/30 backdrop-blur-sm"
                      >
                        <div className="flex items-center gap-2">
                          <Check className="w-5 h-5 text-green-400" />
                          <span className="text-sm font-bold text-green-400">{t('coach.overview.code_copied')}</span>
                        </div>
                      </motion.div>
                    )}
                  </AnimatePresence>

                  <div className="flex items-center justify-between gap-4">
                    <div className="min-w-0 flex-1">
                      <p className="font-mono text-2xl md:text-3xl font-black text-yellow-500 tracking-widest select-all">
                        {activeCode}
                      </p>
                      <p className="text-[10px] text-zinc-500 mt-1.5 flex items-center gap-1.5">
                        <Copy className="w-3 h-3" />
                        {t('coach.overview.tap_to_copy')}
                      </p>
                    </div>
                    <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-yellow-500/10 border border-yellow-500/20 group-hover:bg-yellow-500/20 transition-colors">
                      <Copy className="w-5 h-5 text-yellow-500" />
                    </div>
                  </div>
                </motion.button>
              ) : (
                <div className="rounded-xl bg-zinc-800/30 border border-zinc-700/30 p-4 text-center">
                  <p className="text-xs text-zinc-500 italic">
                    {t('coach.overview.no_invite_code')}
                  </p>
                </div>
              )}
            </>
          ) : (
            /* No divisions at all — CTA to set them up */
            <div className="text-center py-3">
              <div className="flex items-center justify-center gap-2 mb-3">
                <AlertCircle className="w-4 h-4 text-zinc-500" />
                <p className="text-xs text-zinc-500">{t('coach.overview.no_divisions_yet')}</p>
              </div>
              <motion.button
                whileTap={{ scale: 0.97 }}
                onClick={() => onNavigate('divisions')}
                className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-yellow-500 text-black text-xs font-black uppercase tracking-wide hover:bg-yellow-400 transition-colors"
              >
                <Sparkles className="w-3.5 h-3.5" />
                {t('coach.overview.setup_divisions_cta')}
              </motion.button>
            </div>
          )}
        </div>
      </motion.div>

      {/* ═══════════════════════════════════════════════════
          2. TEAM DASHBOARD STATS
      ═══════════════════════════════════════════════════ */}
      <div>
        <motion.p
          initial={{ opacity: 0, x: -10 }}
          animate={{ opacity: 1, x: 0 }}
          transition={{ delay: 0.12, duration: 0.3 }}
          className="text-[10px] font-black text-zinc-500 uppercase italic tracking-[0.2em] mb-3 pl-1"
        >
          {t('coach.overview.dashboard')}
        </motion.p>
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
          {[
            {
              label: t('coach.overview.roster_label'),
              value: rosterCount,
              icon: Users,
              accent: 'from-emerald-500/8 to-emerald-500/2',
              iconBg: 'bg-emerald-500/10 border-emerald-500/20',
              iconColor: 'text-emerald-400',
              valueColor: rosterCount > 0 ? 'text-emerald-400' : 'text-white',
            },
            {
              label: t('coach.overview.events_registered'),
              value: myRegistrations.length,
              icon: CalendarCheck,
              accent: 'from-blue-500/8 to-blue-500/2',
              iconBg: 'bg-blue-500/10 border-blue-500/20',
              iconColor: 'text-blue-400',
              valueColor: myRegistrations.length > 0 ? 'text-blue-400' : 'text-white',
            },
            {
              label: t('coach.overview.pending_label'),
              value: pendingJoins.length,
              icon: ClipboardCheck,
              accent: pendingJoins.length > 0 ? 'from-amber-500/12 to-amber-500/4' : 'from-zinc-500/8 to-zinc-500/2',
              iconBg: pendingJoins.length > 0 ? 'bg-amber-500/15 border-amber-500/25' : 'bg-zinc-800/60 border-zinc-700/40',
              iconColor: pendingJoins.length > 0 ? 'text-amber-400' : 'text-zinc-500',
              valueColor: pendingJoins.length > 0 ? 'text-amber-400' : 'text-white',
              pulse: pendingJoins.length > 0,
            },
            {
              label: t('coach.overview.divisions_label'),
              value: divisions.length,
              icon: BarChart3,
              accent: 'from-yellow-500/8 to-yellow-500/2',
              iconBg: 'bg-yellow-500/10 border-yellow-500/20',
              iconColor: 'text-yellow-500',
              valueColor: divisions.length > 0 ? 'text-yellow-500' : 'text-white',
            },
          ].map((stat, i) => (
            <motion.div
              key={stat.label}
              initial={{ opacity: 0, y: 16 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.15 + i * 0.06, duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] }}
              className={cn(
                "relative overflow-hidden rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-4",
                stat.pulse && "border-amber-500/30"
              )}
            >
              {/* Gradient glow */}
              <div className={cn("pointer-events-none absolute inset-0 bg-gradient-to-br opacity-60", stat.accent)} />
              {/* Pulse indicator for pending */}
              {stat.pulse && (
                <div className="absolute top-3 right-3">
                  <span className="relative flex h-2.5 w-2.5">
                    <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-amber-400 opacity-60" />
                    <span className="relative inline-flex h-2.5 w-2.5 rounded-full bg-amber-400" />
                  </span>
                </div>
              )}
              <div className="relative z-10">
                <div className={cn("flex h-8 w-8 items-center justify-center rounded-xl border mb-3", stat.iconBg)}>
                  <stat.icon className={cn("w-4 h-4", stat.iconColor)} />
                </div>
                <p className={cn("text-2xl md:text-3xl font-black leading-none tracking-tight", stat.valueColor)}>
                  {stat.value}
                </p>
                <p className="text-[10px] text-zinc-500 mt-1 uppercase tracking-wider font-semibold">
                  {stat.label}
                </p>
              </div>
            </motion.div>
          ))}
        </div>
      </div>

      {/* ═══════════════════════════════════════════════════
          3. QUICK ACTIONS
      ═══════════════════════════════════════════════════ */}
      <div>
        <motion.p
          initial={{ opacity: 0, x: -10 }}
          animate={{ opacity: 1, x: 0 }}
          transition={{ delay: 0.4, duration: 0.3 }}
          className="text-[10px] font-black text-zinc-500 uppercase italic tracking-[0.2em] mb-3 pl-1"
        >
          {t('coach.overview.quick_actions')}
        </motion.p>
        <div className="grid grid-cols-2 gap-3">
          {/* Register for Events */}
          <motion.button
            initial={{ opacity: 0, y: 14 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.44, duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] }}
            whileTap={{ scale: 0.97 }}
            whileHover={{ y: -2 }}
            onClick={() => onNavigate('events')}
            className="group relative overflow-hidden rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 hover:border-blue-500/30 transition-all duration-300 p-4 text-left"
          >
            <div className="pointer-events-none absolute -top-12 -right-12 h-24 w-24 rounded-full bg-blue-500/6 blur-2xl group-hover:bg-blue-500/12 transition-colors duration-500" />
            <div className="relative z-10">
              <div className="flex items-center justify-between mb-3">
                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-500/10 border border-blue-500/20 group-hover:bg-blue-500/20 transition-colors">
                  <CalendarCheck className="w-4 h-4 text-blue-400" />
                </div>
                <ArrowRight className="w-4 h-4 text-zinc-700 group-hover:text-blue-400 group-hover:translate-x-0.5 transition-all duration-300" />
              </div>
              <p className="text-xs font-bold text-white mb-0.5">{t('coach.overview.register_events_title')}</p>
              <p className="text-[10px] text-zinc-500 leading-relaxed">{t('coach.overview.register_events_desc')}</p>
              {myRegistrations.length > 0 && (
                <p className="text-[10px] text-blue-400 font-bold mt-2">
                  {myRegistrations.length} {t('coach.overview.register_events_done')}
                </p>
              )}
            </div>
          </motion.button>

          {/* Review Requests — only if pending */}
          {pendingJoins.length > 0 && (
            <motion.button
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.5, duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] }}
              whileTap={{ scale: 0.97 }}
              whileHover={{ y: -2 }}
              onClick={() => onNavigate('requests')}
              className="group relative overflow-hidden rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-amber-500/20 hover:border-amber-500/40 transition-all duration-300 p-4 text-left"
            >
              <div className="pointer-events-none absolute -top-12 -right-12 h-24 w-24 rounded-full bg-amber-500/8 blur-2xl group-hover:bg-amber-500/15 transition-colors duration-500" />
              <div className="relative z-10">
                <div className="flex items-center justify-between mb-3">
                  <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-500/15 border border-amber-500/25 group-hover:bg-amber-500/25 transition-colors">
                    <ClipboardCheck className="w-4 h-4 text-amber-400" />
                  </div>
                  <ArrowRight className="w-4 h-4 text-zinc-700 group-hover:text-amber-400 group-hover:translate-x-0.5 transition-all duration-300" />
                </div>
                <p className="text-xs font-bold text-white mb-0.5">{t('coach.overview.review_requests_title')}</p>
                <p className="text-[10px] text-zinc-500 leading-relaxed">
                  <span className="text-amber-400 font-bold">{pendingJoins.length}</span>{' '}
                  {t('coach.overview.review_requests_desc')}
                </p>
              </div>
            </motion.button>
          )}

          {/* Manage Roster */}
          <motion.button
            initial={{ opacity: 0, y: 14 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.56, duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] }}
            whileTap={{ scale: 0.97 }}
            whileHover={{ y: -2 }}
            onClick={() => onNavigate('roster')}
            className="group relative overflow-hidden rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 hover:border-emerald-500/30 transition-all duration-300 p-4 text-left"
          >
            <div className="pointer-events-none absolute -top-12 -right-12 h-24 w-24 rounded-full bg-emerald-500/6 blur-2xl group-hover:bg-emerald-500/12 transition-colors duration-500" />
            <div className="relative z-10">
              <div className="flex items-center justify-between mb-3">
                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-500/10 border border-emerald-500/20 group-hover:bg-emerald-500/20 transition-colors">
                  <Users className="w-4 h-4 text-emerald-400" />
                </div>
                <ArrowRight className="w-4 h-4 text-zinc-700 group-hover:text-emerald-400 group-hover:translate-x-0.5 transition-all duration-300" />
              </div>
              <p className="text-xs font-bold text-white mb-0.5">{t('coach.overview.manage_roster_title')}</p>
              <p className="text-[10px] text-zinc-500 leading-relaxed">{t('coach.overview.manage_roster_desc')}</p>
              {rosterCount > 0 && (
                <p className="text-[10px] text-emerald-400 font-bold mt-2">
                  {rosterCount} {t('coach.overview.players')}
                </p>
              )}
            </div>
          </motion.button>

          {/* Team Settings */}
          <motion.button
            initial={{ opacity: 0, y: 14 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.62, duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] }}
            whileTap={{ scale: 0.97 }}
            whileHover={{ y: -2 }}
            onClick={() => onNavigate('team')}
            className="group relative overflow-hidden rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 hover:border-zinc-600/50 transition-all duration-300 p-4 text-left"
          >
            <div className="pointer-events-none absolute -top-12 -right-12 h-24 w-24 rounded-full bg-zinc-500/5 blur-2xl group-hover:bg-zinc-500/10 transition-colors duration-500" />
            <div className="relative z-10">
              <div className="flex items-center justify-between mb-3">
                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-zinc-800/60 border border-zinc-700/40 group-hover:bg-zinc-700/60 transition-colors">
                  <Settings className="w-4 h-4 text-zinc-400" />
                </div>
                <ArrowRight className="w-4 h-4 text-zinc-700 group-hover:text-zinc-400 group-hover:translate-x-0.5 transition-all duration-300" />
              </div>
              <p className="text-xs font-bold text-white mb-0.5">{t('coach.overview.team_settings_title')}</p>
              <p className="text-[10px] text-zinc-500 leading-relaxed">{t('coach.overview.team_settings_desc')}</p>
              {!profileComplete && (
                <p className="text-[10px] text-yellow-500 font-bold mt-2">
                  {t('coach.overview.complete_profile_cta')}
                </p>
              )}
            </div>
          </motion.button>
        </div>
      </div>

      {/* ═══════════════════════════════════════════════════
          4. TEAM IDENTITY — Prominent
      ═══════════════════════════════════════════════════ */}
      <motion.div
        data-tour="coach-teaminfo"
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.7, duration: 0.45, ease: [0.25, 0.46, 0.45, 0.94] }}
        className="relative overflow-hidden rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50"
      >
        {/* Decorative gradient */}
        <div className="pointer-events-none absolute -top-20 -right-20 h-40 w-40 rounded-full bg-yellow-500/5 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-16 -left-16 h-32 w-32 rounded-full bg-zinc-600/5 blur-2xl" />

        <div className="relative z-10 p-5 md:p-6">
          <p className="text-[10px] font-black text-zinc-500 uppercase italic tracking-[0.2em] mb-4">
            {t('coach.overview.team_identity')}
          </p>

          <div className="flex items-start gap-4">
            {/* Team logo — larger */}
            <div className="w-16 h-16 md:w-20 md:h-20 rounded-2xl bg-zinc-800 border border-zinc-700/50 flex items-center justify-center shrink-0 overflow-hidden">
              {(team.logo || team.logoUrl) ? (
                <img src={team.logo || team.logoUrl} alt={team.name} className="w-full h-full object-cover" />
              ) : (
                <span className="text-2xl md:text-3xl font-black text-zinc-600 uppercase italic">
                  {team.name?.charAt(0) || 'T'}
                </span>
              )}
            </div>

            {/* Info */}
            <div className="min-w-0 flex-1">
              <h3 className="text-lg md:text-xl font-black text-white uppercase italic tracking-tighter leading-tight truncate">
                {team.name}
              </h3>

              {team.teamTag && (
                <p className="font-mono text-sm text-yellow-500 font-bold tracking-wide mt-0.5">
                  {team.teamTag}
                </p>
              )}

              <div className="flex flex-wrap items-center gap-x-4 gap-y-1 mt-2">
                {location && (
                  <span className="text-[11px] text-zinc-400 flex items-center gap-1.5">
                    <MapPin className="w-3 h-3 text-zinc-500" />
                    {location}
                  </span>
                )}
                {team.coachName && (
                  <span className="text-[11px] text-zinc-400 flex items-center gap-1.5">
                    <Shield className="w-3 h-3 text-zinc-500" />
                    {t('coach.overview.coach_label')}: {team.coachName}
                  </span>
                )}
              </div>

              {/* Division badges */}
              {divisions.length > 0 && (
                <div className="flex flex-wrap gap-2 mt-3">
                  {divisions.map((d) => (
                    <span
                      key={d.id}
                      className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-yellow-500/8 border border-yellow-500/15 text-[10px] font-bold text-yellow-500/90 uppercase tracking-wide"
                    >
                      <BarChart3 className="w-2.5 h-2.5" />
                      {divisionName(d)}
                    </span>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      </motion.div>

      {/* ═══════════════════════════════════════════════════
          5. RECENT ACTIVITY FEED
      ═══════════════════════════════════════════════════ */}
      <motion.div
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.82, duration: 0.45, ease: [0.25, 0.46, 0.45, 0.94] }}
        className="relative overflow-hidden rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-5 md:p-6"
      >
        <p className="text-[10px] font-black text-zinc-500 uppercase italic tracking-[0.2em] mb-4">
          {t('coach.overview.activity_title')}
        </p>

        {/* Build activity items from available data */}
        {(() => {
          const activities: { icon: typeof Users; text: string; accent: string; iconBg: string }[] = [];

          // Recent players on roster
          if (rosterPlayers.length > 0) {
            const recentPlayers = rosterPlayers.slice(-3).reverse();
            recentPlayers.forEach((p) => {
              activities.push({
                icon: UserPlus,
                text: `${p.firstName || ''} ${p.lastName || ''} ${t('coach.overview.activity_player_joined')}`.trim(),
                accent: 'text-emerald-400',
                iconBg: 'bg-emerald-500/10 border-emerald-500/20',
              });
            });
          }

          // Registered events
          if (myRegistrations.length > 0) {
            activities.push({
              icon: CalendarCheck,
              text: `${t('coach.overview.activity_event_registered')} ${myRegistrations.length} ${t('coach.overview.events_count').toLowerCase()}`,
              accent: 'text-blue-400',
              iconBg: 'bg-blue-500/10 border-blue-500/20',
            });
          }

          // Divisions created
          divisions.forEach((d) => {
            activities.push({
              icon: BarChart3,
              text: `${t('coach.overview.activity_division_created')} ${divisionName(d)}`,
              accent: 'text-yellow-500',
              iconBg: 'bg-yellow-500/10 border-yellow-500/20',
            });
          });

          if (activities.length === 0) {
            return (
              <div className="flex flex-col items-center justify-center py-6 text-center">
                <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-zinc-800/60 border border-zinc-700/30 mb-3">
                  <Activity className="w-5 h-5 text-zinc-600" />
                </div>
                <p className="text-xs text-zinc-600 italic">{t('coach.overview.activity_empty')}</p>
              </div>
            );
          }

          return (
            <div className="space-y-1">
              {activities.slice(0, 6).map((item, i) => (
                <motion.div
                  key={i}
                  initial={{ opacity: 0, x: -8 }}
                  animate={{ opacity: 1, x: 0 }}
                  transition={{ delay: 0.9 + i * 0.05, duration: 0.3 }}
                  className="flex items-center gap-3 py-2 px-1 rounded-lg hover:bg-zinc-800/20 transition-colors"
                >
                  <div className={cn("flex h-7 w-7 shrink-0 items-center justify-center rounded-lg border", item.iconBg)}>
                    <item.icon className={cn("w-3.5 h-3.5", item.accent)} />
                  </div>
                  <p className="text-[11px] text-zinc-300 flex-1 leading-snug">{item.text}</p>
                  <Clock className="w-3 h-3 text-zinc-700 shrink-0" />
                </motion.div>
              ))}
            </div>
          );
        })()}
      </motion.div>
    </div>
  );
}
