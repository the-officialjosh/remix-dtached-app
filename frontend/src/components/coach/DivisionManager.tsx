import React, { useState, useEffect } from 'react';
import { Users, Plus, Trash2, ChevronRight, Loader2 } from 'lucide-react';
import { API_URL as API } from '../../lib/api';

interface Division {
  id: number;
  name: string;
  nameFr?: string;
  status: string;
}

interface DivisionPlayer {
  id: number;
  name: string;
  position?: string;
  number?: number;
}

interface DivisionManagerProps {
  teamId: number;
}

/**
 * Division management — lists team divisions, shows player roster per division,
 * and allows coaches to manage player assignments.
 */
export default function DivisionManager({ teamId }: DivisionManagerProps) {
  const [divisions, setDivisions] = useState<Division[]>([]);
  const [selectedDiv, setSelectedDiv] = useState<Division | null>(null);
  const [players, setPlayers] = useState<DivisionPlayer[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadingPlayers, setLoadingPlayers] = useState(false);
  const token = localStorage.getItem('dtached_token');

  useEffect(() => {
    if (!token || !teamId) return;
    loadDivisions();
  }, [teamId]);

  const loadDivisions = async () => {
    setLoading(true);
    try {
      const res = await fetch(`${API}/teams/${teamId}/divisions`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (res.ok) {
        const data: Division[] = await res.json();
        setDivisions(data);
        if (data.length > 0 && !selectedDiv) {
          selectDivision(data[0]);
        }
      }
    } catch {
      // Silently handle
    } finally {
      setLoading(false);
    }
  };

  const selectDivision = async (div: Division) => {
    setSelectedDiv(div);
    setLoadingPlayers(true);
    try {
      const res = await fetch(`${API}/divisions/${div.id}/players`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (res.ok) {
        const data = await res.json();
        setPlayers(
          data.map((p: Record<string, unknown>) => ({
            id: p.id as number,
            name: ((p.name || `${p.first_name || p.firstName || ''} ${p.last_name || p.lastName || ''}`) as string).trim(),
            position: (p.position || '') as string,
            number: (p.number || p.jersey_number || 0) as number,
          }))
        );
      }
    } catch {
      setPlayers([]);
    } finally {
      setLoadingPlayers(false);
    }
  };

  if (loading) {
    return (
      <div className="flex justify-center py-8">
        <Loader2 className="w-6 h-6 text-zinc-500 animate-spin" />
      </div>
    );
  }

  if (divisions.length === 0) {
    return (
      <div className="p-8 rounded-2xl border border-dashed border-zinc-800 text-center space-y-3">
        <Users className="w-10 h-10 text-zinc-700 mx-auto" />
        <p className="text-sm text-zinc-500">No divisions found for this team</p>
        <p className="text-xs text-zinc-600">Divisions will be created automatically when the team is set up.</p>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {/* Division Tabs */}
      <div className="flex gap-2 overflow-x-auto pb-1">
        {divisions.map((div) => {
          const active = selectedDiv?.id === div.id;
          return (
            <button
              key={div.id}
              onClick={() => selectDivision(div)}
              className={`px-4 py-2 rounded-xl text-xs font-bold uppercase tracking-wider whitespace-nowrap transition-all ${
                active
                  ? 'bg-yellow-500/10 text-yellow-500 border border-yellow-500/20'
                  : 'bg-zinc-800/50 text-zinc-400 border border-zinc-800 hover:text-white hover:border-zinc-700'
              }`}
            >
              {div.name}
            </button>
          );
        })}
      </div>

      {/* Player Roster for Selected Division */}
      {selectedDiv && (
        <div className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-5">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h4 className="text-sm font-black text-white uppercase tracking-tight">{selectedDiv.name} Roster</h4>
              <p className="text-[10px] text-zinc-500">
                {loadingPlayers ? 'Loading...' : `${players.length} player${players.length !== 1 ? 's' : ''}`}
              </p>
            </div>
          </div>

          {loadingPlayers ? (
            <div className="flex justify-center py-6">
              <Loader2 className="w-5 h-5 text-zinc-500 animate-spin" />
            </div>
          ) : players.length === 0 ? (
            <div className="py-6 text-center">
              <p className="text-sm text-zinc-500">No players assigned to this division</p>
            </div>
          ) : (
            <div className="space-y-1.5">
              {players.map((player) => (
                <div
                  key={player.id}
                  className="flex items-center gap-3 px-4 py-3 bg-zinc-900 border border-zinc-800 rounded-xl hover:border-zinc-700 transition-colors"
                >
                  <div className="w-8 h-8 rounded-lg bg-zinc-800 flex items-center justify-center text-xs font-bold text-yellow-500">
                    {player.number || '—'}
                  </div>
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-bold text-white truncate">{player.name}</p>
                    <p className="text-[10px] text-zinc-500 uppercase tracking-widest">
                      {player.position || 'Unset'}
                    </p>
                  </div>
                  <ChevronRight className="w-4 h-4 text-zinc-600" />
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
