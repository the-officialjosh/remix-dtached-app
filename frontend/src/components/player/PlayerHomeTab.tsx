import React, { lazy, Suspense, useEffect, useState } from 'react';
import { motion } from 'motion/react';
import type { Player, Team, TeamJoinRequest, RegistrationView, PaymentTier } from '../../types';
import {
  Users, Calendar, CheckCircle, Camera, User,
  ClipboardCheck, FileCheck, Zap, ChevronRight,
} from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import type { ApiError } from '../../lib/api/client';
import { useToast } from '../../hooks/useToast';
import TierPreviewSection from './card3d/TierPreviewSection';
import ShareButton from './card3d/ShareButton';
import type { CardTier } from './card3d/tierConfig';

const PlayerCard3D = lazy(() =>
  import('./card3d/PlayerCard3D').then((m) => ({ default: m.PlayerCard3D })),
);

// ─── Props ────────────────────────────────────────────────────────────────────

export interface PlayerHomeTabProps {
  player: Player;
  teamRequests: TeamJoinRequest[];
  registrations: RegistrationView[];
  pricingTiers: PaymentTier[];
  teamDetails: Team | null;
  onNavigate: (tab: string) => void;
}

// ─── Glass card utility ───────────────────────────────────────────────────────

const glass = 'bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl';

// ─── Animated SVG progress ring ───────────────────────────────────────────────

