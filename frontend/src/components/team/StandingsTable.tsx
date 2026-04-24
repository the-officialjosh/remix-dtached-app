import React, { useState } from 'react';
import { TrendingUp, ChevronRight, ChevronDown } from 'lucide-react';
import { cn } from '../../lib/utils';
import type { TeamStandings } from '../../types';

const DIVISION_STYLES: Record<string, { accent: string; bg: string; border: string; text: string }> = {
  'Elite': { accent: 'from-yellow-500 to-amber-400', bg: 'bg-yellow-500/5', border: 'border-yellow-500/20', text: 'text-yellow-500' },
  '16U':   { accent: 'from-cyan-500 to-blue-400',    bg: 'bg-cyan-500/5',    border: 'border-cyan-500/20',    text: 'text-cyan-400'   },
  '14U':   { accent: 'from-purple-500 to-violet-400', bg: 'bg-purple-500/5',  border: 'border-purple-500/20',  text: 'text-purple-400' },
};

const StandingsTable = ({ teams, title, onTeamClick }: { teams: TeamStandings[]; title: string; onTeamClick: (t: TeamStandings) => void; key?: React.Key }) => {
  const [sortConfig, setSortConfig] = useState<{ key: keyof TeamStandings; direction: 'asc' | 'desc' }>({ key: 'pts', direction: 'desc' });
  const style = DIVISION_STYLES[title] || DIVISION_STYLES['Elite'];

  const sortedTeams = [...teams].sort((a, b) => {
    const aVal = a[sortConfig.key];
    const bVal = b[sortConfig.key];
    if (typeof aVal === 'number' && typeof bVal === 'number') {
      return sortConfig.direction === 'asc' ? aVal - bVal : bVal - aVal;
    }
    return 0;
  });

  const requestSort = (key: keyof TeamStandings) => {
    let direction: 'asc' | 'desc' = 'desc';
    if (sortConfig.key === key && sortConfig.direction === 'desc') {
      direction = 'asc';
    }
    setSortConfig({ key, direction });
  };

  const SortIcon = ({ column }: { column: keyof TeamStandings }) => {
    if (sortConfig.key !== column) return <TrendingUp className="w-2.5 h-2.5 opacity-20 ml-1 inline" />;
    return sortConfig.direction === 'asc'
      ? <ChevronDown className="w-2.5 h-2.5 rotate-180 ml-1 inline text-yellow-500" />
      : <ChevronDown className="w-2.5 h-2.5 ml-1 inline text-yellow-500" />;
  };

  const HEADER_COLS = [
    { key: 'name' as const, label: 'Team', sortable: true, align: '' },
    { key: 'gp' as const, label: 'GP', sortable: true, align: 'text-center' },
    { key: 'wins' as const, label: 'W', sortable: true, align: 'text-center' },
    { key: 'losses' as const, label: 'L', sortable: true, align: 'text-center' },
    { key: 'ties' as const, label: 'T', sortable: true, align: 'text-center' },
    { key: 'pts' as const, label: 'PTS', sortable: true, align: 'text-center' },
    { key: 'pf' as const, label: 'PF', sortable: true, align: 'text-center' },
    { key: 'pa' as const, label: 'PA', sortable: true, align: 'text-center' },
    { key: 'pd' as const, label: 'PD', sortable: true, align: 'text-center' },
  ];

  return (
    <div className="space-y-4">
      {/* Division Header */}
      <div className="flex items-center gap-3 px-1">
        <div className={cn("w-1 h-7 rounded-full bg-gradient-to-b", style.accent)} />
        <h3 className="text-xl font-black text-white italic uppercase tracking-tighter">{title} Division</h3>
        <span className={cn("text-[9px] font-bold uppercase tracking-widest px-2.5 py-0.5 rounded-full border", style.border, style.text, style.bg)}>
          {teams.length} {teams.length === 1 ? 'team' : 'teams'}
        </span>
      </div>

      {/* Table */}
      <div className="relative bg-zinc-900/60 border border-zinc-800 rounded-2xl overflow-hidden backdrop-blur-sm">
        {/* Top gradient accent */}
        <div className={cn("absolute top-0 left-0 right-0 h-px bg-gradient-to-r", style.accent, "opacity-40")} />

        {/*
          L.3 / #826 — wraps in horizontal scroll on phones with a sticky
          rank+team identity so the row stays anchored as the user pans
          the GP/W/L/T/PTS/PF/PA/PD/L5 columns to the right.
        */}
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse min-w-[760px]">
            <thead>
              <tr className="bg-zinc-800/30 border-b border-zinc-800">
                <th className="p-4 text-[10px] font-bold text-zinc-500 uppercase tracking-widest w-14 sticky left-0 bg-zinc-900/95 backdrop-blur-sm z-10">#</th>
                {HEADER_COLS.map((col, colIdx) => (
                  <th
                    key={col.key}
                    className={cn(
                      "p-4 text-[10px] font-bold text-zinc-500 uppercase tracking-widest cursor-pointer hover:text-white transition-colors select-none",
                      col.align,
                      colIdx === 0 && "sticky left-14 bg-zinc-900/95 backdrop-blur-sm z-10",
                    )}
                    onClick={() => col.sortable && requestSort(col.key)}
                  >
                    {col.label} <SortIcon column={col.key} />
                  </th>
                ))}
                <th className="p-4 text-[10px] font-bold text-zinc-500 uppercase tracking-widest text-center">L5</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-800/40">
              {sortedTeams.map((team, idx) => (
                <tr
                  key={team.id}
                  className="hover:bg-zinc-800/20 transition-colors group cursor-pointer"
                  onClick={() => onTeamClick(team)}
                >
                  {/* Rank */}
                  <td className={cn(
                    "p-4 font-mono text-sm font-bold sticky left-0 bg-zinc-900/95 backdrop-blur-sm group-hover:bg-zinc-800/95 z-10",
                    idx === 0 ? 'text-yellow-500' : idx === 1 ? 'text-zinc-300' : idx === 2 ? 'text-amber-600' : 'text-zinc-600'
                  )}>{idx + 1}</td>
                  {/* Team */}
                  <td className="p-4 sticky left-14 bg-zinc-900/95 backdrop-blur-sm group-hover:bg-zinc-800/95 z-10">
                    <div className="flex items-center gap-3">
                      <div className={cn("w-9 h-9 rounded-lg flex items-center justify-center text-xs font-black border transition-all",
                        idx === 0 ? `${style.bg} ${style.border} ${style.text}` : 'bg-zinc-800 border-zinc-700 text-white group-hover:border-zinc-600'
                      )}>
                        {team.name[0]}
                      </div>
                      <span className="font-bold text-white group-hover:text-yellow-400 transition-colors">{team.name}</span>
                    </div>
                  </td>
                  <td className="p-4 text-center font-mono text-sm text-zinc-400">{team.gp}</td>
                  <td className="p-4 text-center font-mono text-sm font-bold text-green-400">{team.wins}</td>
                  <td className="p-4 text-center font-mono text-sm font-bold text-red-400">{team.losses}</td>
                  <td className="p-4 text-center font-mono text-sm text-zinc-500">{team.ties}</td>
                  <td className="p-4 text-center font-mono text-sm font-black text-white">{team.pts}</td>
                  <td className="p-4 text-center font-mono text-sm text-zinc-400">{team.pf}</td>
                  <td className="p-4 text-center font-mono text-sm text-zinc-400">{team.pa}</td>
                  <td className={cn("p-4 text-center font-mono text-sm font-bold", team.pd > 0 ? 'text-green-400' : team.pd < 0 ? 'text-red-400' : 'text-zinc-500')}>
                    {team.pd > 0 ? `+${team.pd}` : team.pd}
                  </td>
                  <td className="p-4 text-center">
                    <div className="flex items-center justify-center gap-1">
                      {team.l5.split('-').map((res, i) => (
                        <span key={i} className={cn(
                          "w-5 h-5 rounded text-[8px] font-black flex items-center justify-center",
                          res === 'W' ? "bg-green-500/15 text-green-400 border border-green-500/20" : "bg-red-500/15 text-red-400 border border-red-500/20"
                        )}>
                          {res}
                        </span>
                      ))}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

export default StandingsTable;
