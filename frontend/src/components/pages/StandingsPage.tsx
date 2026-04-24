import React from 'react';
import { Trophy, ArrowRight, Users, Shield, TrendingUp } from 'lucide-react';
import { motion } from 'motion/react';
import type { TeamStandings } from '../../types';
import StandingsTable from '../team/StandingsTable';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import { OfflineBanner, PageErrorState, PageListSkeleton } from '../shared/PageStateBanner';

interface StandingsPageProps {
  teams: TeamStandings[];
  onTeamClick: (team: TeamStandings) => void;
  /** L.9 (#853) — parent-driven live-data loading signal. */
  isLoading?: boolean;
  /** L.9 (#853) — parent-driven fetch-error message. */
  error?: string | null;
  /** L.9 (#853) — retry callback; enables the Retry button on the error state. */
  onRetry?: () => void;
}

export default function StandingsPage({ teams, onTeamClick, isLoading, error, onRetry }: StandingsPageProps) {
  const { t } = useLanguage();
  const flags = useFeatureFlags();
  const hasTeams = flags.standings && teams.length > 0;

  const DIVISIONS = [
    { name: 'Elite', color: 'from-yellow-500 to-amber-400', badge: 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20' },
    { name: '16U', color: 'from-cyan-500 to-blue-400', badge: 'bg-cyan-500/10 text-cyan-400 border-cyan-500/20' },
    { name: '14U', color: 'from-purple-500 to-violet-400', badge: 'bg-purple-500/10 text-purple-400 border-purple-500/20' },
  ];

  return (
    <div className="space-y-12">
      <div>
        <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('standings.title')}</h2>
        <p className="text-zinc-500 font-medium">{t('standings.subtitle')}</p>
      </div>

      <OfflineBanner />
      {error && <PageErrorState message={error} onRetry={onRetry} />}

      {isLoading && flags.standings && teams.length === 0 ? (
        <div className="space-y-6">
          <PageListSkeleton rows={5} />
          <PageListSkeleton rows={4} />
        </div>
      ) : hasTeams ? (
        <div className="space-y-16">
          {['Elite', '16U', '14U'].map((div) => {
            const divTeams = teams.filter(tm => tm.division === div);
            if (divTeams.length === 0) return null;
            return (
              <StandingsTable 
                key={div} 
                teams={divTeams} 
                title={div} 
                onTeamClick={onTeamClick} 
              />
            );
          })}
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
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top_left,_rgba(6,182,212,0.08),_transparent_50%)]" />
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_right,_rgba(234,179,8,0.05),_transparent_50%)]" />
            <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-cyan-500/40 to-transparent" />

            {/* Floating orbs */}
            <div className="absolute top-10 left-20 w-48 h-48 bg-cyan-500/5 rounded-full blur-[80px] animate-pulse" />
            <div className="absolute bottom-10 right-20 w-64 h-64 bg-yellow-500/4 rounded-full blur-[100px] animate-pulse" style={{ animationDelay: '1.5s' }} />

            <div className="relative px-8 py-16 md:px-16 md:py-24">
              <div className="max-w-3xl mx-auto text-center space-y-8">
                <motion.div
                  initial={{ scale: 0.8, opacity: 0 }}
                  animate={{ scale: 1, opacity: 1 }}
                  transition={{ delay: 0.2, type: 'spring', stiffness: 200 }}
                  className="relative w-24 h-24 mx-auto"
                >
                  <div className="absolute inset-0 bg-cyan-500/20 rounded-3xl blur-xl animate-pulse" />
                  <div className="relative w-full h-full bg-gradient-to-br from-cyan-500/20 to-blue-500/10 rounded-3xl border border-cyan-500/20 flex items-center justify-center backdrop-blur-sm">
                    <Users className="w-12 h-12 text-cyan-400" aria-hidden="true" />
                  </div>
                </motion.div>

                <div className="space-y-4">
                  <motion.h3
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: 0.3 }}
                    className="text-4xl md:text-6xl font-black text-white uppercase tracking-tighter italic"
                  >
                    {t('standings.coming_soon')}
                  </motion.h3>
                  <motion.p
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ delay: 0.4 }}
                    className="text-base md:text-lg text-zinc-400 max-w-xl mx-auto leading-relaxed"
                  >
                    {t('standings.coming_soon_desc')}
                  </motion.p>
                </div>
              </div>
            </div>
          </motion.div>

          {/* Division Cards with Skeleton Tables */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            {DIVISIONS.map((div, i) => (
              <motion.div
                key={div.name}
                initial={{ opacity: 0, y: 20 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.5 + i * 0.1 }}
                className="bg-zinc-900/50 border border-zinc-800 rounded-2xl overflow-hidden"
              >
                {/* Division Header */}
                <div className="px-5 py-4 border-b border-zinc-800 flex items-center gap-3">
                  <div className={`h-1 w-8 rounded-full bg-gradient-to-r ${div.color}`} />
                  <span className="text-sm font-black text-white uppercase tracking-widest">{div.name}</span>
                  <span className={`ml-auto text-[9px] font-bold uppercase tracking-widest px-2 py-0.5 rounded-full border ${div.badge}`}>{t('standings.division_label')}</span>
                </div>

                {/* Skeleton table header */}
                <div className="px-4 py-2 flex items-center gap-3 text-[9px] font-black text-zinc-600 uppercase tracking-widest">
                  <span className="w-5">#</span>
                  <span className="flex-1">{t('standings.col_team')}</span>
                  <span className="w-6 text-center">W</span>
                  <span className="w-6 text-center">L</span>
                  <span className="w-8 text-center">PTS</span>
                </div>

                {/* Skeleton rows */}
                {[1, 2, 3, 4].map((rank, j) => (
                  <motion.div
                    key={rank}
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ delay: 0.6 + i * 0.1 + j * 0.05 }}
                    className="flex items-center gap-3 px-4 py-2.5 border-t border-zinc-800/30"
                  >
                    <span className={`text-xs font-black w-5 ${rank === 1 ? 'text-yellow-500/40' : 'text-zinc-700'}`}>{rank}</span>
                    <div className="flex items-center gap-2 flex-1">
                      <div className="w-6 h-6 rounded-md bg-zinc-800 border border-zinc-700/30" />
                      <div className="w-20 h-2.5 bg-zinc-800 rounded" />
                    </div>
                    <div className="w-6 text-center"><div className="w-4 h-2.5 bg-zinc-800 rounded mx-auto" /></div>
                    <div className="w-6 text-center"><div className="w-4 h-2.5 bg-zinc-800 rounded mx-auto" /></div>
                    <div className="w-8 text-center"><div className="w-5 h-2.5 bg-zinc-800 rounded mx-auto" /></div>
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
