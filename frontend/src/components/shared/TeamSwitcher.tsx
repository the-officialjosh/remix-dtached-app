import React, { useState, useEffect, useRef } from 'react';
import { ChevronDown, Check, Users } from 'lucide-react';
import { API_URL as API } from '../../lib/api';
import { useAuth } from '../../lib/AuthContext';

interface TeamInfo {
  teamId: number;
  teamName: string;
  membershipStatus: string;
  [key: string]: unknown;
}

interface TeamSwitcherProps {
  selectedTeamId: number | null;
  onTeamChange: (team: TeamInfo) => void;
  className?: string;
}

/**
 * Team Switcher dropdown — fetches user's teams from /api/me/teams
 * and lets them switch the active team context.
 */
export default function TeamSwitcher({ selectedTeamId, onTeamChange, className = '' }: TeamSwitcherProps) {
  const [teams, setTeams] = useState<TeamInfo[]>([]);
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const ref = useRef<HTMLDivElement>(null);
  const { token } = useAuth();

  useEffect(() => {
    if (!token) return;

    fetch(`${API}/me/teams`, {
      headers: { Authorization: `Bearer ${token}` },
    })
      .then((res) => (res.ok ? res.json() : []))
      .then((data: TeamInfo[]) => {
        setTeams(data);
        // Auto-select first active team if none selected
        if (!selectedTeamId && data.length > 0) {
          const active = data.find((t) => t.membershipStatus === 'ACTIVE') || data[0];
          onTeamChange(active);
        }
        setLoading(false);
      })
      .catch((err) => { console.warn('Failed to load teams:', err.message); setLoading(false); });
  }, []);

  // Close dropdown on outside click
  useEffect(() => {
    const handler = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, []);

  const activeTeam = teams.find((t) => t.teamId === selectedTeamId);

  if (loading) {
    return (
      <div className="h-10 w-48 bg-zinc-800 rounded-xl animate-pulse" />
    );
  }

  if (teams.length === 0) {
    return (
      <div className="flex items-center gap-2 px-3 py-2 bg-zinc-800/50 border border-zinc-700 rounded-xl text-xs text-zinc-500">
        <Users className="w-4 h-4" />
        No teams yet
      </div>
    );
  }

  return (
    <div ref={ref} className={`relative ${className}`}>
      <button
        onClick={() => setOpen(!open)}
        className="flex items-center gap-2 px-4 py-2.5 bg-zinc-800 border border-zinc-700 rounded-xl hover:border-yellow-500/40 transition-all min-w-[180px]"
      >
        <div className="w-6 h-6 rounded-lg bg-yellow-500/10 flex items-center justify-center shrink-0">
          <Users className="w-3.5 h-3.5 text-yellow-500" />
        </div>
        <div className="flex-1 text-left">
          <p className="text-xs font-bold text-white truncate max-w-[140px]">
            {activeTeam?.teamName || 'Select team'}
          </p>
          <p className="text-[9px] text-zinc-500 uppercase tracking-wider">
            {teams.length} team{teams.length !== 1 ? 's' : ''}
          </p>
        </div>
        <ChevronDown className={`w-4 h-4 text-zinc-500 transition-transform ${open ? 'rotate-180' : ''}`} />
      </button>

      {open && (
        <div className="absolute top-full left-0 mt-1 w-full min-w-[220px] bg-zinc-900 border border-zinc-700 rounded-xl shadow-2xl z-50 overflow-hidden">
          <div className="p-1.5 max-h-64 overflow-y-auto">
            {teams.map((team) => {
              const isActive = team.teamId === selectedTeamId;
              const statusColor = team.membershipStatus === 'ACTIVE'
                ? 'text-green-400'
                : team.membershipStatus === 'PENDING_APPROVAL'
                ? 'text-amber-400'
                : 'text-zinc-500';

              return (
                <button
                  key={team.teamId}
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
                      {team.teamName}
                    </p>
                    <p className={`text-[9px] uppercase tracking-wider font-bold ${statusColor}`}>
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
