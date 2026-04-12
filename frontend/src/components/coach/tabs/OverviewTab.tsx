import type { Team, Player, EventRegistration } from '../../../types';
import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import { cn } from '../../../lib/utils';
import {
  Users, UserPlus, CalendarCheck, ClipboardCheck, Shield,
  Copy, Check, Grid3X3, Edit3, MapPin, Tag, ArrowRight
} from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { useLanguage } from '../../../lib/LanguageContext';

/* ─── Action item type ─── */
interface ActionItem {
  key: string;
  icon: React.ElementType;
  title: string;
  detail: string;
  done: boolean;
  tab: string;
}

export default function OverviewTab({ team, pendingJoins, onNavigate }: { team: Team; pendingJoins: { id: number }[]; onNavigate: (tab: string) => void }) {
  if (!team) return null;

  const { token } = useAuth();
  const { t } = useLanguage();
  const auth = { Authorization: `Bearer ${token}` };

  const rosterPlayers = team.roster || [];
  const rosterCount = rosterPlayers.length;

  const [myRegistrations, setMyRegistrations] = useState<EventRegistration[]>([]);
  const [divisionCount, setDivisionCount] = useState(0);
  const [divisionInviteCode, setDivisionInviteCode] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    if (!token) return;
    fetch(`${API}/events/my-registrations`, { headers: auth })
      .then(r => r.ok ? r.json() : [])
      .then(setMyRegistrations)
      .catch((err) => { console.warn('Failed to load registrations:', err.message); });
    fetch(`${API}/teams/${team.id}/divisions`, { headers: auth })
      .then(r => r.ok ? r.json() : [])
      .then((divs: { id: number; playerInviteCode?: string }[]) => {
        setDivisionCount(divs.length);
        // Use the first division's player invite code
        const firstCode = divs.find(d => d.playerInviteCode)?.playerInviteCode || null;
        setDivisionInviteCode(firstCode);
      })
      .catch((err) => { console.warn('Failed to load divisions:', err.message); });
  }, [token, team.id]);

  // Derive team profile completeness
  const hasLogo = !!(team.logo || team.logoUrl);
  const hasBio = !!(team.bio && team.bio.trim().length > 0);
  const hasCity = !!(team.city && team.city.trim().length > 0);
  const profileComplete = hasLogo && hasBio && hasCity;

  // Action checklist items
  const actions: ActionItem[] = [
    {
      key: 'invite',
      icon: UserPlus,
      title: t('coach.overview.invite_players'),
      detail: rosterCount > 0
        ? `${rosterCount} ${t('coach.overview.invite_players_done')}`
        : t('coach.overview.invite_players_detail'),
      done: rosterCount > 0,
      tab: 'divisions',
    },
    {
      key: 'events',
      icon: CalendarCheck,
      title: t('coach.overview.register_events'),
      detail: myRegistrations.length > 0
        ? `${myRegistrations.length} ${t('coach.overview.register_events_done')}`
        : t('coach.overview.register_events_detail'),
      done: myRegistrations.length > 0,
      tab: 'events',
    },
    {
      key: 'requests',
      icon: ClipboardCheck,
      title: t('coach.overview.review_requests'),
      detail: pendingJoins.length > 0
        ? `${pendingJoins.length} ${t('coach.overview.review_requests_detail')}`
        : t('coach.overview.review_requests_done'),
      done: pendingJoins.length === 0,
      tab: 'requests',
    },
    {
      key: 'profile',
      icon: Edit3,
      title: t('coach.overview.complete_profile'),
      detail: profileComplete
        ? t('coach.overview.complete_profile_done')
        : t('coach.overview.complete_profile_detail'),
      done: profileComplete,
      tab: 'team',
    },
    {
      key: 'divisions',
      icon: Grid3X3,
      title: t('coach.overview.setup_divisions'),
      detail: divisionCount > 0
        ? `${divisionCount} ${t('coach.overview.setup_divisions_done')}`
        : t('coach.overview.setup_divisions_detail'),
      done: divisionCount > 0,
      tab: 'divisions',
    },
  ];

  const completedCount = actions.filter(a => a.done).length;
  const progressPct = Math.round((completedCount / actions.length) * 100);

  const activeInviteCode = divisionInviteCode || team.inviteCode;
  const copyInviteCode = () => {
    if (!activeInviteCode) return;
    navigator.clipboard.writeText(activeInviteCode);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const location = [team.city, team.provinceState].filter(Boolean).join(', ');

  return (
    <div className="space-y-6">

      {/* ── Action Checklist Hero ── */}
      <motion.div
        data-tour="coach-action-checklist"
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] }}
        className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 md:p-6"
      >
        {/* Header */}
        <div className="flex items-center justify-between mb-4">
          <div>
            <h3 className="text-sm md:text-base font-black text-white uppercase italic tracking-tighter">
              {t('coach.overview.action_checklist')}
            </h3>
            <p className="text-[10px] md:text-xs text-zinc-500 mt-0.5">
              {t('coach.overview.action_checklist_desc')}
            </p>
          </div>
          <div className="text-right">
            <span className="text-lg md:text-xl font-black text-yellow-500">{completedCount}/{actions.length}</span>
          </div>
        </div>

        {/* Progress bar */}
        <div className="h-1.5 bg-zinc-800 rounded-full overflow-hidden mb-5">
          <motion.div
            initial={{ width: 0 }}
            animate={{ width: `${progressPct}%` }}
            transition={{ duration: 0.8, delay: 0.3, ease: [0.25, 0.46, 0.45, 0.94] }}
            className="h-full rounded-full bg-yellow-500"
          />
        </div>

        {/* Checklist items */}
        <div className="space-y-2">
          {actions.map((action, i) => (
            <motion.button
              key={action.key}
              initial={{ opacity: 0, x: -12 }}
              animate={{ opacity: 1, x: 0 }}
              transition={{ delay: 0.15 + i * 0.06, duration: 0.3 }}
              onClick={() => onNavigate(action.tab)}
              className={cn(
                "w-full flex items-center gap-3 px-4 py-3 rounded-xl border transition-all text-left group",
                action.done
                  ? "border-yellow-500/20 bg-yellow-500/5"
                  : "border-zinc-800/60 bg-zinc-800/20 hover:border-zinc-700 hover:bg-zinc-800/40"
              )}
            >
              {/* Check circle */}
              <div className={cn(
                "w-8 h-8 rounded-xl flex items-center justify-center shrink-0 transition-colors",
                action.done
                  ? "bg-yellow-500/15 border border-yellow-500/30"
                  : "bg-zinc-800/60 border border-zinc-700/50"
              )}>
                {action.done ? (
                  <Check className="w-4 h-4 text-yellow-500" />
                ) : (
                  <action.icon className="w-4 h-4 text-zinc-500" />
                )}
              </div>

              {/* Text */}
              <div className="min-w-0 flex-1">
                <p className={cn(
                  "text-xs font-bold",
                  action.done ? "text-yellow-500/80" : "text-white"
                )}>
                  {action.title}
                </p>
                <p className="text-[10px] text-zinc-600 mt-0.5">{action.detail}</p>
              </div>

              {/* Arrow for incomplete items */}
              {!action.done && (
                <ArrowRight className="w-3.5 h-3.5 text-zinc-700 group-hover:text-zinc-400 transition-colors shrink-0" />
              )}
            </motion.button>
          ))}
        </div>
      </motion.div>

      {/* ── Quick Stats — simple inline text (NOT pills) ── */}
      <motion.div
        data-tour="coach-stats"
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.3, duration: 0.35 }}
        className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl px-5 py-4"
      >
        <p className="text-[9px] font-black text-zinc-600 uppercase tracking-[0.2em] mb-3">
          {t('coach.overview.quick_stats_title')}
        </p>
        <div className="flex flex-wrap items-baseline gap-x-6 gap-y-2">
          <span className="text-sm text-zinc-400">
            <span className="text-xl font-black text-white mr-1">{rosterCount}</span>
            {t('coach.overview.roster_count')}
          </span>
          <span className="text-sm text-zinc-400">
            <span className={cn("text-xl font-black mr-1", pendingJoins.length > 0 ? "text-yellow-500" : "text-white")}>{pendingJoins.length}</span>
            {t('coach.overview.pending_count')}
          </span>
          <span className="text-sm text-zinc-400">
            <span className="text-xl font-black text-white mr-1">{myRegistrations.length}</span>
            {t('coach.overview.events_count')}
          </span>
        </div>
      </motion.div>

      {/* ── Team Identity Card ── */}
      <motion.div
        data-tour="coach-teaminfo"
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.4, duration: 0.35 }}
        className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5"
      >
        <div className="flex items-center gap-2 mb-4">
          <Shield className="w-4 h-4 text-yellow-500" />
          <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">
            {t('coach.overview.team_identity')}
          </h4>
        </div>

        <div className="flex flex-col sm:flex-row gap-4">
          {/* Logo + Name */}
          <div className="flex items-center gap-3 flex-1 min-w-0">
            <div className="w-12 h-12 rounded-xl bg-zinc-800 border border-zinc-700/50 flex items-center justify-center shrink-0 overflow-hidden">
              {(team.logo || team.logoUrl) ? (
                <img src={team.logo || team.logoUrl} alt={team.name} className="w-full h-full object-cover rounded-xl" />
              ) : (
                <Shield className="w-6 h-6 text-zinc-600" />
              )}
            </div>
            <div className="min-w-0">
              <p className="text-base font-black text-white uppercase italic tracking-tighter truncate">{team.name}</p>
              <div className="flex flex-wrap items-center gap-x-3 gap-y-1 mt-1">
                {team.teamTag && (
                  <span className="text-[10px] text-zinc-500 flex items-center gap-1">
                    <Tag className="w-3 h-3" />
                    <span className="font-mono text-yellow-500 font-bold">{team.teamTag}</span>
                  </span>
                )}
                {team.division && (
                  <span className="text-[10px] text-zinc-500 flex items-center gap-1">
                    <Grid3X3 className="w-3 h-3" />
                    {team.division}
                  </span>
                )}
                {location && (
                  <span className="text-[10px] text-zinc-500 flex items-center gap-1">
                    <MapPin className="w-3 h-3" />
                    {location}
                  </span>
                )}
              </div>
            </div>
          </div>

          {/* Invite code section */}
          <div className="sm:border-l sm:border-zinc-800/60 sm:pl-4 flex flex-col justify-center">
            <p className="text-[9px] text-zinc-600 uppercase font-bold tracking-widest mb-1.5">
              {t('coach.overview.invite_code_label')}
            </p>
            {activeInviteCode ? (
              <button
                onClick={copyInviteCode}
                className="flex items-center gap-2 px-3 py-2 bg-zinc-800/60 border border-zinc-700/50 rounded-lg hover:border-yellow-500/30 hover:bg-yellow-500/5 transition-all group"
              >
                <span className="font-mono text-sm font-black text-yellow-500 tracking-wider">{activeInviteCode}</span>
                {copied ? (
                  <Check className="w-3.5 h-3.5 text-green-400" />
                ) : (
                  <Copy className="w-3.5 h-3.5 text-zinc-500 group-hover:text-yellow-500 transition-colors" />
                )}
              </button>
            ) : (
              <p className="text-[10px] text-zinc-600 italic">
                {t('coach.overview.no_invite_code')}
              </p>
            )}
          </div>
        </div>
      </motion.div>
    </div>
  );
}
