import React, { useState, useEffect, useEffectEvent, useRef } from 'react';
import { ChevronDown, Check, Users } from 'lucide-react';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/AuthContext';

interface TeamInfo {
  id: number;
  name: string;
  membershipStatus: string;
  [key: string]: unknown;
}

interface TeamSwitcherProps {
  selectedTeamId: number | null;
  onTeamChange: (team: TeamInfo) => void;
  className?: string;
  compact?: boolean;
}

/**
 * Team Switcher dropdown — fetches user's teams from /api/me/teams
 * and lets them switch the active team context.
 */
export default function TeamSwitcher({ selectedTeamId, onTeamChange, className = '', compact = false }: TeamSwitcherProps) {
  const [teams, setTeams] = useState<TeamInfo[]>([]);
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const ref = useRef<HTMLDivElement>(null);
  const { token } = useAuth();

  const selectDefault = useEffectEvent((data: TeamInfo[]) => {
    if (!selectedTeamId && data.length > 0) {
      onTeamChange(data.find(team => team.membershipStatus === 'ACTIVE') || data[0]);
    }
  });

  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    setLoading(true);
    api.me.teams()
      .then((data: TeamInfo[]) => {
        if (cancelled) return;
        setTeams(data);
        selectDefault(data);
      })
      .catch(() => { if (!cancelled) setTeams([]); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [token]);

  // Close dropdown on outside click
  useEffect(() => {
    const handler = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, []);

  const activeTeam = teams.find((t) => t.id === selectedTeamId);

  if (loading) {
    return (
      <div className={compact ? 'h-9 w-24 bg-zinc-800 rounded-lg animate-pulse' : 'h-10 w-48 bg-zinc-800 rounded-xl animate-pulse'} />
    );
  }

  if (teams.length === 0) {
    return (
      <div className={
        compact
          ? 'flex items-center gap-1.5 px-2 py-1 bg-zinc-800/50 border border-zinc-700 rounded-lg text-3xs text-zinc-500 min-h-9'
          : 'flex items-center gap-2 px-3 py-2 bg-zinc-800/50 border border-zinc-700 rounded-xl text-xs text-zinc-500'
      }>
        <Users className={compact ? 'w-3.5 h-3.5' : 'w-4 h-4'} />
        No teams yet
      </div>
    );
  }

  return (
    <div ref={ref} className={`relative ${className}`}>
      <button
        onClick={() => setOpen(!open)}
        className={
          compact
            ? 'flex items-center gap-1.5 px-2 py-1 bg-zinc-800 border border-zinc-700 rounded-lg hover:border-yellow-500/40 transition-all min-h-9'
            : 'flex items-center gap-2 px-4 py-2.5 bg-zinc-800 border border-zinc-700 rounded-xl hover:border-yellow-500/40 transition-all min-w-45'
        }
      >
        <div className={
          compact
            ? 'w-5 h-5 rounded-md bg-yellow-500/10 flex items-center justify-center shrink-0'
            : 'w-6 h-6 rounded-lg bg-yellow-500/10 flex items-center justify-center shrink-0'
        }>
          <Users className={compact ? 'w-3 h-3 text-yellow-500' : 'w-3.5 h-3.5 text-yellow-500'} />
        </div>
        <div className="flex-1 text-left">
          <p className={
            compact
              ? 'text-3xs font-black uppercase tracking-wider text-white truncate max-w-22.5'
              : 'text-xs font-bold text-white truncate max-w-35'
          }>
            {activeTeam?.name || 'Select team'}
          </p>
          {!compact && (
            <p className="text-4xs text-zinc-500 uppercase tracking-wider">
              {teams.length} team{teams.length !== 1 ? 's' : ''}
            </p>
          )}
        </div>
        <ChevronDown className={`${compact ? 'w-3.5 h-3.5' : 'w-4 h-4'} text-zinc-500 transition-transform ${open ? 'rotate-180' : ''}`} />
      </button>

      {open && (
        <div className="absolute top-full left-0 mt-1 w-full min-w-55 bg-zinc-900 border border-zinc-700 rounded-xl shadow-2xl z-60 overflow-hidden">
          <div className="p-1.5 max-h-64 overflow-y-auto">
            {teams.map((team) => {
              const isActive = team.id === selectedTeamId;
              const statusColor = team.membershipStatus === 'ACTIVE'
                ? 'text-green-400'
                : team.membershipStatus === 'PENDING_APPROVAL'
                ? 'text-amber-400'
                : 'text-zinc-500';

              return (
                <button
                  key={team.id}
                  onClick={() => {
                    onTeamChange(team);
                    setOpen(false);
                  }}
                  className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-left transition-all ${
                    isActive
                      ? 'bg-yellow-500/10 border border-yellow-500/20'
                      : 'hover:bg-zinc-800 border border-transparent'
                  }`}
                >
                  <div className="flex-1">
                    <p className={`text-xs font-bold ${isActive ? 'text-yellow-500' : 'text-white'}`}>
                      {team.name}
                    </p>
                    <p className={`text-4xs uppercase tracking-wider font-bold ${statusColor}`}>
                      {team.membershipStatus.replace(/_/g, ' ')}
                    </p>
                  </div>
                  {isActive && <Check className="w-4 h-4 text-yellow-500" />}
                </button>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
