import React, { useMemo } from 'react';
import { motion } from 'motion/react';
import type { Player, Team, TeamJoinRequest, EventRegistration, PaymentTier, Payment } from '../../types';
import {
  Users, Calendar, CreditCard, Bell, Settings, Shield, CheckCircle, Camera, User,
  ArrowRight, ClipboardCheck, FileCheck, Zap, ChevronRight, AlertTriangle,
} from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import DigitalPlayerCard from './DigitalPlayerCard';

// ─── Props ────────────────────────────────────────────────────────────────────

export interface PlayerHomeTabProps {
  player: Player;
  teamRequests: TeamJoinRequest[];
  registrations: EventRegistration[];
  pricingTiers: PaymentTier[];
  teamDetails: Team | null;
  payments: Payment[];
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
        {/* Background ring */}
        <circle
          cx={size / 2} cy={size / 2} r={radius}
          fill="none" stroke="rgba(63,63,70,0.5)" strokeWidth={stroke}
        />
        {/* Animated foreground ring */}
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
      {/* Center percent */}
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
        task.done
          ? 'opacity-60'
          : 'hover:bg-zinc-800/40'
      )}
    >
      {/* Status icon */}
      <div className={cn(
        'w-7 h-7 rounded-lg flex items-center justify-center shrink-0',
        task.done ? 'bg-emerald-500/15' : 'bg-yellow-500/10'
      )}>
        {task.done
          ? <CheckCircle className="w-4 h-4 text-emerald-400" />
          : <task.icon className="w-3.5 h-3.5 text-yellow-500" />
        }
      </div>

      {/* Label */}
      <span className={cn(
        'text-sm font-semibold flex-1',
        task.done ? 'text-zinc-500 line-through' : 'text-zinc-200'
      )}>
        {task.label}
      </span>

      {/* Badge */}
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

// ─── Notification item ────────────────────────────────────────────────────────

interface NotifItem {
  id: string;
  icon: LucideIcon;
  color: string;
  title: string;
  body: string;
  tab: string;
}

// ─── Main Component ───────────────────────────────────────────────────────────

