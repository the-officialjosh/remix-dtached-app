import React from 'react';
import { cn } from '../../lib/utils';
import type { Game } from '../../types';

const GameRow = ({ game }: { game: Game; key?: React.Key }) => {
  const isLive = game.status.toUpperCase() === 'LIVE';
  const isFinished = ['FINAL', 'FINISHED'].includes(game.status.toUpperCase());

  return (
    <div className={cn(
      "px-6 py-5 border-b border-zinc-800/40 last:border-0 transition-colors",
      isLive ? "bg-red-500/[0.03] hover:bg-red-500/[0.05]" : "hover:bg-zinc-800/20"
    )}>
      <div className="flex items-center justify-between">
        {/* Home Team */}
        <div className="flex-1 text-right flex items-center justify-end gap-3">
          <div>
            <p className="text-sm font-bold text-white">{game.homeTeam}</p>
            {isLive && <p className="text-[10px] text-zinc-500">Home</p>}
          </div>
          <div className="w-8 h-8 rounded-lg bg-zinc-800 border border-zinc-700/50 flex items-center justify-center text-[10px] font-black text-zinc-400">
            {game.homeTeam?.[0] || 'H'}
          </div>
        </div>

        {/* Score / Time */}
        <div className="px-6 md:px-10 flex flex-col items-center gap-1.5 min-w-[100px]">
          {isLive ? (
            <>
              <div className="flex items-center gap-3">
                <span className="text-2xl font-mono font-black text-white">{game.homeScore}</span>
                <span className="text-zinc-700 font-bold">–</span>
                <span className="text-2xl font-mono font-black text-white">{game.awayScore}</span>
              </div>
              <div className="flex items-center gap-1.5 px-2.5 py-0.5 bg-red-500/10 border border-red-500/20 rounded-full">
                <span className="w-1.5 h-1.5 bg-red-500 rounded-full animate-pulse" />
                <span className="text-[8px] font-black text-red-400 uppercase tracking-widest">Live</span>
              </div>
            </>
          ) : isFinished ? (
            <>
              <div className="flex items-center gap-3">
                <span className="text-xl font-mono font-black text-zinc-400">{game.homeScore}</span>
                <span className="text-zinc-700 font-bold">–</span>
                <span className="text-xl font-mono font-black text-zinc-400">{game.awayScore}</span>
              </div>
              <span className="text-[8px] font-bold text-zinc-600 uppercase tracking-widest">Final</span>
            </>
          ) : (
            <div className="flex flex-col items-center gap-1">
              <span className="text-sm font-mono font-bold text-white">
                {new Date(game.startTime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
              </span>
              <span className="text-[8px] font-bold text-yellow-500 uppercase tracking-widest bg-yellow-500/10 px-2 py-0.5 rounded-full border border-yellow-500/20">
                {game.field}
              </span>
            </div>
          )}
        </div>

        {/* Away Team */}
        <div className="flex-1 text-left flex items-center gap-3">
          <div className="w-8 h-8 rounded-lg bg-zinc-800 border border-zinc-700/50 flex items-center justify-center text-[10px] font-black text-zinc-400">
            {game.awayTeam?.[0] || 'A'}
          </div>
          <div>
            <p className="text-sm font-bold text-white">{game.awayTeam}</p>
            {isLive && <p className="text-[10px] text-zinc-500">Away</p>}
          </div>
        </div>
      </div>
    </div>
  );
};

export default GameRow;
