import React, { useState, useEffect } from 'react';
import { Users, ChevronRight, Loader2, Copy, Check, Send, UserPlus, Briefcase, Link2 } from 'lucide-react';
import { API_URL as API } from '../../lib/api';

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
}

/**
 * Division management — lists divisions with auto-generated invite codes,
 * player roster per division, and direct invite form.
 */
export default function DivisionManager({ teamId }: DivisionManagerProps) {
  const [divisions, setDivisions] = useState<Division[]>([]);
  const [selectedDiv, setSelectedDiv] = useState<Division | null>(null);
  const [players, setPlayers] = useState<DivisionPlayer[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadingPlayers, setLoadingPlayers] = useState(false);
  const token = localStorage.getItem('dtached_token');

  // Invite form state
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteType, setInviteType] = useState<'PLAYER' | 'COACH'>('PLAYER');
  const [sendingInvite, setSendingInvite] = useState(false);
  const [inviteMsg, setInviteMsg] = useState('');
  const [inviteError, setInviteError] = useState('');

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
        // Sort divisions: Elite > 18U > 16U > 14U
        const ORDER: Record<string, number> = { 'elite': 0, '18u': 1, '16u': 2, '14u': 3 };
        data.sort((a, b) => {
          const rankA = ORDER[a.name.toLowerCase()] ?? 99;
          const rankB = ORDER[b.name.toLowerCase()] ?? 99;
          return rankA - rankB;
        });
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
    setInviteError('');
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

  const handleSendInvite = async () => {
    if (!inviteEmail.trim() || !selectedDiv || !token) return;
    setSendingInvite(true);
    setInviteMsg('');
    setInviteError('');

    try {
      const res = await fetch(`${API}/teams/${teamId}/invite`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          email: inviteEmail.trim(),
          targetAccountType: inviteType,
          divisionId: selectedDiv.id,
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        throw new Error(data.message || data.error || 'Failed to send invite');
      }
      setInviteMsg(data.message || 'Invite sent!');
      setInviteEmail('');
    } catch (err: unknown) {
      setInviteError(err instanceof Error ? err.message : 'Failed to send invite');
    } finally {
      setSendingInvite(false);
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
            <div className="flex items-center gap-2 mb-1">
              <Link2 className="w-4 h-4 text-yellow-500" />
              <h4 className="text-xs font-black text-white uppercase tracking-tight">
                {selectedDiv.name} Invite Codes
              </h4>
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

          {/* Send Direct Invite */}
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-5 space-y-3">
            <div className="flex items-center gap-2 mb-1">
              <Send className="w-4 h-4 text-yellow-500" />
              <h4 className="text-xs font-black text-white uppercase tracking-tight">
                Send Direct Invite
              </h4>
            </div>
            <p className="text-[10px] text-zinc-500">
              Look up a user by email and invite them directly to {selectedDiv.name}. They'll see it on their dashboard.
            </p>

            <div className="flex gap-2">
              <button
                onClick={() => setInviteType('PLAYER')}
                className={`px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase tracking-wider transition-all ${
                  inviteType === 'PLAYER'
                    ? 'bg-blue-500/10 text-blue-400 border border-blue-500/20'
                    : 'bg-zinc-800 text-zinc-500 border border-zinc-800 hover:text-white'
                }`}
              >
                Player
              </button>
              <button
                onClick={() => setInviteType('COACH')}
                className={`px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase tracking-wider transition-all ${
                  inviteType === 'COACH'
                    ? 'bg-purple-500/10 text-purple-400 border border-purple-500/20'
                    : 'bg-zinc-800 text-zinc-500 border border-zinc-800 hover:text-white'
                }`}
              >
                Coach
              </button>
            </div>

            <div className="flex gap-2">
              <input
                value={inviteEmail}
                onChange={(e) => setInviteEmail(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && handleSendInvite()}
                placeholder="user@example.com"
                className="flex-1 bg-zinc-900 border border-zinc-700 px-3 py-2.5 rounded-xl text-xs text-white placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50"
                disabled={sendingInvite}
              />
              <button
                onClick={handleSendInvite}
                disabled={!inviteEmail.trim() || sendingInvite}
                className="px-4 py-2.5 bg-yellow-500 text-black font-black text-[10px] uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center gap-1.5"
              >
                {sendingInvite ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Send className="w-3.5 h-3.5" />}
                Send
              </button>
            </div>

            {inviteMsg && (
              <div className="flex items-center gap-2 p-2.5 bg-green-500/10 border border-green-500/20 rounded-lg">
                <Check className="w-3.5 h-3.5 text-green-400" />
                <p className="text-[10px] text-green-400 font-bold">{inviteMsg}</p>
              </div>
            )}
            {inviteError && (
              <div className="flex items-center gap-2 p-2.5 bg-red-500/10 border border-red-500/20 rounded-lg">
                <p className="text-[10px] text-red-400">{inviteError}</p>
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
