import type { Team } from '../../../types';
import React, { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { cn } from '../../../lib/utils';
import {
  Users, UserPlus, CalendarCheck, ClipboardCheck, Shield,
  Copy, Check, ChevronDown, MapPin, Tag, ArrowRight, Sparkles,
  AlertCircle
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
          2. SECONDARY ACTION CARDS
      ═══════════════════════════════════════════════════ */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        {/* Register for Events */}
        <motion.button
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.15, duration: 0.35 }}
          whileTap={{ scale: 0.98 }}
          onClick={() => onNavigate('events')}
          className="group relative overflow-hidden rounded-xl bg-zinc-900/50 backdrop-blur-sm border border-zinc-800/50 hover:border-zinc-700 transition-all p-4 text-left"
        >
          <div className="pointer-events-none absolute -top-10 -right-10 h-20 w-20 rounded-full bg-blue-500/5 blur-xl group-hover:bg-blue-500/10 transition-colors" />
          <div className="relative z-10 flex items-start gap-3">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-blue-500/10 border border-blue-500/20">
              <CalendarCheck className="w-4 h-4 text-blue-400" />
            </div>
            <div className="min-w-0 flex-1">
              <div className="flex items-center justify-between">
                <p className="text-xs font-bold text-white">{t('coach.overview.register_events_cta')}</p>
                <ArrowRight className="w-3.5 h-3.5 text-zinc-600 group-hover:text-zinc-400 transition-colors shrink-0" />
              </div>
              <p className="text-[10px] text-zinc-500 mt-0.5">{t('coach.overview.register_events_subtitle')}</p>
              {myRegistrations.length > 0 && (
                <p className="text-[10px] text-blue-400/80 font-bold mt-1.5">
                  {myRegistrations.length} {t('coach.overview.register_events_done')}
                </p>
              )}
            </div>
          </div>
        </motion.button>

        {/* Pending Requests — only shows if there are pending joins */}
        {pendingJoins.length > 0 && (
          <motion.button
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.2, duration: 0.35 }}
            whileTap={{ scale: 0.98 }}
            onClick={() => onNavigate('requests')}
            className="group relative overflow-hidden rounded-xl bg-zinc-900/50 backdrop-blur-sm border border-yellow-500/20 hover:border-yellow-500/30 transition-all p-4 text-left"
          >
            <div className="pointer-events-none absolute -top-10 -right-10 h-20 w-20 rounded-full bg-yellow-500/5 blur-xl group-hover:bg-yellow-500/10 transition-colors" />
            <div className="relative z-10 flex items-start gap-3">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-yellow-500/10 border border-yellow-500/20">
                <ClipboardCheck className="w-4 h-4 text-yellow-500" />
              </div>
              <div className="min-w-0 flex-1">
                <div className="flex items-center justify-between">
                  <p className="text-xs font-bold text-white">{t('coach.overview.pending_requests_cta')}</p>
                  <ArrowRight className="w-3.5 h-3.5 text-zinc-600 group-hover:text-zinc-400 transition-colors shrink-0" />
                </div>
                <p className="text-[10px] text-zinc-500 mt-0.5">
                  <span className="text-yellow-500 font-bold">{pendingJoins.length}</span> {t('coach.overview.pending_requests_subtitle')}
                </p>
              </div>
            </div>
          </motion.button>
        )}

        {/* Complete Profile — only shows if incomplete */}
        {!profileComplete && (
          <motion.button
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.25, duration: 0.35 }}
            whileTap={{ scale: 0.98 }}
            onClick={() => onNavigate('team')}
            className="group relative overflow-hidden rounded-xl bg-zinc-900/50 backdrop-blur-sm border border-zinc-800/50 hover:border-zinc-700 transition-all p-4 text-left"
          >
            <div className="pointer-events-none absolute -top-10 -right-10 h-20 w-20 rounded-full bg-emerald-500/5 blur-xl group-hover:bg-emerald-500/10 transition-colors" />
            <div className="relative z-10 flex items-start gap-3">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-emerald-500/10 border border-emerald-500/20">
                <Shield className="w-4 h-4 text-emerald-400" />
              </div>
              <div className="min-w-0 flex-1">
                <div className="flex items-center justify-between">
                  <p className="text-xs font-bold text-white">{t('coach.overview.complete_profile_cta')}</p>
                  <ArrowRight className="w-3.5 h-3.5 text-zinc-600 group-hover:text-zinc-400 transition-colors shrink-0" />
                </div>
                <p className="text-[10px] text-zinc-500 mt-0.5">{t('coach.overview.complete_profile_subtitle')}</p>
              </div>
            </div>
          </motion.button>
        )}
      </div>

      {/* ═══════════════════════════════════════════════════
          3. TEAM IDENTITY — compact
      ═══════════════════════════════════════════════════ */}
      <motion.div
        data-tour="coach-teaminfo"
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.3, duration: 0.35 }}
        className="rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-4 md:p-5"
      >
        <p className="text-[9px] font-black text-zinc-600 uppercase tracking-[0.2em] mb-3">
          {t('coach.overview.your_team')}
        </p>

        <div className="flex items-center gap-3">
          {/* Team logo */}
          <div className="w-11 h-11 rounded-xl bg-zinc-800 border border-zinc-700/50 flex items-center justify-center shrink-0 overflow-hidden">
            {(team.logo || team.logoUrl) ? (
              <img src={team.logo || team.logoUrl} alt={team.name} className="w-full h-full object-cover rounded-xl" />
            ) : (
              <Shield className="w-5 h-5 text-zinc-600" />
            )}
          </div>

          {/* Name + meta */}
          <div className="min-w-0 flex-1">
            <p className="text-sm font-black text-white uppercase italic tracking-tight truncate">{team.name}</p>
            <div className="flex flex-wrap items-center gap-x-3 gap-y-0.5 mt-0.5">
              {team.teamTag && (
                <span className="text-[10px] text-zinc-500 flex items-center gap-1">
                  <Tag className="w-2.5 h-2.5" />
                  <span className="font-mono text-yellow-500 font-bold">{team.teamTag}</span>
                </span>
              )}
              {location && (
                <span className="text-[10px] text-zinc-500 flex items-center gap-1">
                  <MapPin className="w-2.5 h-2.5" />
                  {location}
                </span>
              )}
            </div>
          </div>

          {/* Quick stats */}
          <div className="flex items-center gap-4 shrink-0">
            <div className="text-right">
              <p className="text-lg font-black text-white leading-none">{rosterCount}</p>
              <p className="text-[9px] text-zinc-600 uppercase tracking-wider">{t('coach.overview.roster_count')}</p>
            </div>
            <div className="text-right">
              <p className="text-lg font-black text-white leading-none">{myRegistrations.length}</p>
              <p className="text-[9px] text-zinc-600 uppercase tracking-wider">{t('coach.overview.registered')}</p>
            </div>
          </div>
        </div>
      </motion.div>
    </div>
  );
}