export default function PlayerHomeTab({
  player, teamRequests, registrations, pricingTiers, teamDetails, payments, onNavigate,
}: PlayerHomeTabProps) {
  const { t } = useLanguage();

  // ── Derived state ────────────────────────────────────────────────────────
  const teamName = player.teamName;
  const hasPhoto = !!(player.photoUrl || player.photo);
  const hasRegistrations = registrations.length > 0;
  const divisionName = player.divisionName || player.division_name || player.division;
  const waiverSigned = player.waiverStatus?.toUpperCase() === 'SIGNED';
  const isVerified = !!player.isVerified;
  const pendingRequests = teamRequests.filter(
    (r: TeamJoinRequest) => (r.status || '').toUpperCase() === 'PENDING'
  );

  // Profile completeness
  const profileFields = [
    player.firstName, player.lastName, player.position, player.height,
    player.weight, player.city, player.provinceState || player.province,
    player.number || player.jerseyNumber, player.dob, player.gender,
  ];
  const profileComplete = profileFields.every(f => !!f);

  // ── Checklist tasks ──────────────────────────────────────────────────────
  const checklist: ChecklistTask[] = [
    { label: t('player.check_waiver') || 'Sign medical waiver', done: waiverSigned, icon: FileCheck, tab: 'settings' },
    { label: t('player.check_photo') || 'Upload photos', done: hasPhoto, icon: Camera, tab: 'settings' },
    { label: t('player.check_profile') || 'Complete profile', done: profileComplete, icon: User, tab: 'settings' },
    { label: t('player.check_team') || 'Join a team', done: !!teamName, icon: Users, tab: 'team' },
    { label: t('player.check_event') || 'Register for event', done: hasRegistrations, icon: Calendar, tab: 'events' },
  ];
  const completedCount = checklist.filter(c => c.done).length;
  const completionPct = Math.round((completedCount / checklist.length) * 100);

  // ── Notification feed (merged from NotificationsTab logic) ───────────────
  const notifications = useMemo<NotifItem[]>(() => {
    const items: NotifItem[] = [];

    if (!isVerified) {
      items.push({
        id: 'player-card',
        icon: AlertTriangle,
        color: 'text-orange-400',
        title: t('player.notif_card_required') || 'Player card not verified',
        body: t('player.notif_card_body') || 'Complete payment to activate your player card.',
        tab: 'payments',
      });
    }

    pendingRequests.forEach((request: TeamJoinRequest) => {
      items.push({
        id: `request-${request.id}`,
        icon: Bell,
        color: 'text-blue-400',
        title: t('player.notif_team_request') || 'Team request pending',
        body: `${request.team?.name || t('player.a_team') || 'A team'} ${t('player.notif_team_request_body') || 'wants you to join.'}`,
        tab: 'team',
      });
    });

    registrations.slice(0, 2).forEach((reg: EventRegistration) => {
      items.push({
        id: `reg-${reg.id}`,
        icon: Calendar,
        color: 'text-yellow-500',
        title: reg.eventName || 'Event Registration',
        body: `Status: ${reg.status || 'PENDING'}${reg.paymentStatus ? ` \u2022 Payment: ${reg.paymentStatus}` : ''}`,
        tab: 'events',
      });
    });

    payments
      .filter((p: Payment) => (p.status || '').toUpperCase() === 'PENDING')
      .slice(0, 2)
      .forEach((p: Payment) => {
        items.push({
          id: `pay-${p.id}`,
          icon: CreditCard,
          color: 'text-amber-400',
          title: t('player.notif_payment_pending') || 'Payment pending',
          body: p.description || t('player.notif_payment_body') || 'Complete your outstanding payment.',
          tab: 'payments',
        });
      });

    return items.slice(0, 5);
  }, [player, teamRequests, registrations, payments, isVerified, pendingRequests, t]);

  // ── Stagger helpers ──────────────────────────────────────────────────────
  const sectionDelay = (i: number) => ({ delay: 0.08 * i, duration: 0.5 });
  const sectionInitial = { opacity: 0, y: 20 };

  return (
    <div className="space-y-6">

      {/* ═══════════════════════════════════════════════════════════════════════
          1. ACTION CHECKLIST HERO
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section
        initial={sectionInitial}
        animate={{ opacity: 1, y: 0 }}
        transition={sectionDelay(0)}
        className={cn(glass, 'p-6')}
      >
        {/* Section header */}
        <div className="flex items-center gap-2 mb-5">
          <ClipboardCheck className="w-5 h-5 text-yellow-500" />
          <h2 className="text-lg font-black uppercase italic tracking-tighter text-white">
            {t('player.checklist_title') || 'Getting Started'}
          </h2>
        </div>

        <div className="flex flex-col sm:flex-row items-center gap-6">
          {/* Progress ring */}
          <div className="shrink-0">
            <ProgressRing percent={completionPct} />
          </div>

          {/* Checklist */}
          <div className="flex-1 w-full space-y-1">
            {checklist.map((task, i) => (
              <ChecklistItem key={task.label} task={task} index={i} onNavigate={onNavigate} />
            ))}
          </div>
        </div>

        {/* All complete celebration */}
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
              <p className="text-sm font-black text-emerald-400">{t('player.all_set') || "You're all set!"}</p>
              <p className="text-xs text-zinc-500 mt-0.5">{t('player.all_set_desc') || 'Your profile is complete. You\'re ready to compete.'}</p>
            </div>
          </motion.div>
        )}
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          2. QUICK STATS STRIP
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section
        initial={sectionInitial}
        animate={{ opacity: 1, y: 0 }}
        transition={sectionDelay(1)}
        className="flex flex-wrap gap-2"
      >
        {/* Team */}
        <div className={cn(
          'flex items-center gap-2 px-4 py-2 rounded-xl border text-xs font-bold',
          glass,
          teamName ? 'text-blue-400' : 'text-zinc-500'
        )}>
          {teamName && teamDetails?.logo ? (
            <img src={teamDetails.logo} alt="" className="w-4 h-4 rounded-sm object-cover shrink-0" referrerPolicy="no-referrer" />
          ) : (
            <Users className="w-3.5 h-3.5 shrink-0" />
          )}
          {teamName || (t('player.free_agent') || 'Free Agent')}
        </div>

        {/* Division */}
        <div className={cn(
          'flex items-center gap-2 px-4 py-2 rounded-xl border text-xs font-bold',
          glass,
          divisionName ? 'text-zinc-300' : 'text-zinc-500'
        )}>
          <Shield className="w-3.5 h-3.5 shrink-0" />
          {divisionName || 'None'}
        </div>

        {/* Waiver */}
        <div className={cn(
          'flex items-center gap-2 px-4 py-2 rounded-xl border text-xs font-bold',
          glass,
          waiverSigned ? 'text-emerald-400' : 'text-yellow-500'
        )}>
          <FileCheck className="w-3.5 h-3.5 shrink-0" />
          Waiver: {waiverSigned ? 'Signed' : 'Pending'}
        </div>

        {/* Card verified */}
        <div className={cn(
          'flex items-center gap-2 px-4 py-2 rounded-xl border text-xs font-bold',
          glass,
          isVerified ? 'text-emerald-400' : 'text-yellow-500'
        )}>
          <CheckCircle className="w-3.5 h-3.5 shrink-0" />
          Card: {isVerified ? 'Verified' : 'Pending'}
        </div>
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          3. NOTIFICATION FEED
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section
        initial={sectionInitial}
        animate={{ opacity: 1, y: 0 }}
        transition={sectionDelay(2)}
        className={cn(glass, 'p-5')}
      >
        <div className="flex items-center gap-2 mb-4">
          <Bell className="w-4 h-4 text-yellow-500" />
          <h3 className="text-sm font-black uppercase italic tracking-tighter text-white">
            {t('player.tab.notifications') || 'Notifications'}
          </h3>
          <span className="text-[10px] font-bold text-zinc-600 ml-auto uppercase tracking-wide">
            {notifications.length} {notifications.length === 1 ? 'item' : 'items'}
          </span>
        </div>

        {notifications.length === 0 ? (
          <div className="flex items-center gap-3 py-6 justify-center text-zinc-600">
            <Bell className="w-5 h-5" />
            <span className="text-sm font-semibold">
              {t('player.no_notifications') || 'No notifications right now.'}
            </span>
          </div>
        ) : (
          <div className="space-y-2">
            {notifications.map((notif, i) => (
              <motion.button
                key={notif.id}
                initial={{ opacity: 0, x: -12 }}
                animate={{ opacity: 1, x: 0 }}
                transition={{ delay: 0.3 + i * 0.06, duration: 0.3 }}
                onClick={() => onNavigate(notif.tab)}
                className="flex items-start gap-3 w-full p-3 rounded-xl hover:bg-zinc-800/40 transition-all text-left group"
              >
                <div className="w-8 h-8 rounded-lg bg-zinc-800/80 flex items-center justify-center shrink-0">
                  <notif.icon className={cn('w-4 h-4', notif.color)} />
                </div>
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-bold text-zinc-200 truncate">{notif.title}</p>
                  <p className="text-[11px] text-zinc-500 mt-0.5 leading-relaxed line-clamp-2">{notif.body}</p>
                </div>
                <ArrowRight className="w-3.5 h-3.5 text-zinc-600 group-hover:text-zinc-400 transition-colors shrink-0 mt-1" />
              </motion.button>
            ))}
          </div>
        )}
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          4. PLAYER CARD (secondary, smaller)
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section
        initial={sectionInitial}
        animate={{ opacity: 1, y: 0 }}
        transition={sectionDelay(3)}
        className={cn(glass, 'p-5')}
      >
        <div className="flex items-center gap-2 mb-4">
          <Shield className="w-4 h-4 text-yellow-500" />
          <h3 className="text-sm font-black uppercase italic tracking-tighter text-white">
            {t('player.your_card') || 'Your Player Card'}
          </h3>
        </div>
        <div className="flex justify-center">
          <div className="w-full max-w-[280px]" data-tour="player-card">
            <DigitalPlayerCard
              player={player}
              teamLogoUrl={teamDetails?.logo || teamDetails?.logoUrl}
            />
          </div>
        </div>
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          5. QUICK NAV
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section
        initial={sectionInitial}
        animate={{ opacity: 1, y: 0 }}
        transition={sectionDelay(4)}
        className="flex flex-wrap gap-2"
      >
        {([
          { label: t('player.profile') || 'Profile', icon: Settings, tab: 'settings' },
          { label: t('common.events') || 'Events', icon: Calendar, tab: 'events' },
          { label: t('common.payments') || 'Payments', icon: CreditCard, tab: 'payments' },
          ...(teamName ? [{ label: t('player.tab.team') || 'Team', icon: Users, tab: 'team' }] : []),
        ] as { label: string; icon: LucideIcon; tab: string }[]).map((action, i) => (
          <motion.button
            key={action.label}
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.5 + i * 0.05, duration: 0.3 }}
            onClick={() => onNavigate(action.tab)}
            className={cn(
              'flex items-center gap-2 px-4 py-2.5 rounded-xl text-xs font-bold transition-all',
              glass,
              'text-zinc-400 hover:text-white hover:border-zinc-700'
            )}
          >
            <action.icon className="w-3.5 h-3.5" />
            {action.label}
          </motion.button>
        ))}
      </motion.section>
    </div>
  );
}
