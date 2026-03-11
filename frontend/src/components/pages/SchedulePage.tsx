import React from 'react';
import { Calendar, Clock } from 'lucide-react';
import { motion } from 'motion/react';
import type { Game } from '../../types';
import FieldMap from '../game/FieldMap';
import GameRow from '../game/GameRow';
import { useLanguage } from '../../lib/LanguageContext';

interface SchedulePageProps {
  games: Game[];
  tournamentType: '7v7' | 'Flag';
}

export default function SchedulePage({ games, tournamentType }: SchedulePageProps) {
  const { t } = useLanguage();
  const hasGames = games.length > 0;

  return (
    <div className="space-y-12">
      <div>
        <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('schedule.title')}</h2>
      </div>

      {hasGames ? (
        <>
          <div className="space-y-6">
            <h3 className="text-sm font-bold text-white uppercase tracking-widest border-b border-zinc-800 pb-2">{t('schedule.field_map')}</h3>
            <FieldMap tournamentType={tournamentType} activeField={games.find(g => g.status === 'live')?.field} />
          </div>

          <div className="max-w-3xl mx-auto space-y-6">
            <h3 className="text-sm font-bold text-white uppercase tracking-widest border-b border-zinc-800 pb-2">{t('schedule.upcoming')}</h3>
            <div className="bg-zinc-900 border border-zinc-800 rounded-3xl overflow-hidden shadow-2xl">
              {games.map((game) => (
                <GameRow key={game.id} game={game} />
              ))}
            </div>
          </div>
        </>
      ) : (
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          className="relative bg-zinc-900/50 border border-zinc-800 rounded-3xl p-12 md:p-20 text-center overflow-hidden"
        >
          <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/3 via-transparent to-cyan-500/3" />
          <div className="relative space-y-6">
            <div className="w-20 h-20 mx-auto bg-zinc-800 rounded-3xl flex items-center justify-center">
              <Calendar className="w-10 h-10 text-yellow-500/50" />
            </div>
            <h3 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic">
              {t('schedule.coming_soon')}
            </h3>
            <p className="text-sm md:text-base text-zinc-500 max-w-lg mx-auto leading-relaxed">
              {t('schedule.coming_soon_desc')}
            </p>

            {/* Decorative schedule skeleton */}
            <div className="max-w-md mx-auto mt-8 space-y-3">
              {[...Array(3)].map((_, i) => (
                <motion.div
                  key={i}
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  transition={{ delay: 0.4 + i * 0.1 }}
                  className="flex items-center justify-between p-4 bg-zinc-800/20 border border-zinc-800/50 rounded-xl"
                >
                  <div className="flex items-center gap-3">
                    <Clock className="w-4 h-4 text-zinc-700" />
                    <div className="w-16 h-3 bg-zinc-800 rounded" />
                  </div>
                  <div className="flex items-center gap-3">
                    <div className="w-20 h-3 bg-zinc-800 rounded" />
                    <span className="text-zinc-700 font-bold text-xs">vs</span>
                    <div className="w-20 h-3 bg-zinc-800 rounded" />
                  </div>
                  <div className="w-12 h-3 bg-zinc-800 rounded" />
                </motion.div>
              ))}
            </div>
          </div>
        </motion.div>
      )}
    </div>
  );
}
