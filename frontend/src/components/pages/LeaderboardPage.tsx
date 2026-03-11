import React from 'react';
import { Trophy, Zap, Shield, Star, Search, ArrowRight, TrendingUp, Target } from 'lucide-react';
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
    const STAT_CATEGORIES = [
      { label: t('leaderboard.passing'), icon: Zap, accent: 'from-blue-500 to-cyan-400', glow: 'shadow-blue-500/20', text: 'text-blue-400' },
      { label: t('leaderboard.receiving'), icon: TrendingUp, accent: 'from-yellow-500 to-amber-400', glow: 'shadow-yellow-500/20', text: 'text-yellow-400' },
      { label: t('leaderboard.touchdowns'), icon: Trophy, accent: 'from-amber-500 to-orange-400', glow: 'shadow-amber-500/20', text: 'text-amber-400' },
      { label: t('leaderboard.receptions'), icon: Star, accent: 'from-pink-500 to-rose-400', glow: 'shadow-pink-500/20', text: 'text-pink-400' },
      { label: t('leaderboard.interceptions'), icon: Shield, accent: 'from-purple-500 to-violet-400', glow: 'shadow-purple-500/20', text: 'text-purple-400' },
      { label: t('leaderboard.sacks'), icon: Target, accent: 'from-red-500 to-rose-400', glow: 'shadow-red-500/20', text: 'text-red-400' },
    ];

    return (
      <div className="space-y-10">
        {/* Hero */}
        <motion.div
          initial={{ opacity: 0, y: 30 }}
          animate={{ opacity: 1, y: 0 }}
          className="relative overflow-hidden rounded-[2rem] border border-zinc-800"
        >
          {/* Background layers */}
          <div className="absolute inset-0 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" />
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(234,179,8,0.08),_transparent_60%)]" />
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_right,_rgba(168,85,247,0.05),_transparent_60%)]" />
          <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-yellow-500/40 to-transparent" />
          
          {/* Floating orbs */}
          <div className="absolute top-20 right-20 w-64 h-64 bg-yellow-500/5 rounded-full blur-[100px] animate-pulse" />
          <div className="absolute bottom-10 left-10 w-48 h-48 bg-purple-500/5 rounded-full blur-[80px] animate-pulse" style={{ animationDelay: '1s' }} />

          <div className="relative px-8 py-16 md:px-16 md:py-24">
            <div className="max-w-3xl mx-auto text-center space-y-8">
              {/* Trophy with glow */}
              <motion.div
                initial={{ scale: 0.8, opacity: 0 }}
                animate={{ scale: 1, opacity: 1 }}
                transition={{ delay: 0.2, type: 'spring', stiffness: 200 }}
                className="relative w-24 h-24 mx-auto"
              >
                <div className="absolute inset-0 bg-yellow-500/20 rounded-3xl blur-xl animate-pulse" />
                <div className="relative w-full h-full bg-gradient-to-br from-yellow-500/20 to-amber-500/10 rounded-3xl border border-yellow-500/20 flex items-center justify-center backdrop-blur-sm">
                  <Trophy className="w-12 h-12 text-yellow-500" />
                </div>
              </motion.div>

              <div className="space-y-4">
                <motion.h2
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: 0.3 }}
                  className="text-4xl md:text-6xl font-black text-white uppercase tracking-tighter italic"
                >
                  {t('leaderboard.coming_soon')}
                </motion.h2>
                <motion.p
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  transition={{ delay: 0.4 }}
                  className="text-base md:text-lg text-zinc-400 max-w-xl mx-auto leading-relaxed"
                >
                  {t('leaderboard.coming_soon_desc')}
                </motion.p>
              </div>
            </div>
          </div>
        </motion.div>

        {/* Stat Category Cards */}
        <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
          {STAT_CATEGORIES.map((cat, i) => (
            <motion.div
              key={i}
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.4 + i * 0.06 }}
              className={cn("group relative bg-zinc-900/60 border border-zinc-800 rounded-2xl p-4 text-center overflow-hidden hover:border-zinc-700 transition-all cursor-default", cat.glow)}
            >
              <div className={cn("absolute inset-0 opacity-0 group-hover:opacity-100 transition-opacity bg-gradient-to-br", cat.accent, "blur-[60px]")} style={{ opacity: 0.03 }} />
              <cat.icon className={cn("w-6 h-6 mx-auto mb-2", cat.text)} />
              <p className="text-[8px] font-black uppercase tracking-[0.15em] text-zinc-500 mb-2">{cat.label}</p>
              {/* Skeleton podium */}
              <div className="flex items-end justify-center gap-1 h-10 mt-2">
                <div className="w-4 h-5 bg-zinc-800 rounded-t-sm" />
                <div className="w-5 h-8 bg-zinc-800 rounded-t-sm border-t-2 border-yellow-500/20" />
                <div className="w-4 h-6 bg-zinc-800 rounded-t-sm" />
              </div>
            </motion.div>
          ))}
        </div>

        {/* Skeleton Leaderboard Table */}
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
          <div className="bg-zinc-900/30 border border-zinc-800 rounded-2xl overflow-hidden">
            {/* Header */}
            <div className="px-5 py-3 bg-zinc-800/30 border-b border-zinc-800 flex items-center gap-4">
              <span className="text-[10px] font-black text-zinc-500 uppercase tracking-widest w-8">#</span>
              <span className="text-[10px] font-black text-zinc-500 uppercase tracking-widest flex-1">Player</span>
              <span className="text-[10px] font-black text-zinc-500 uppercase tracking-widest w-16 text-center">TDs</span>
              <span className="text-[10px] font-black text-zinc-500 uppercase tracking-widest w-16 text-center">YDS</span>
            </div>
            {/* Skeleton rows */}
            {[1, 2, 3, 4, 5].map((rank, i) => (
              <motion.div
                key={rank}
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ delay: 0.8 + i * 0.06 }}
                className="flex items-center gap-4 px-5 py-3.5 border-b border-zinc-800/40 last:border-0"
              >
                <span className={cn("text-sm font-black w-8", rank <= 3 ? 'text-yellow-500/40' : 'text-zinc-700')}>{rank}</span>
                <div className="flex items-center gap-3 flex-1">
                  <div className="w-8 h-8 rounded-full bg-zinc-800 border border-zinc-700/50" />
                  <div>
                    <div className="w-24 h-3 bg-zinc-800 rounded mb-1" />
                    <div className="w-14 h-2 bg-zinc-800/60 rounded" />
                  </div>
                </div>
                <div className="w-16 text-center">
                  <div className="w-8 h-3 bg-zinc-800 rounded mx-auto" />
                </div>
                <div className="w-16 text-center">
                  <div className="w-10 h-3 bg-zinc-800 rounded mx-auto" />
                </div>
              </motion.div>
            ))}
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
          const sorted = [...players].sort((a, b) => ((b as any)[cat.key] || 0) - ((a as any)[cat.key] || 0));
          const leader = sorted[0];
          return (
            <motion.div
              key={cat.key}
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              whileHover={{ y: -4 }}
              className="bg-zinc-900 rounded-3xl border border-zinc-800 p-4 cursor-pointer hover:border-zinc-700 transition-all"
              onClick={() => leader && onPlayerClick(leader)}
            >
              <cat.icon className={cn("w-5 h-5 mb-2", cat.color)} />
              <p className="text-[8px] font-black uppercase tracking-[0.15em] text-zinc-500 mb-2">{cat.label}</p>
              {leader ? (
                <>
                  <p className="text-lg font-mono font-black text-white">{(leader as any)[cat.key] || 0}</p>
                  <p className="text-[10px] text-zinc-500 truncate">{leader.name}</p>
                </>
              ) : (
                <p className="text-lg font-mono font-black text-zinc-700">—</p>
              )}
            </motion.div>
          );
        })}
      </div>

      {/* Full Rankings */}
      {[
        { cat: t('leaderboard.passing'), key: 'total_pass_yards' },
        { cat: t('leaderboard.receiving'), key: 'total_yards' },
        { cat: t('leaderboard.touchdowns'), key: 'total_touchdowns' },
        { cat: t('leaderboard.receptions'), key: 'total_catches' },
        { cat: t('leaderboard.interceptions'), key: 'total_interceptions' },
        { cat: t('leaderboard.sacks'), key: 'total_sacks' },
      ].map((section) => {
        const isExpanded = expandedCategories[section.key] ?? false;
        const sorted = [...players].sort((a, b) => ((b as any)[section.key] || 0) - ((a as any)[section.key] || 0));
        const visiblePlayers = isExpanded ? sorted : sorted.slice(0, 3);
        
        if (sorted.every(p => !(p as any)[section.key])) return null;

        return (
          <div key={section.key} className="space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-black text-white uppercase tracking-tighter italic">{section.cat}</h3>
              {sorted.length > 3 && (
                <button 
                  onClick={() => toggleCategory(section.key)}
                  className="text-xs text-yellow-500 font-bold hover:underline"
                >
                  {isExpanded ? 'Show Less' : `See All (${sorted.length})`}
                </button>
              )}
            </div>
            <div className="bg-zinc-900 border border-zinc-800 rounded-2xl overflow-hidden">
              {visiblePlayers.map((p, idx) => (
                <div 
                  key={p.id}
                  onClick={() => onPlayerClick(p)}
                  className="flex items-center gap-4 px-5 py-3 border-b border-zinc-800 last:border-0 hover:bg-zinc-800/30 cursor-pointer transition-colors"
                >
                  <span className={cn("text-sm font-black w-6", idx < 3 ? 'text-yellow-500' : 'text-zinc-600')}>
                    {idx + 1}
                  </span>
                  <img 
                    src={p.photo || `https://picsum.photos/seed/${p.id}/100/100`} 
                    className="w-9 h-9 rounded-full object-cover border border-zinc-700"
                    alt={p.name}
                    referrerPolicy="no-referrer"
                  />
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-bold text-white truncate">{p.name}</p>
                    <p className="text-[10px] text-zinc-500">{p.team_name || 'Free Agent'} • {p.position}</p>
                  </div>
                  <p className="text-lg font-mono font-black text-yellow-500">{(p as any)[section.key] || 0}</p>
                </div>
              ))}
            </div>
          </div>
        );
      })}
    </div>
  );
}
