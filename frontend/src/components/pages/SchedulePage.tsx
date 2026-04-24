import React from 'react';
import { Calendar, Clock, MapPin, Flag, Trophy, Zap } from 'lucide-react';
import { motion } from 'motion/react';
import type { Game } from '../../types';
import FieldMap from '../game/FieldMap';
import GameRow from '../game/GameRow';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import { OfflineBanner, PageErrorState, PageListSkeleton } from '../shared/PageStateBanner';

interface SchedulePageProps {
  games: Game[];
  tournamentType: '7v7' | 'Flag';
  /** L.9 (#853) — parent-driven live-data loading signal. */
  isLoading?: boolean;
  /** L.9 (#853) — parent-driven fetch-error message. */
  error?: string | null;
  /** L.9 (#853) — retry callback; enables the Retry button on the error state. */
  onRetry?: () => void;
}

export default function SchedulePage({ games, tournamentType, isLoading, error, onRetry }: SchedulePageProps) {
  const { t } = useLanguage();
  const flags = useFeatureFlags();
  const hasGames = flags.schedule && games.length > 0;

  const SKELETON_DAY1 = [
    { time: '8:00 AM', field: 'A1' },
    { time: '9:15 AM', field: 'B2' },
    { time: '10:30 AM', field: 'A1' },
    { time: '11:45 AM', field: 'C1' },
  ];
  const SKELETON_DAY2 = [
    { time: '8:30 AM', field: 'A1' },
    { time: '10:00 AM', field: 'B1' },
    { time: '12:00 PM', field: 'A1' },
  ];

  return (
    <div className="space-y-12">
      <div>
        <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('schedule.title')}</h2>
      </div>

      <OfflineBanner />
      {error && <PageErrorState message={error} onRetry={onRetry} />}

      {isLoading && flags.schedule && games.length === 0 ? (
        <div className="space-y-6">
          <PageListSkeleton rows={6} />
        </div>
      ) : hasGames ? (
        <div className="space-y-10">
          {/* Field Map */}
          <div className="space-y-4">
            <div className="flex items-center gap-3 px-1">
              <div className="w-1 h-6 rounded-full bg-gradient-to-b from-green-500 to-emerald-400" />
              <h3 className="text-lg font-black text-white uppercase tracking-tighter italic">{t('schedule.field_map')}</h3>
            </div>
            <FieldMap tournamentType={tournamentType} activeField={games.find(g => g.status === 'live')?.field} />
          </div>

          {/* Games */}
          <div className="space-y-4">
            <div className="flex items-center gap-3 px-1">
              <div className="w-1 h-6 rounded-full bg-gradient-to-b from-yellow-500 to-amber-400" />
              <h3 className="text-lg font-black text-white uppercase tracking-tighter italic">{t('schedule.upcoming')}</h3>
              <span className="text-[9px] font-bold text-zinc-500 uppercase tracking-widest bg-zinc-800/50 px-2.5 py-0.5 rounded-full">{games.length} games</span>
            </div>
            <div className="bg-zinc-900/60 border border-zinc-800 rounded-2xl overflow-hidden backdrop-blur-sm">
              <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-green-500/30 to-transparent" />
              {games.map((game) => (
                <GameRow key={game.id} game={game} />
              ))}
            </div>
          </div>
        </div>
      ) : (
        <div className="space-y-8">
          {/* Hero */}
          <motion.div
            initial={{ opacity: 0, y: 30 }}
            animate={{ opacity: 1, y: 0 }}
            className="relative overflow-hidden rounded-[2rem] border border-zinc-800"
          >
            <div className="absolute inset-0 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" />
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(34,197,94,0.07),_transparent_55%)]" />
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_left,_rgba(234,179,8,0.04),_transparent_50%)]" />
            <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-green-500/40 to-transparent" />

            <div className="absolute top-16 right-16 w-56 h-56 bg-green-500/5 rounded-full blur-[90px] animate-pulse" />
            <div className="absolute bottom-16 left-16 w-40 h-40 bg-yellow-500/4 rounded-full blur-[70px] animate-pulse" style={{ animationDelay: '2s' }} />

            <div className="relative px-8 py-16 md:px-16 md:py-24">
              <div className="max-w-3xl mx-auto text-center space-y-8">
                <motion.div
                  initial={{ scale: 0.8, opacity: 0 }}
                  animate={{ scale: 1, opacity: 1 }}
                  transition={{ delay: 0.2, type: 'spring', stiffness: 200 }}
                  className="relative w-24 h-24 mx-auto"
                >
                  <div className="absolute inset-0 bg-green-500/20 rounded-3xl blur-xl animate-pulse" />
                  <div className="relative w-full h-full bg-gradient-to-br from-green-500/20 to-emerald-500/10 rounded-3xl border border-green-500/20 flex items-center justify-center backdrop-blur-sm">
                    <Calendar className="w-12 h-12 text-green-400" />
                  </div>
                </motion.div>

                <div className="space-y-4">
                  <motion.h2
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: 0.3 }}
                    className="text-4xl md:text-6xl font-black text-white uppercase tracking-tighter italic"
                  >
                    {t('schedule.coming_soon')}
                  </motion.h2>
                  <motion.p
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ delay: 0.4 }}
                    className="text-base md:text-lg text-zinc-400 max-w-xl mx-auto leading-relaxed"
                  >
                    {t('schedule.coming_soon_desc')}
                  </motion.p>
                </div>
              </div>
            </div>
          </motion.div>

          {/* Event Info Row */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.15 }}
            className="grid grid-cols-1 md:grid-cols-3 gap-4"
          >
            {[
              { icon: Calendar, label: t('schedule.event_date'), value: 'June 27–28, 2026', color: 'text-green-400', bg: 'bg-green-500/10' },
              { icon: MapPin, label: t('schedule.venue'), value: 'Montréal, QC', color: 'text-cyan-400', bg: 'bg-cyan-500/10' },
              { icon: Flag, label: t('schedule.format'), value: t('schedule.format_detail'), color: 'text-yellow-500', bg: 'bg-yellow-500/10' },
            ].map((info, i) => (
              <motion.div
                key={i}
                initial={{ opacity: 0, y: 10 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.4 + i * 0.08 }}
                className="bg-zinc-900/40 border border-zinc-800 rounded-2xl p-5 flex items-center gap-4"
              >
                <div className={`w-12 h-12 ${info.bg} rounded-xl flex items-center justify-center shrink-0`}>
                  <info.icon className={`w-6 h-6 ${info.color}`} />
                </div>
                <div>
                  <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{info.label}</p>
                  <p className="text-sm font-black text-white mt-0.5">{info.value}</p>
                </div>
              </motion.div>
            ))}
          </motion.div>

          {/* Two-Day Schedule Skeleton */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 max-w-4xl mx-auto">
            {[{ label: t('schedule.day_one'), slots: SKELETON_DAY1 }, { label: t('schedule.day_two'), slots: SKELETON_DAY2 }].map((day, di) => (
              <motion.div
                key={di}
                initial={{ opacity: 0, y: 20 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.6 + di * 0.15 }}
                className="bg-zinc-900/30 border border-zinc-800 rounded-2xl overflow-hidden"
              >
                <div className="px-5 py-3 bg-zinc-800/30 border-b border-zinc-800 flex items-center gap-3">
                  <Calendar className="w-4 h-4 text-green-400/50" />
                  <span className="text-xs font-black text-zinc-400 uppercase tracking-widest">{day.label}</span>
                  <span className="text-[10px] text-zinc-600 ml-auto">{day.slots.length} {t('schedule.games_label')}</span>
                </div>
                {day.slots.map((slot, i) => (
                  <motion.div
                    key={i}
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ delay: 0.7 + di * 0.15 + i * 0.06 }}
                    className="flex items-center gap-3 px-5 py-3 border-b border-zinc-800/40 last:border-0"
                  >
                    <div className="w-14 shrink-0 flex items-center gap-1.5">
                      <Clock className="w-3 h-3 text-zinc-700" />
                      <span className="text-[10px] font-mono text-zinc-600">{slot.time}</span>
                    </div>
                    <div className="flex-1 flex items-center justify-center gap-2">
                      <div className="w-5 h-5 rounded bg-zinc-800 border border-zinc-700/30" />
                      <div className="w-16 h-2.5 bg-zinc-800 rounded" />
                      <span className="text-zinc-700 font-black text-[9px]">vs</span>
                      <div className="w-16 h-2.5 bg-zinc-800 rounded" />
                      <div className="w-5 h-5 rounded bg-zinc-800 border border-zinc-700/30" />
                    </div>
                    <span className="text-[8px] font-bold text-zinc-600 uppercase tracking-widest bg-zinc-800/60 px-2 py-0.5 rounded border border-zinc-700/20 shrink-0">{slot.field}</span>
                  </motion.div>
                ))}
              </motion.div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
