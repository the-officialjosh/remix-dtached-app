import React from 'react';
import { Trophy, Zap, Shield, Star, Search, ArrowRight } from 'lucide-react';
import { motion } from 'motion/react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import type { Player, TeamStandings } from '../../types';

interface LeaderboardPageProps {
  players: Player[];
  teams: TeamStandings[];
  expandedCategories: Record<string, boolean>;
  toggleCategory: (key: string) => void;
  onPlayerClick: (player: Player) => void;
  onTeamClick: (team: TeamStandings) => void;
}

export default function LeaderboardPage({
  players, teams, expandedCategories, toggleCategory, onPlayerClick, onTeamClick
}: LeaderboardPageProps) {
  const { t } = useLanguage();
  const flags = useFeatureFlags();
  const hasData = flags.leaderboard && players.length > 0;

  if (!hasData) {
    return (
      <div className="space-y-16">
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
            <h2 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic">
              {t('leaderboard.coming_soon') || t('home.leaderboard.coming_soon')}
            </h2>
            <p className="text-sm md:text-base text-zinc-500 max-w-lg mx-auto leading-relaxed">
              {t('leaderboard.coming_soon_desc') || t('home.leaderboard.coming_soon_desc')}
            </p>

            {/* Decorative stat preview */}
            <div className="grid grid-cols-3 md:grid-cols-6 gap-3 max-w-2xl mx-auto mt-8">
              {[
                { label: t('leaderboard.passing'), icon: Zap, color: 'text-blue-400/30' },
                { label: t('leaderboard.receiving'), icon: Zap, color: 'text-yellow-400/30' },
                { label: t('leaderboard.touchdowns'), icon: Trophy, color: 'text-amber-400/30' },
                { label: t('leaderboard.receptions'), icon: Star, color: 'text-pink-400/30' },
                { label: t('leaderboard.interceptions'), icon: Shield, color: 'text-purple-400/30' },
                { label: t('leaderboard.sacks'), icon: Zap, color: 'text-red-400/30' },
              ].map((cat, i) => (
                <motion.div
                  key={i}
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: 0.3 + i * 0.08 }}
                  className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-3 text-center"
                >
                  <cat.icon className={cn("w-5 h-5 mx-auto mb-1", cat.color)} />
                  <p className="text-[7px] font-black uppercase tracking-widest text-zinc-600">{cat.label}</p>
                  <p className="text-lg font-mono font-black text-zinc-700 mt-1">—</p>
                </motion.div>
              ))}
            </div>

            <a
              href="/events"
              className="inline-flex items-center gap-2 px-6 py-3 bg-yellow-500/10 border border-yellow-500/30 text-yellow-500 font-bold uppercase tracking-widest text-xs rounded-xl hover:bg-yellow-500/20 transition-all mt-6"
            >
              {t('leaderboard.register_now') || t('home.leaderboard.register_team')} <ArrowRight className="w-3.5 h-3.5" />
            </a>
          </div>
        </motion.div>
      </div>
    );
  }

  return (
    <div className="space-y-16">
      {/* Hero Section: Category Leaders */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
        {[
          { label: t('leaderboard.passing'), key: 'total_pass_yards', icon: Zap, color: 'text-blue-400' },
          { label: t('leaderboard.receiving'), key: 'total_yards', icon: Zap, color: 'text-yellow-400' },
          { label: t('leaderboard.touchdowns'), key: 'total_touchdowns', icon: Trophy, color: 'text-amber-400' },
          { label: t('leaderboard.receptions'), key: 'total_catches', icon: Star, color: 'text-pink-400' },
          { label: t('leaderboard.interceptions'), key: 'total_interceptions', icon: Shield, color: 'text-purple-400' },
          { label: t('leaderboard.sacks'), key: 'total_sacks', icon: Zap, color: 'text-red-400' },
        ].map((cat) => {
          const leader = [...players].sort((a, b) => (b[cat.key as keyof Player] as number || 0) - (a[cat.key as keyof Player] as number || 0))[0];
          return (
            <div 
              key={cat.key}
              onClick={() => leader && onPlayerClick(leader)}
              className="bg-zinc-900 border border-zinc-800 rounded-2xl p-4 hover:border-yellow-500/50 transition-all cursor-pointer group relative overflow-hidden"
            >
              <div className="absolute top-0 right-0 p-2 opacity-10 group-hover:opacity-20 transition-opacity">
                <cat.icon className="w-12 h-12" />
              </div>
              <p className="text-[8px] font-black uppercase tracking-[0.2em] text-zinc-500 mb-2">{cat.label}</p>
              {leader ? (
                <div className="flex items-center gap-2 relative z-10">
                  <div className="w-8 h-8 rounded-lg overflow-hidden border border-zinc-800">
                    <img src={leader.photo || `https://picsum.photos/seed/${leader.id}/100/100`} className="w-full h-full object-cover" />
                  </div>
                  <div>
                    <p className="text-[10px] font-black text-white italic uppercase tracking-tighter truncate w-16">{leader.name}</p>
                    <p className={cn("text-lg font-mono font-black", cat.color)}>{leader[cat.key as keyof Player] as number || 0}</p>
                  </div>
                </div>
              ) : (
                <p className="text-zinc-600 italic text-[8px]">{t('leaderboard.no_data')}</p>
              )}
            </div>
          );
        })}
      </div>

      {/* Categorized Leaderboard Sections */}
      <div className="space-y-8">
        <div className="flex items-center justify-between">
          <h2 className="text-4xl font-black text-white tracking-tighter italic uppercase">{t('leaderboard.stat_leaders')}</h2>
          <div className="flex gap-2">
            <div className="px-4 py-2 bg-zinc-900 rounded-full border border-zinc-800 flex items-center gap-2">
              <Search className="w-4 h-4 text-zinc-500" />
              <input 
                type="text" 
                placeholder={t('leaderboard.search')} 
                className="bg-transparent border-none outline-none text-xs text-white w-32 md:w-48" 
              />
            </div>
          </div>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-2 gap-8">
          {[
            { title: t('leaderboard.passing_leaders'), key: 'total_pass_yards', icon: Zap, isQB: true },
            { title: t('leaderboard.receiving_leaders'), key: 'total_yards', icon: Zap },
            { title: t('leaderboard.touchdown_leaders'), key: 'total_touchdowns', icon: Trophy },
            { title: t('leaderboard.reception_leaders'), key: 'total_catches', icon: Star },
            { title: t('leaderboard.interception_leaders'), key: 'total_interceptions', icon: Shield },
            { title: t('leaderboard.sacks_leaders'), key: 'total_sacks', icon: Zap },
          ].map((category) => {
            const isExpanded = expandedCategories[category.key];
            const displayedPlayers = [...players]
              .sort((a, b) => (b[category.key as keyof Player] as number || 0) - (a[category.key as keyof Player] as number || 0))
              .slice(0, isExpanded ? 20 : 3);

            return (
              <div key={category.key} className="bg-zinc-900/50 rounded-3xl border border-zinc-800 overflow-hidden shadow-xl">
                <div className="p-6 border-b border-zinc-800 flex items-center justify-between bg-zinc-800/20">
                  <h3 className="text-lg font-bold text-white flex items-center gap-2 uppercase tracking-tighter italic">
                    <category.icon className="w-5 h-5 text-yellow-500" />
                    {category.title}
                  </h3>
                  <button 
                    onClick={() => toggleCategory(category.key)}
                    className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.2em] hover:text-yellow-400 transition-colors"
                  >
                    {isExpanded ? t('leaderboard.show_less') : t('leaderboard.view_all')}
                  </button>
                </div>
                <div className="divide-y divide-zinc-800">
                  {displayedPlayers.map((player, idx) => {
                    const cmpPct = player.total_pass_attempts ? Math.round((player.total_pass_completions || 0) / player.total_pass_attempts * 100) : 0;
                    return (
                      <div 
                        key={player.id} 
                        className="p-4 flex items-center justify-between hover:bg-zinc-800/30 transition-colors group cursor-pointer" 
                        onClick={() => onPlayerClick(player)}
                      >
                        <div className="flex items-center gap-4">
                          <span className="text-xl font-black text-zinc-800 italic w-6">{idx + 1 < 10 ? `0${idx + 1}` : idx + 1}</span>
                          <div className="w-10 h-10 rounded-full overflow-hidden border border-zinc-800 group-hover:border-yellow-500/50 transition-all">
                            <img 
                              src={player.photo || `https://picsum.photos/seed/${player.id}/100/100`} 
                              alt={player.name}
                              className="w-full h-full object-cover grayscale group-hover:grayscale-0 transition-all"
                              referrerPolicy="no-referrer"
                            />
                          </div>
                          <div>
                            <p className="font-bold text-white group-hover:text-yellow-400 transition-colors">{player.name}</p>
                            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">{player.team_name}</p>
                          </div>
                        </div>
                        <div className="text-right">
                          <div className="font-mono text-lg font-black text-yellow-400">
                            {player[category.key as keyof Player] as number || 0}
                          </div>
                          {category.isQB && (
                            <p className="text-[9px] text-zinc-500 font-bold uppercase">
                              {player.total_pass_completions}/{player.total_pass_attempts} • {cmpPct}%
                            </p>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Team Rankings / Seeds */}
      {teams.length > 0 && (
        <div className="space-y-6">
          <div className="flex items-center justify-between border-b border-zinc-800 pb-2">
            <h3 className="text-sm font-bold text-white uppercase tracking-widest">{t('leaderboard.team_rankings')}</h3>
            <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest">{t('leaderboard.sorted_by')}</span>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {[...teams]
              .sort((a, b) => b.pts - a.pts || b.pd - a.pd)
              .map((team, idx) => (
                <motion.div 
                  key={team.id}
                  initial={{ opacity: 0, y: 20 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: idx * 0.05 }}
                  onClick={() => onTeamClick(team)}
                  className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 hover:border-yellow-500/50 transition-all cursor-pointer group relative overflow-hidden"
                >
                  <div className="absolute top-0 right-0 p-6 opacity-5 group-hover:opacity-10 transition-opacity">
                    <Trophy className="w-24 h-24" />
                  </div>
                  
                  <div className="flex items-start justify-between mb-6">
                    <div className="flex items-center gap-4">
                      <div className="w-12 h-12 bg-zinc-800 rounded-2xl flex items-center justify-center text-xl font-black text-white border border-zinc-700 group-hover:border-yellow-500/50 transition-all">
                        {team.name[0]}
                      </div>
                      <div>
                        <h4 className="text-lg font-black text-white italic uppercase tracking-tighter">{team.name}</h4>
                        <p className="text-[10px] text-yellow-500 font-bold uppercase tracking-widest">{team.division} {t('home.rankings.division')}</p>
                      </div>
                    </div>
                    <div className="text-right">
                      <p className="text-2xl font-black text-zinc-800 italic group-hover:text-yellow-500/20 transition-colors">
                        {idx + 1}{idx === 0 ? 'st' : idx === 1 ? 'nd' : idx === 2 ? 'rd' : 'th'}
                      </p>
                    </div>
                  </div>

                  <div className="grid grid-cols-3 gap-2">
                    <div className="bg-zinc-800/50 p-3 rounded-xl border border-zinc-700/50 text-center">
                      <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">{t('leaderboard.record')}</p>
                      <p className="text-sm font-mono text-white font-bold">{team.wins}-{team.losses}</p>
                    </div>
                    <div className="bg-zinc-800/50 p-3 rounded-xl border border-zinc-700/50 text-center">
                      <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">{t('leaderboard.pts')}</p>
                      <p className="text-sm font-mono text-yellow-400 font-bold">{team.pf}</p>
                    </div>
                    <div className="bg-zinc-800/50 p-3 rounded-xl border border-zinc-700/50 text-center">
                      <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">{t('leaderboard.allowed')}</p>
                      <p className="text-sm font-mono text-red-400 font-bold">{team.pa}</p>
                    </div>
                  </div>
                </motion.div>
              ))}
          </div>
        </div>
      )}
    </div>
  );
}
