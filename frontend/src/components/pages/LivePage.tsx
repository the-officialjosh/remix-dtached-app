import React from 'react';
import { Play, Radio, Calendar, Clock } from 'lucide-react';
import { motion } from 'motion/react';
import type { Game } from '../../types';
import FieldMap from '../game/FieldMap';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';

interface LivePageProps {
  games: Game[];
  tournamentType: '7v7' | 'Flag';
}

export default function LivePage({ games, tournamentType }: LivePageProps) {
  const { t } = useLanguage();
  const flags = useFeatureFlags();

  // Coming-soon state when flag is off
  if (!flags.livestream) {
    return (
      <div className="space-y-12">
        <div>
          <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('live.title')}</h2>
        </div>
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          className="relative bg-zinc-900/50 border border-zinc-800 rounded-3xl p-12 md:p-20 text-center overflow-hidden"
        >
          <div className="absolute inset-0 bg-gradient-to-br from-red-500/5 via-transparent to-orange-500/5" />
          <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-red-500/30 to-transparent" />
          <div className="relative space-y-6">
            <div className="w-20 h-20 mx-auto bg-zinc-800/80 rounded-3xl flex items-center justify-center border border-zinc-700/50">
              <Radio className="w-10 h-10 text-red-400/60" />
            </div>
            <h3 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic">
              {t('live.coming_soon')}
            </h3>
            <p className="text-sm md:text-base text-zinc-500 max-w-lg mx-auto leading-relaxed">
              {t('live.coming_soon_desc')}
            </p>

            {/* Skeleton livestream preview */}
            <div className="max-w-md mx-auto mt-8 space-y-4">
              <motion.div
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ delay: 0.4 }}
                className="aspect-video rounded-2xl bg-zinc-800/30 border border-zinc-800/50 flex items-center justify-center relative overflow-hidden"
              >
                <div className="absolute top-3 left-3 flex items-center gap-2">
                  <div className="w-2 h-2 bg-red-500/30 rounded-full" />
                  <span className="text-[9px] font-bold text-zinc-700 uppercase tracking-widest">Live</span>
                </div>
                <div className="w-14 h-14 rounded-full bg-zinc-800 border border-zinc-700/50 flex items-center justify-center">
                  <Play className="w-6 h-6 text-zinc-700 ml-0.5" />
                </div>
              </motion.div>
              <div className="flex gap-3">
                {[1, 2].map(i => (
                  <motion.div
                    key={i}
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ delay: 0.5 + i * 0.1 }}
                    className="flex-1 aspect-video rounded-xl bg-zinc-800/20 border border-zinc-800/50 flex items-center justify-center"
                  >
                    <Play className="w-4 h-4 text-zinc-800" />
                  </motion.div>
                ))}
              </div>
            </div>
          </div>
        </motion.div>
      </div>
    );
  }

  return (
    <div className="space-y-12">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-8">
        {games.filter(g => g.status === 'live').map((game) => (
          <div key={game.id} className="space-y-4">
            <div className="aspect-video w-full bg-zinc-900 rounded-3xl overflow-hidden border border-zinc-800 relative group">
              <div className="absolute inset-0 flex items-center justify-center">
                <div className="text-center space-y-6">
                  <div className="relative">
                    <div className="absolute inset-0 bg-yellow-500 blur-2xl opacity-20 animate-pulse" />
                    <button className="relative w-20 h-20 bg-yellow-500 rounded-full flex items-center justify-center hover:scale-110 transition-transform group">
                      <Play className="w-8 h-8 text-black fill-current ml-1" />
                    </button>
                  </div>
                  <div>
                    <h3 className="text-xl font-bold text-white tracking-tight">{game.field} {t('live.livestream')}</h3>
                    <p className="text-zinc-500 text-sm">{game.home_team} vs {game.away_team}</p>
                  </div>
                </div>
              </div>
              
              <div className="absolute top-6 left-6 flex items-center gap-3">
                <div className="px-3 py-1 bg-red-500 text-white text-[10px] font-black uppercase tracking-widest rounded flex items-center gap-2">
                  <span className="w-1.5 h-1.5 bg-white rounded-full animate-pulse" />
                  Live
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>

      {games.filter(g => g.status === 'live').length === 0 && (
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
        <FieldMap tournamentType={tournamentType} activeField={games.find(g => g.status === 'live')?.field} />
      </div>
    </div>
  );
}
