import React from 'react';
import { Play, Radio, Tv, Wifi } from 'lucide-react';
import { motion } from 'motion/react';
import type { Game } from '../../types';
import FieldMap from '../game/FieldMap';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import { OfflineBanner, PageErrorState, PageListSkeleton } from '../shared/PageStateBanner';

interface LivePageProps {
  games: Game[];
  tournamentType: '7v7' | 'Flag';
  /** L.9 (#853) — parent-driven live-data loading signal. */
  isLoading?: boolean;
  /** L.9 (#853) — parent-driven fetch-error message. */
  error?: string | null;
  /** L.9 (#853) — retry callback; enables the Retry button on the error state. */
  onRetry?: () => void;
}

export default function LivePage({ games, tournamentType, isLoading, error, onRetry }: LivePageProps) {
  const { t } = useLanguage();
  const flags = useFeatureFlags();

  // Coming-soon state when flag is off
  if (!flags.livestream) {
    return (
      <div className="space-y-12">
        <div>
          <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('live.title')}</h2>
        </div>

        <OfflineBanner />
        {error && <PageErrorState message={error} onRetry={onRetry} />}

        <div className="space-y-8">
          {/* Hero */}
          <motion.div
            initial={{ opacity: 0, y: 30 }}
            animate={{ opacity: 1, y: 0 }}
            className="relative overflow-hidden rounded-[2rem] border border-zinc-800"
          >
            <div className="absolute inset-0 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" />
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(239,68,68,0.08),_transparent_55%)]" />
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_right,_rgba(249,115,22,0.05),_transparent_50%)]" />
            <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-red-500/40 to-transparent" />

            <div className="absolute top-12 left-16 w-48 h-48 bg-red-500/5 rounded-full blur-[80px] animate-pulse" />
            <div className="absolute bottom-8 right-16 w-56 h-56 bg-orange-500/4 rounded-full blur-[90px] animate-pulse" style={{ animationDelay: '1.5s' }} />

            <div className="relative px-8 py-16 md:px-16 md:py-24">
              <div className="max-w-3xl mx-auto text-center space-y-8">
                <motion.div
                  initial={{ scale: 0.8, opacity: 0 }}
                  animate={{ scale: 1, opacity: 1 }}
                  transition={{ delay: 0.2, type: 'spring', stiffness: 200 }}
                  className="relative w-24 h-24 mx-auto"
                >
                  <div className="absolute inset-0 bg-red-500/20 rounded-3xl blur-xl animate-pulse" />
                  <div className="relative w-full h-full bg-gradient-to-br from-red-500/20 to-orange-500/10 rounded-3xl border border-red-500/20 flex items-center justify-center backdrop-blur-sm">
                    <Radio className="w-12 h-12 text-red-400" />
                  </div>
                </motion.div>

                <div className="space-y-4">
                  <motion.h3
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: 0.3 }}
                    className="text-4xl md:text-6xl font-black text-white uppercase tracking-tighter italic"
                  >
                    {t('live.coming_soon')}
                  </motion.h3>
                  <motion.p
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ delay: 0.4 }}
                    className="text-base md:text-lg text-zinc-400 max-w-xl mx-auto leading-relaxed"
                  >
                    {t('live.coming_soon_desc')}
                  </motion.p>
                </div>
              </div>
            </div>
          </motion.div>

          {/* Feature Cards */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.4 }}
            className="grid grid-cols-1 md:grid-cols-3 gap-4"
          >
            {[
              { icon: Tv, label: t('live.multi_cam'), desc: t('live.multi_cam_desc'), color: 'text-red-400', bg: 'bg-red-500/10' },
              { icon: Wifi, label: t('live.real_time'), desc: t('live.real_time_desc'), color: 'text-orange-400', bg: 'bg-orange-500/10' },
              { icon: Play, label: t('live.replays'), desc: t('live.replays_desc'), color: 'text-yellow-400', bg: 'bg-yellow-500/10' },
            ].map((item, i) => (
              <motion.div
                key={i}
                initial={{ opacity: 0, y: 10 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.5 + i * 0.1 }}
                className="bg-zinc-900/40 border border-zinc-800 rounded-2xl p-6 text-center space-y-3"
              >
                <div className={`w-14 h-14 ${item.bg} rounded-2xl flex items-center justify-center mx-auto`}>
                  <item.icon className={`w-7 h-7 ${item.color}`} />
                </div>
                <h4 className="text-sm font-black text-white uppercase tracking-wider">{item.label}</h4>
                <p className="text-xs text-zinc-500 leading-relaxed">{item.desc}</p>
              </motion.div>
            ))}
          </motion.div>

          {/* Skeleton Video Player */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.7 }}
            className="max-w-3xl mx-auto"
          >
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-sm font-bold text-zinc-500 uppercase tracking-widest">{t('schedule.preview')}</h3>
              <span className="text-[9px] font-bold text-zinc-600 uppercase tracking-widest bg-zinc-800/50 px-3 py-1 rounded-full">{t('schedule.sample')}</span>
            </div>
            <div className="space-y-3">
              {/* Main player */}
              <motion.div
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ delay: 0.8 }}
                className="aspect-video rounded-2xl bg-zinc-900/40 border border-zinc-800 flex items-center justify-center relative overflow-hidden"
              >
                <div className="absolute top-4 left-4 flex items-center gap-2">
                  <div className="flex items-center gap-1.5 px-2.5 py-1 bg-red-500/10 border border-red-500/20 rounded-md">
                    <div className="w-1.5 h-1.5 bg-red-500/40 rounded-full" />
                    <span className="text-[9px] font-black text-red-400/60 uppercase tracking-widest">Live</span>
                  </div>
                </div>
                <div className="absolute top-4 right-4">
                  <div className="w-16 h-2 bg-zinc-800 rounded" />
                </div>
                <div className="text-center space-y-4">
                  <div className="w-16 h-16 rounded-full bg-zinc-800/60 border border-zinc-700/30 flex items-center justify-center mx-auto">
                    <Play className="w-7 h-7 text-zinc-600 ml-0.5" />
                  </div>
                  <div className="space-y-1">
                    <div className="w-32 h-3 bg-zinc-800 rounded mx-auto" />
                    <div className="w-20 h-2 bg-zinc-800/60 rounded mx-auto" />
                  </div>
                </div>
                {/* Score overlay skeleton */}
                <div className="absolute bottom-4 left-0 right-0 flex justify-center">
                  <div className="flex items-center gap-4 px-5 py-2.5 bg-zinc-900/80 backdrop-blur border border-zinc-800 rounded-xl">
                    <div className="w-14 h-3 bg-zinc-800 rounded" />
                    <span className="text-zinc-600 font-black text-xs">0 – 0</span>
                    <div className="w-14 h-3 bg-zinc-800 rounded" />
                  </div>
                </div>
              </motion.div>
              {/* Secondary streams */}
              <div className="grid grid-cols-3 gap-3">
                {[1, 2, 3].map(i => (
                  <motion.div
                    key={i}
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ delay: 0.9 + i * 0.08 }}
                    className="aspect-video rounded-xl bg-zinc-900/30 border border-zinc-800/50 flex items-center justify-center"
                  >
                    <Play className="w-4 h-4 text-zinc-800" />
                  </motion.div>
                ))}
              </div>
            </div>
          </motion.div>
        </div>
      </div>
    );
  }

  // Live content (when flag is ON)
  return (
    <div className="space-y-12">
      <OfflineBanner />
      {error && <PageErrorState message={error} onRetry={onRetry} />}

      {isLoading && games.length === 0 && (
        <PageListSkeleton rows={4} />
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-8">
        {games.filter(g => g.status.toUpperCase() === 'LIVE').map((game) => (
          <div key={game.id} className="space-y-4">
            <div className="aspect-video w-full bg-zinc-900 rounded-3xl overflow-hidden border border-zinc-800 relative group">
              <div className="absolute inset-0 flex items-center justify-center">
                <div className="text-center space-y-6">
                  <div className="relative">
                    <div className="absolute inset-0 bg-yellow-500 blur-2xl opacity-20 animate-pulse" />
                    <button
                      type="button"
                      aria-label={`${t('live.play_stream')}: ${game.homeTeam} vs ${game.awayTeam}`}
                      className="relative w-20 h-20 bg-yellow-500 rounded-full flex items-center justify-center hover:scale-110 transition-transform group focus-visible:ring-4 focus-visible:ring-yellow-500/40"
                    >
                      <Play className="w-8 h-8 text-zinc-950 fill-current ml-1" aria-hidden="true" />
                    </button>
                  </div>
                  <div>
                    <h3 className="text-xl font-bold text-white tracking-tight">{game.field} {t('live.livestream')}</h3>
                    <p className="text-zinc-500 text-sm">{game.homeTeam} vs {game.awayTeam}</p>
                  </div>
                </div>
              </div>
              <div className="absolute top-6 left-6 flex items-center gap-3">
                <div className="px-3 py-1 bg-red-500 text-white text-[10px] font-black uppercase tracking-widest rounded flex items-center gap-2">
                  <span className="w-1.5 h-1.5 bg-zinc-100 rounded-full animate-pulse" />
                  Live
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>

      {games.filter(g => g.status.toUpperCase() === 'LIVE').length === 0 && (
        <div className="text-center py-20">
          <div className="w-20 h-20 mx-auto bg-zinc-800 rounded-3xl flex items-center justify-center mb-6">
            <Play className="w-10 h-10 text-zinc-600" />
          </div>
          <h3 className="text-2xl font-black text-white italic uppercase tracking-tighter mb-2">{t('live.no_streams')}</h3>
          <p className="text-zinc-500 text-sm">{t('live.check_back')}</p>
        </div>
      )}

      <div className="space-y-6">
        <h3 className="text-sm font-bold text-white uppercase tracking-widest border-b border-zinc-800 pb-2">{t('live.field_map')}</h3>
        <FieldMap tournamentType={tournamentType} activeField={games.find(g => g.status.toUpperCase() === 'LIVE')?.field} />
      </div>
    </div>
  );
}
