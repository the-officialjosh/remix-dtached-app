import React from 'react';
import { motion } from 'motion/react';
import type { Player, Team, TeamJoinRequest, EventRegistration, PaymentTier } from '../../types';
import { Users, Calendar, CreditCard, Bell, Settings, Shield, CheckCircle, Camera, User, ArrowRight, Sparkles } from 'lucide-react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';

import DigitalPlayerCard from './DigitalPlayerCard';

export interface PlayerHomeTabProps {
  player: Player;
  teamRequests: TeamJoinRequest[];
  registrations: EventRegistration[];
  pricingTiers: PaymentTier[];
  teamDetails: Team | null;
  onNavigate: (tab: string) => void;
}

export default function PlayerHomeTab({ player, teamRequests, registrations, pricingTiers, teamDetails, onNavigate }: PlayerHomeTabProps) {
  const { t } = useLanguage();
  const isVerified = player.isVerified;
  const teamName = player.teamName;
  const hasRegistrations = registrations.length > 0;
  const pendingRequests = teamRequests.filter((request: TeamJoinRequest) => (request.status || '').toUpperCase() === 'PENDING');
  const hasPhoto = !!(player.photoUrl || player.photo);

  // Profile field completeness (excludes bio & highlight video)
  const profileFields = [
    player.firstName,
    player.lastName,
    player.position,
    player.height,
    player.weight,
    player.city,
    player.provinceState || player.province,
    player.number || player.jerseyNumber,
    player.dob,
    player.gender,
  ];
  const profileComplete = profileFields.every(f => !!f);

  // Profile completion
  const completionChecks = [
    { label: t('player.check_team') || 'Team joined', done: !!teamName },
    { label: t('player.check_verified') || 'Card verified', done: !!isVerified },
    { label: t('player.check_photo') || 'Photo uploaded', done: hasPhoto },
    { label: t('player.check_profile') || 'Profile complete', done: profileComplete },
    { label: t('player.check_event') || 'Event registered', done: hasRegistrations },
  ];
  const completionPct = Math.round((completionChecks.filter(c => c.done).length / completionChecks.length) * 100);

  // Next-step actions — only show what's incomplete
  const nextSteps = [
    !isVerified && {
      icon: Shield,
      title: t('player.next_activate') || 'Activate Card',
      desc: t('player.next_activate_desc') || 'Complete payment to verify your player card.',
      color: 'amber' as const,
      action: () => onNavigate('payments'),
    },
    !teamName && {
      icon: Users,
      title: t('player.next_join') || 'Join a Team',
      desc: t('player.next_join_desc') || 'Use an invite code or browse available teams.',
      color: 'blue' as const,
      action: () => onNavigate('team'),
    },
    !hasPhoto && {
      icon: Camera,
      title: t('player.next_photo') || 'Add Photo',
      desc: t('player.next_photo_desc') || 'Upload a profile photo for your player card.',
      color: 'yellow' as const,
      action: () => onNavigate('settings'),
    },
    !profileComplete && {
      icon: User,
      title: t('player.next_profile') || 'Complete Profile',
      desc: t('player.next_profile_desc') || 'Fill in your details — position, height, weight, city, and more.',
      color: 'green' as const,
      action: () => onNavigate('settings'),
    },
    !hasRegistrations && {
      icon: Calendar,
      title: t('player.next_register') || 'Register for Event',
      desc: t('player.next_register_desc') || 'Sign up for an upcoming event or tournament.',
      color: 'pink' as const,
      action: () => onNavigate('events'),
    },
  ].filter(Boolean) as { icon: React.ElementType; title: string; desc: string; color: 'amber' | 'blue' | 'yellow' | 'pink' | 'green'; action: () => void }[];

  const colorMap = {
    amber: { bg: 'bg-amber-500/8', border: 'border-amber-500/20', text: 'text-amber-400', iconBg: 'bg-amber-500/10' },
    blue: { bg: 'bg-blue-500/8', border: 'border-blue-500/20', text: 'text-blue-400', iconBg: 'bg-blue-500/10' },
    yellow: { bg: 'bg-yellow-500/8', border: 'border-yellow-500/20', text: 'text-yellow-500', iconBg: 'bg-yellow-500/10' },
    pink: { bg: 'bg-pink-500/8', border: 'border-pink-500/20', text: 'text-pink-400', iconBg: 'bg-pink-500/10' },
    green: { bg: 'bg-emerald-500/8', border: 'border-emerald-500/20', text: 'text-emerald-400', iconBg: 'bg-emerald-500/10' },
  };

  return (
    <div className="space-y-8">

      {/* HERO: Player Card */}
      <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }}>
        <div className="flex justify-center">
          <div data-tour="player-card" className="w-full max-w-sm">
            <DigitalPlayerCard
              player={player}
              teamLogoUrl={teamDetails?.logo || teamDetails?.logoUrl}
            />
          </div>
        </div>
      </motion.div>

      {/* STATUS STRIP */}
      <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.06 }}>
        <div className="space-y-3">
          {/* Status indicators — single row */}
          <div className="flex flex-wrap items-center gap-2">
            {/* Team */}
            <div className={cn(
              "flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-[11px] font-bold",
              teamName
                ? "bg-blue-500/8 border-blue-500/20 text-blue-400"
                : "bg-zinc-800/60 border-zinc-700/40 text-zinc-500"
            )}>
              {teamName && teamDetails?.logo ? (
                <img src={teamDetails.logo} alt="" className="w-3.5 h-3.5 rounded-sm object-cover shrink-0" referrerPolicy="no-referrer" />
              ) : (
                <Users className="w-3 h-3 shrink-0" />
              )}
              {teamName || (t('player.free_agent') || 'Free Agent')}
            </div>

            {/* Card Status — only shown when verified (unverified state is covered by Next Steps) */}
            {!!isVerified && (
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-[11px] font-bold bg-green-500/8 border-green-500/20 text-green-400">
                <Shield className="w-3 h-3 shrink-0" />
                {t('player.card_active') || 'Verified'}
              </div>
            )}

            {/* Pending requests */}
            {pendingRequests.length > 0 && (
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg border bg-blue-500/8 border-blue-500/20 text-[11px] font-bold text-blue-400">
                <Bell className="w-3 h-3 shrink-0" />
                {pendingRequests.length} {t('player.pending') || 'pending'}
              </div>
            )}

            {/* Profile completion badge */}
            <div className={cn(
              "flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-[11px] font-bold ml-auto",
              completionPct >= 100
                ? "bg-green-500/8 border-green-500/20 text-green-400"
                : completionPct >= 50
                  ? "bg-yellow-500/8 border-yellow-500/20 text-yellow-500"
                  : "bg-zinc-800 border-zinc-700 text-zinc-400"
            )}>
              <Sparkles className="w-3 h-3 shrink-0" />
              {completionPct}%
            </div>
          </div>

          {/* Thin progress bar */}
          <div className="h-1 bg-zinc-800/80 rounded-full overflow-hidden">
            <motion.div
              initial={{ width: 0 }}
              animate={{ width: `${completionPct}%` }}
              transition={{ duration: 0.8, ease: [0.25, 0.46, 0.45, 0.94] }}
              className={cn(
                "h-full rounded-full",
                completionPct >= 100 ? 'bg-green-500' : completionPct >= 50 ? 'bg-yellow-500' : 'bg-amber-500'
              )}
            />
          </div>
        </div>
      </motion.div>

      {/* NEXT STEPS (only if incomplete items exist) */}
      {nextSteps.length > 0 && (
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.12 }}>
          <div className="space-y-3">
            <h3 className="text-[10px] font-black text-zinc-500 uppercase tracking-[0.2em]">
              {t('player.next_steps') || 'Next Steps'}
            </h3>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              {nextSteps.map((step, i) => {
                const c = colorMap[step.color];
                return (
                  <button
                    key={i}
                    onClick={step.action}
                    className={cn(
                      "flex items-start gap-3 p-4 rounded-xl border text-left transition-all hover:brightness-110 group",
                      c.bg, c.border
                    )}
                  >
                    <div className={cn("w-8 h-8 rounded-lg flex items-center justify-center shrink-0 mt-0.5", c.iconBg)}>
                      <step.icon className={cn("w-4 h-4", c.text)} />
                    </div>
                    <div className="flex-1 min-w-0">
                      <p className={cn("text-xs font-black", c.text)}>{step.title}</p>
                      <p className="text-[10px] text-zinc-500 mt-0.5 leading-relaxed">{step.desc}</p>
                    </div>
                    <ArrowRight className={cn("w-3.5 h-3.5 shrink-0 mt-1 opacity-40 group-hover:opacity-100 transition-opacity", c.text)} />
                  </button>
                );
              })}
            </div>
          </div>
        </motion.div>
      )}

      {/* ALL COMPLETE */}
      {nextSteps.length === 0 && (
        <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ delay: 0.12 }}
          className="flex items-center gap-3 p-4 bg-green-500/5 border border-green-500/20 rounded-xl"
        >
          <div className="w-8 h-8 rounded-lg bg-green-500/10 flex items-center justify-center shrink-0">
            <CheckCircle className="w-4 h-4 text-green-400" />
          </div>
          <div>
            <p className="text-xs font-black text-green-400">{t('player.all_set') || 'You\'re all set!'}</p>
            <p className="text-[10px] text-zinc-500 mt-0.5">{t('player.all_set_desc') || 'Your profile is complete. You\'re ready to compete.'}</p>
          </div>
        </motion.div>
      )}

      {/* QUICK NAV */}
      <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.18 }}>
        <div className="flex flex-wrap gap-2">
          {[
            { label: t('player.profile') || 'Profile', icon: Settings, tab: 'settings' },
            { label: t('common.events') || 'Events', icon: Calendar, tab: 'events' },
            { label: t('common.payments') || 'Payments', icon: CreditCard, tab: 'payments' },
            teamName && { label: t('player.tab.team') || 'Team', icon: Users, tab: 'team' },
          ].filter(Boolean).map(action => action && (
            <button
              key={action.label}
              onClick={() => onNavigate(action.tab)}
              className="flex items-center gap-1.5 px-3 py-2 bg-zinc-800/40 border border-zinc-800/60 rounded-lg text-[11px] font-bold text-zinc-500 hover:text-zinc-300 hover:border-zinc-700 transition-all"
            >
              <action.icon className="w-3 h-3" />
              {action.label}
            </button>
          ))}
        </div>
      </motion.div>
    </div>
  );
}
