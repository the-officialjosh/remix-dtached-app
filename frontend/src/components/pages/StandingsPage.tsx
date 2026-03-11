import React from 'react';
import { Trophy, ArrowRight } from 'lucide-react';
import { motion } from 'motion/react';
import type { TeamStandings } from '../../types';
import StandingsTable from '../team/StandingsTable';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';

interface StandingsPageProps {
  teams: TeamStandings[];
  onTeamClick: (team: TeamStandings) => void;
}

export default function StandingsPage({ teams, onTeamClick }: StandingsPageProps) {
  const { t } = useLanguage();
  const flags = useFeatureFlags();
  const hasTeams = flags.standings && teams.length > 0;

  return (
    <div className="space-y-12">
      <div>
        <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('standings.title')}</h2>
        <p className="text-zinc-500 font-medium">{t('standings.subtitle')}</p>
      </div>

      {hasTeams ? (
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
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          className="relative bg-zinc-900/50 border border-zinc-800 rounded-3xl p-12 md:p-20 text-center overflow-hidden"
        >
          <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/3 via-transparent to-cyan-500/3" />
          <div className="absolute inset-0 bg-[radial-gradient(circle_at_top_right,_rgba(234,179,8,0.06),_transparent_50%)]" />
          <div className="relative space-y-6">
            <div className="w-20 h-20 mx-auto bg-zinc-800 rounded-3xl flex items-center justify-center">
              <Trophy className="w-10 h-10 text-yellow-500/50" />
            </div>
            <h3 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic">
              {t('standings.coming_soon')}
            </h3>
            <p className="text-sm md:text-base text-zinc-500 max-w-lg mx-auto leading-relaxed">
              {t('standings.coming_soon_desc')}
            </p>

            {/* Decorative table skeleton */}
            <div className="max-w-md mx-auto mt-8 space-y-2">
              {[...Array(4)].map((_, i) => (
                <motion.div
                  key={i}
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  transition={{ delay: 0.4 + i * 0.1 }}
                  className="flex items-center gap-3 p-3 bg-zinc-800/20 border border-zinc-800/50 rounded-xl"
                >
                  <div className="w-6 text-center text-zinc-700 font-black italic text-sm">{i + 1}</div>
                  <div className="w-8 h-8 bg-zinc-800 rounded-lg" />
                  <div className="flex-1">
                    <div className="w-24 h-3 bg-zinc-800 rounded" />
                  </div>
                  <div className="flex gap-4">
                    <div className="w-8 h-3 bg-zinc-800 rounded" />
                    <div className="w-8 h-3 bg-zinc-800 rounded" />
                    <div className="w-8 h-3 bg-zinc-800 rounded" />
                  </div>
                </motion.div>
              ))}
            </div>

            <a
              href="/events"
              className="inline-flex items-center gap-2 px-6 py-3 bg-yellow-500/10 border border-yellow-500/30 text-yellow-500 font-bold uppercase tracking-widest text-xs rounded-xl hover:bg-yellow-500/20 transition-all mt-6"
            >
              {t('leaderboard.register_now')} <ArrowRight className="w-3.5 h-3.5" />
            </a>
          </div>
        </motion.div>
      )}
    </div>
  );
}
