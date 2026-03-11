import React from 'react';
import { Calendar, Clock, MapPin, Flag, Users, Trophy } from 'lucide-react';
import { motion } from 'motion/react';
import type { Game } from '../../types';
import FieldMap from '../game/FieldMap';
import GameRow from '../game/GameRow';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';

interface SchedulePageProps {
  games: Game[];
  tournamentType: '7v7' | 'Flag';
}

export default function SchedulePage({ games, tournamentType }: SchedulePageProps) {
  const { t } = useLanguage();
  const flags = useFeatureFlags();
  const hasGames = flags.schedule && games.length > 0;

  // Sample time slots for skeleton
  const SKELETON_SLOTS = [
    { time: '8:00 AM', field: 'Field 1', teams: 2 },
    { time: '9:15 AM', field: 'Field 2', teams: 2 },
    { time: '10:30 AM', field: 'Field 1', teams: 2 },
    { time: '11:45 AM', field: 'Field 3', teams: 2 },
    { time: '1:00 PM', field: 'Field 2', teams: 2 },
  ];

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
        <div className="space-y-8">
          {/* Hero Empty State Card */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            className="relative bg-zinc-900/50 border border-zinc-800 rounded-3xl p-10 md:p-16 text-center overflow-hidden"
          >
            <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/5 via-transparent to-cyan-500/5" />
            <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-yellow-500/30 to-transparent" />
            <div className="relative space-y-6">
              <div className="w-20 h-20 mx-auto bg-zinc-800/80 rounded-3xl flex items-center justify-center border border-zinc-700/50">
                <Calendar className="w-10 h-10 text-yellow-500/60" />
              </div>
              <h3 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic">
                {t('schedule.coming_soon')}
              </h3>
              <p className="text-sm md:text-base text-zinc-500 max-w-lg mx-auto leading-relaxed">
                {t('schedule.coming_soon_desc')}
              </p>
            </div>
          </motion.div>

          {/* Event Info Cards */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.15 }}
            className="grid grid-cols-1 md:grid-cols-3 gap-4"
          >
            <div className="bg-zinc-900/40 border border-zinc-800 rounded-2xl p-6 flex items-center gap-4">
              <div className="w-12 h-12 bg-yellow-500/10 rounded-xl flex items-center justify-center shrink-0">
                <Calendar className="w-6 h-6 text-yellow-500" />
              </div>
              <div>
                <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('schedule.event_date')}</p>
                <p className="text-sm font-black text-white mt-0.5">June 28–29, 2026</p>
              </div>
            </div>
            <div className="bg-zinc-900/40 border border-zinc-800 rounded-2xl p-6 flex items-center gap-4">
              <div className="w-12 h-12 bg-cyan-500/10 rounded-xl flex items-center justify-center shrink-0">
                <MapPin className="w-6 h-6 text-cyan-400" />
              </div>
              <div>
                <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('schedule.venue')}</p>
                <p className="text-sm font-black text-white mt-0.5">Montréal, QC</p>
              </div>
            </div>
            <div className="bg-zinc-900/40 border border-zinc-800 rounded-2xl p-6 flex items-center gap-4">
              <div className="w-12 h-12 bg-green-500/10 rounded-xl flex items-center justify-center shrink-0">
                <Flag className="w-6 h-6 text-green-400" />
              </div>
              <div>
                <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('schedule.format')}</p>
                <p className="text-sm font-black text-white mt-0.5">{t('schedule.format_detail')}</p>
              </div>
            </div>
          </motion.div>

          {/* Skeleton Schedule Preview */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.3 }}
            className="max-w-3xl mx-auto"
          >
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-sm font-bold text-zinc-500 uppercase tracking-widest">{t('schedule.preview')}</h3>
              <span className="text-[9px] font-bold text-zinc-600 uppercase tracking-widest bg-zinc-800/50 px-3 py-1 rounded-full">{t('schedule.sample')}</span>
            </div>

            <div className="bg-zinc-900/30 border border-zinc-800 rounded-2xl overflow-hidden">
              {/* Day Header */}
              <div className="px-5 py-3 bg-zinc-800/30 border-b border-zinc-800 flex items-center gap-3">
                <Calendar className="w-4 h-4 text-yellow-500/50" />
                <span className="text-xs font-black text-zinc-400 uppercase tracking-widest">{t('schedule.day_one')}</span>
                <span className="text-[10px] text-zinc-600 ml-auto">5 {t('schedule.games_label')}</span>
              </div>

              {/* Skeleton Game Rows */}
              {SKELETON_SLOTS.map((slot, i) => (
                <motion.div
                  key={i}
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  transition={{ delay: 0.4 + i * 0.08 }}
                  className="flex items-center gap-4 px-5 py-4 border-b border-zinc-800/50 last:border-0"
                >
                  {/* Time */}
                  <div className="w-16 shrink-0">
                    <div className="flex items-center gap-1.5">
                      <Clock className="w-3 h-3 text-zinc-700" />
                      <span className="text-[11px] font-mono text-zinc-600">{slot.time}</span>
                    </div>
                  </div>

                  {/* Teams */}
                  <div className="flex-1 flex items-center justify-center gap-3">
                    <div className="flex items-center gap-2">
                      <div className="w-6 h-6 rounded-lg bg-zinc-800 border border-zinc-700/50" />
                      <div className="w-20 h-3 bg-zinc-800 rounded" />
                    </div>
                    <span className="text-zinc-700 font-black text-[10px] uppercase tracking-widest">vs</span>
                    <div className="flex items-center gap-2">
                      <div className="w-20 h-3 bg-zinc-800 rounded" />
                      <div className="w-6 h-6 rounded-lg bg-zinc-800 border border-zinc-700/50" />
                    </div>
                  </div>

                  {/* Field Badge */}
                  <div className="shrink-0">
                    <span className="text-[9px] font-bold text-zinc-600 uppercase tracking-widest bg-zinc-800/60 px-2 py-1 rounded-md border border-zinc-700/30">
                      {slot.field}
                    </span>
                  </div>
                </motion.div>
              ))}
            </div>
          </motion.div>
        </div>
      )}
    </div>
  );
}