function ProgressRing({ percent, size = 140, stroke = 8 }: { percent: number; size?: number; stroke?: number }) {
  const radius = (size - stroke) / 2;
  const circumference = 2 * Math.PI * radius;
  const filled = (percent / 100) * circumference;
  const gap = circumference - filled;

  return (
    <div className="relative" style={{ width: size, height: size }}>
      <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`} className="-rotate-90">
        <circle
          cx={size / 2} cy={size / 2} r={radius}
          fill="none" stroke="rgba(63,63,70,0.5)" strokeWidth={stroke}
        />
        <motion.circle
          cx={size / 2} cy={size / 2} r={radius}
          fill="none"
          stroke={percent >= 100 ? '#22c55e' : '#eab308'}
          strokeWidth={stroke}
          strokeLinecap="round"
          strokeDasharray={`${circumference}`}
          initial={{ strokeDashoffset: circumference }}
          animate={{ strokeDashoffset: gap }}
          transition={{ duration: 1.2, ease: [0.25, 0.46, 0.45, 0.94], delay: 0.3 }}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <motion.span
          className="text-3xl font-black text-white tabular-nums"
          initial={{ opacity: 0, scale: 0.5 }}
          animate={{ opacity: 1, scale: 1 }}
          transition={{ delay: 0.6, duration: 0.4, type: 'spring' }}
        >
          {percent}%
        </motion.span>
        <span className="text-[10px] font-bold uppercase tracking-widest text-zinc-500 mt-0.5">
          Complete
        </span>
      </div>
    </div>
  );
}

// ─── Checklist task ───────────────────────────────────────────────────────────

interface ChecklistTask {
  label: string;
  done: boolean;
  icon: LucideIcon;
  tab: string;
}

function ChecklistItem({ task, index, onNavigate }: { key?: React.Key; task: ChecklistTask; index: number; onNavigate: (tab: string) => void }) {
  return (
    <motion.button
      initial={{ opacity: 0, x: -16 }}
      animate={{ opacity: 1, x: 0 }}
      transition={{ delay: 0.4 + index * 0.08, duration: 0.35 }}
      onClick={() => onNavigate(task.tab)}
      className={cn(
        'flex items-center gap-3 w-full px-3 py-2.5 rounded-xl text-left transition-all group',
        task.done ? 'opacity-60' : 'hover:bg-zinc-800/40'
      )}
    >
      <div className={cn(
        'w-7 h-7 rounded-lg flex items-center justify-center shrink-0',
        task.done ? 'bg-emerald-500/15' : 'bg-yellow-500/10'
      )}>
        {task.done
          ? <CheckCircle className="w-4 h-4 text-emerald-400" />
          : <task.icon className="w-3.5 h-3.5 text-yellow-500" />
        }
      </div>
      <span className={cn(
        'text-sm font-semibold flex-1',
        task.done ? 'text-zinc-500 line-through' : 'text-zinc-200'
      )}>
        {task.label}
      </span>
      {task.done ? (
        <span className="text-[10px] font-bold uppercase tracking-wide text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded-full">
          Done
        </span>
      ) : (
        <ChevronRight className="w-4 h-4 text-yellow-500/60 group-hover:text-yellow-500 transition-colors shrink-0" />
      )}
    </motion.button>
  );
}

// ─── Main Component ───────────────────────────────────────────────────────────

export default function PlayerHomeTab({
  player, teamRequests, registrations, pricingTiers, teamDetails, onNavigate,
}: PlayerHomeTabProps) {
  const { t } = useLanguage();

  // ── Derived state ────────────────────────────────────────────────────────
  const teamName = player.teamName;
  const hasPhoto = !!(player.photoUrl || player.photo);
  const hasRegistrations = registrations.length > 0;
  const waiverSigned = player.waiverStatus?.toUpperCase() === 'SIGNED';

  // Profile completeness
  const profileFields = [
    player.firstName, player.lastName, player.position, player.height,
    player.weight, player.city, player.provinceState || player.province,
    player.number || player.jerseyNumber, player.dob, player.gender,
  ];
  const profileComplete = profileFields.every(f => !!f);

  // ── Checklist tasks ──────────────────────────────────────────────────────
  const checklist: ChecklistTask[] = [
    { label: t('player.check_waiver'), done: waiverSigned, icon: FileCheck, tab: 'settings' },
    { label: t('player.check_photo'), done: hasPhoto, icon: Camera, tab: 'profile' },
    { label: t('player.check_profile'), done: profileComplete, icon: User, tab: 'profile' },
    { label: t('player.check_team'), done: !!teamName, icon: Users, tab: 'team' },
    { label: t('player.check_event'), done: hasRegistrations, icon: Calendar, tab: 'team' },
  ];
  const completedCount = checklist.filter(c => c.done).length;
  const completionPct = Math.round((completedCount / checklist.length) * 100);

  // ── Stagger helpers ──────────────────────────────────────────────────────
  const sectionDelay = (i: number) => ({ delay: 0.08 * i, duration: 0.5 });
  const sectionInitial = { opacity: 0, y: 20 };

  // ── Active card tier (issue #582) ────────────────────────────────────────
  const { showToast, ToastOverlay } = useToast();
  const [activeTier, setActiveTier] = useState<CardTier>(
    (player.activeCardTier ?? 1) as CardTier,
  );
  useEffect(() => {
    setActiveTier((player.activeCardTier ?? 1) as CardTier);
  }, [player.activeCardTier]);

  const handleSelectTier = async (tier: CardTier) => {
    const previous = activeTier;
    setActiveTier(tier);
    try {
      await api.players.updateActiveCardTier({ tier });
    } catch (err) {
      setActiveTier(previous);
      const apiErr = err as ApiError;
      console.warn('updateActiveCardTier failed', apiErr);
      const isClientError =
        typeof apiErr.status === 'number' && apiErr.status >= 400 && apiErr.status < 500;
      const msg = isClientError && apiErr.message ? apiErr.message : t('player.card.switch_failed');
      showToast(msg, 'error');
    }
  };

  return (
    <div className="space-y-6">

      {/* ═══════════════════════════════════════════════════════════════════════
          1. ACTION CHECKLIST — Hero
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section
        initial={sectionInitial}
        animate={{ opacity: 1, y: 0 }}
        transition={sectionDelay(0)}
        className={cn(glass, 'p-6')}
      >
        <div className="flex items-center gap-2 mb-5">
          <ClipboardCheck className="w-5 h-5 text-yellow-500" />
          <h2 className="text-lg font-black uppercase italic tracking-tighter text-white">
            {t('player.checklist_title')}
          </h2>
        </div>

        <div className="flex flex-col sm:flex-row items-center gap-6">
          <div className="shrink-0">
            <ProgressRing percent={completionPct} />
          </div>
          <div className="flex-1 w-full space-y-1">
            {checklist.map((task, i) => (
              <ChecklistItem key={task.label} task={task} index={i} onNavigate={onNavigate} />
            ))}
          </div>
        </div>

        {completionPct >= 100 && (
          <motion.div
            initial={{ opacity: 0, scale: 0.9 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{ delay: 0.8 }}
            className="mt-5 flex items-center gap-3 p-4 bg-emerald-500/8 border border-emerald-500/20 rounded-xl"
          >
            <div className="w-9 h-9 rounded-xl bg-emerald-500/15 flex items-center justify-center shrink-0">
              <Zap className="w-5 h-5 text-emerald-400" />
            </div>
            <div>
              <p className="text-sm font-black text-emerald-400">{t('player.all_set')}</p>
              <p className="text-xs text-zinc-500 mt-0.5">{t('player.all_set_desc')}</p>
            </div>
          </motion.div>
        )}
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          2. PLAYER CARD (3D)
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section
        initial={sectionInitial}
        animate={{ opacity: 1, y: 0 }}
        transition={sectionDelay(1)}
        data-tour="player-card"
        className="flex flex-col items-center gap-5"
      >
        <div className="w-[78%] max-w-[340px] sm:w-full sm:max-w-[440px]">
          <Suspense
            fallback={
              <div
                className="w-full animate-pulse rounded-[20px] bg-zinc-900/60"
                style={{ aspectRatio: '2 / 2.78' }}
              />
            }
          >
            <PlayerCard3D player={player} tier={activeTier} />
          </Suspense>
        </div>
        <ShareButton player={player} tier={activeTier} />
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          3. TIER PREVIEW (locked tiers 2–4)
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section
        initial={sectionInitial}
        animate={{ opacity: 1, y: 0 }}
        transition={sectionDelay(2)}
        className={cn(glass, 'p-5')}
      >
        <TierPreviewSection
          player={player}
          activeTier={activeTier}
          onSelectTier={handleSelectTier}
          onAlreadyActive={() => showToast(t('player.card.already_active'), 'info')}
        />
      </motion.section>

      {ToastOverlay}
    </div>
  );
}
