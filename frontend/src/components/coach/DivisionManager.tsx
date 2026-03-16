import React, { useState, useEffect } from 'react';
import { Users, ChevronRight, Loader2, Copy, Check, Send, UserPlus, Briefcase, Link2, RefreshCw, Search } from 'lucide-react';
import { API_URL as API } from '../../lib/api';
import { useAuth } from '../../lib/AuthContext';

interface Division {
  id: number;
  name: string;
  nameFr?: string;
  status: string;
  playerInviteCode?: string;
  coachInviteCode?: string;
}

interface DivisionPlayer {
  id: number;
  name: string;
  position?: string;
  number?: number;
}

interface DivisionManagerProps {
  teamId: number;
  staffRole?: string;
}

const DIV_ORDER: Record<string, number> = { 'elite': 0, '18u': 1, '16u': 2, '14u': 3 };

/**
 * Division management — lists divisions with auto-generated invite codes,
 * player roster per division, invite by player tag, and code regeneration.
 */
export default function DivisionManager({ teamId, staffRole = '' }: DivisionManagerProps) {
  const [divisions, setDivisions] = useState<Division[]>([]);
  const [selectedDiv, setSelectedDiv] = useState<Division | null>(null);
  const [players, setPlayers] = useState<DivisionPlayer[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadingPlayers, setLoadingPlayers] = useState(false);
  const { token } = useAuth();

  // Invite by player tag state
  const [playerTag, setPlayerTag] = useState('');
  const [tagLooking, setTagLooking] = useState(false);
  const [tagPlayer, setTagPlayer] = useState<{ id: number; name: string; position?: string; city?: string } | null>(null);
  const [tagError, setTagError] = useState('');
  const [sendingInvite, setSendingInvite] = useState(false);
  const [inviteMsg, setInviteMsg] = useState('');

  // Code regeneration state
  const [regenerating, setRegenerating] = useState(false);

  // Copy state
  const [copiedCode, setCopiedCode] = useState<string | null>(null);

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
        data.sort((a, b) => (DIV_ORDER[a.name.toLowerCase()] ?? 99) - (DIV_ORDER[b.name.toLowerCase()] ?? 99));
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
    setInviteMsg('');
    setTagError('');
    setTagPlayer(null);
    setPlayerTag('');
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

  const copyCode = async (code: string) => {
    await navigator.clipboard.writeText(code);
    setCopiedCode(code);
    setTimeout(() => setCopiedCode(null), 2000);
  };

  const lookupByTag = async () => {
    if (!playerTag.trim()) return;
    setTagLooking(true);
    setTagError('');
    setTagPlayer(null);
    setInviteMsg('');
    try {
      const res = await fetch(`${API}/players/by-tag/${encodeURIComponent(playerTag.trim().toUpperCase())}`);
      if (!res.ok) throw new Error('Player not found');
      const data = await res.json();
      setTagPlayer({
        id: data.id,
        name: data.name || `${data.firstName || data.first_name || ''} ${data.lastName || data.last_name || ''}`.trim(),
        position: data.position,
        city: data.city,
      });
    } catch {
      setTagError('No player found with that tag.');
    }
    setTagLooking(false);
  };

  const sendInviteByTag = async () => {
    if (!tagPlayer || !selectedDiv || !token) return;
    setSendingInvite(true);
    setInviteMsg('');
    setTagError('');
    try {
      const res = await fetch(`${API}/teams/${teamId}/invite`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          playerTag: playerTag.trim().toUpperCase(),
          targetAccountType: 'PLAYER',
          divisionId: selectedDiv.id,
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || data.error || 'Failed to send invite');
      setInviteMsg(data.message || `Invite sent to ${tagPlayer.name}!`);
      setTagPlayer(null);
      setPlayerTag('');
    } catch (err: unknown) {
      setTagError(err instanceof Error ? err.message : 'Failed to send invite');
    } finally {
      setSendingInvite(false);
    }
  };

  const regenerateCodes = async () => {
    if (!selectedDiv || !token) return;
    setRegenerating(true);
    try {
      const res = await fetch(`${API}/divisions/${selectedDiv.id}/regenerate-codes`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}` },
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || 'Failed to regenerate codes');
      }
      // Reload divisions to get new codes
      await loadDivisions();
      // Re-select the current division
      const updated = divisions.find(d => d.id === selectedDiv.id);
      if (updated) setSelectedDiv(updated);
    } catch (err: unknown) {
      setTagError(err instanceof Error ? err.message : 'Failed to regenerate codes');
    } finally {
      setRegenerating(false);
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

      {selectedDiv && (
        <div className="space-y-4">
          {/* Invite Codes Card */}
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-5 space-y-4">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Link2 className="w-4 h-4 text-yellow-500" />
                <h4 className="text-xs font-black text-white uppercase tracking-tight">
                  {selectedDiv.name} Invite Codes
                </h4>
              </div>
              <button
                onClick={regenerateCodes}
                disabled={regenerating}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase tracking-wider bg-zinc-800 text-zinc-400 border border-zinc-700 hover:text-white hover:border-zinc-600 transition-all disabled:opacity-50"
                title="Regenerate invite codes (Head Coach only)"
              >
                <RefreshCw className={`w-3 h-3 ${regenerating ? 'animate-spin' : ''}`} />
                Regenerate
              </button>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              {/* Player Code */}
              {selectedDiv.playerInviteCode && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-3 space-y-2">
                  <div className="flex items-center gap-2">
                    <UserPlus className="w-3.5 h-3.5 text-blue-400" />
                    <span className="text-[10px] text-zinc-500 uppercase tracking-widest font-bold">Player Invite</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <code className="flex-1 text-xs font-mono text-white bg-zinc-800 px-3 py-2 rounded-lg truncate">
                      {selectedDiv.playerInviteCode}
                    </code>
                    <button
                      onClick={() => copyCode(selectedDiv.playerInviteCode!)}
                      className="p-2 rounded-lg bg-zinc-800 hover:bg-zinc-700 transition-colors"
                    >
                      {copiedCode === selectedDiv.playerInviteCode
                        ? <Check className="w-3.5 h-3.5 text-green-400" />
                        : <Copy className="w-3.5 h-3.5 text-zinc-400" />}
                    </button>
                  </div>
                </div>
              )}

              {/* Coach Code */}
              {selectedDiv.coachInviteCode && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-3 space-y-2">
                  <div className="flex items-center gap-2">
                    <Briefcase className="w-3.5 h-3.5 text-purple-400" />
                    <span className="text-[10px] text-zinc-500 uppercase tracking-widest font-bold">Coach Invite</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <code className="flex-1 text-xs font-mono text-white bg-zinc-800 px-3 py-2 rounded-lg truncate">
                      {selectedDiv.coachInviteCode}
                    </code>
                    <button
                      onClick={() => copyCode(selectedDiv.coachInviteCode!)}
                      className="p-2 rounded-lg bg-zinc-800 hover:bg-zinc-700 transition-colors"
                    >
                      {copiedCode === selectedDiv.coachInviteCode
                        ? <Check className="w-3.5 h-3.5 text-green-400" />
                        : <Copy className="w-3.5 h-3.5 text-zinc-400" />}
                    </button>
                  </div>
                </div>
              )}
            </div>

            {!selectedDiv.playerInviteCode && !selectedDiv.coachInviteCode && (
              <p className="text-xs text-zinc-500">No invite codes generated for this division.</p>
            )}
          </div>

          {/* Invite by Player Tag */}
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-5 space-y-3">
            <div className="flex items-center gap-2 mb-1">
              <Send className="w-4 h-4 text-yellow-500" />
              <h4 className="text-xs font-black text-white uppercase tracking-tight">
                Invite by Player Tag
              </h4>
            </div>
            <p className="text-[10px] text-zinc-500">
              Look up a player by their tag and invite them directly to {selectedDiv.name}.
            </p>

            <div className="flex gap-2">
              <div className="relative flex-1">
                <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-3.5 h-3.5 text-zinc-500" />
                <input
                  value={playerTag}
                  onChange={(e) => setPlayerTag(e.target.value.toUpperCase())}
                  onKeyDown={(e) => e.key === 'Enter' && lookupByTag()}
                  placeholder="e.g. PLR-ABC123"
                  className="w-full bg-zinc-900 border border-zinc-700 pl-9 pr-3 py-2.5 rounded-xl text-xs text-white font-mono placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50"
                  disabled={tagLooking}
                />
              </div>
              <button
                onClick={lookupByTag}
                disabled={!playerTag.trim() || tagLooking}
                className="px-4 py-2.5 bg-zinc-700 text-white font-black text-[10px] uppercase tracking-widest rounded-xl hover:bg-zinc-600 transition-all disabled:opacity-50 flex items-center gap-1.5"
              >
                {tagLooking ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Search className="w-3.5 h-3.5" />}
                Find
              </button>
            </div>

            {/* Player found */}
            {tagPlayer && (
              <div className="flex items-center justify-between bg-zinc-900 border border-zinc-700 rounded-xl p-3">
                <div>
                  <p className="text-sm font-bold text-white">{tagPlayer.name}</p>
                  <p className="text-[10px] text-zinc-500">{[tagPlayer.position, tagPlayer.city].filter(Boolean).join(' · ') || 'Player'}</p>
                </div>
                <button
                  onClick={sendInviteByTag}
                  disabled={sendingInvite}
                  className="px-4 py-2 bg-yellow-500 text-black font-black text-[10px] uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center gap-1.5"
                >
                  {sendingInvite ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Send className="w-3.5 h-3.5" />}
                  Invite
                </button>
              </div>
            )}

            {inviteMsg && (
              <div className="flex items-center gap-2 p-2.5 bg-green-500/10 border border-green-500/20 rounded-lg">
                <Check className="w-3.5 h-3.5 text-green-400" />
                <p className="text-[10px] text-green-400 font-bold">{inviteMsg}</p>
              </div>
            )}
            {tagError && (
              <div className="flex items-center gap-2 p-2.5 bg-red-500/10 border border-red-500/20 rounded-lg">
                <p className="text-[10px] text-red-400">{tagError}</p>
              </div>
            )}
          </div>

          {/* Player Roster */}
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
        </div>
      )}
    </div>
  );
}
