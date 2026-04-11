import React, { useState, useEffect } from 'react';
import { Users, ChevronRight, ChevronDown, Loader2, Copy, Check, Send, UserPlus, Briefcase, Link2, Search, ArrowRightLeft, Ticket } from 'lucide-react';
import { API_URL as API } from '../../lib/api';
import { useAuth } from '../../lib/AuthContext';

interface Division {
  id: number;
  name: string;
  nameFr?: string;
  status: string;
  playerInviteCode?: string;
  coachInviteCode?: string;
  playerCodeMaxUses?: number;
  playerCodeUseCount?: number;
}

interface DivisionPlayer {
  id: number;
  name: string;
  position?: string;
  number?: number;
}

interface DivisionCoach {
  staffId: number;
  name: string;
  role: string;
}

interface DivisionManagerProps {
  teamId: number;
  staffRole?: string;
}

const DIV_ORDER: Record<string, number> = { 'elite': 0, '18u': 1, '16u': 2, '14u': 3 };

export default function DivisionManager({ teamId, staffRole = '' }: DivisionManagerProps) {
  const [divisions, setDivisions] = useState<Division[]>([]);
  const [allDivisions, setAllDivisions] = useState<Division[]>([]);
  const [selectedDiv, setSelectedDiv] = useState<Division | null>(null);
  const [players, setPlayers] = useState<DivisionPlayer[]>([]);
  const [coaches, setCoaches] = useState<DivisionCoach[]>([]);
  const [coachMap, setCoachMap] = useState<Record<number, DivisionCoach[]>>({});
  const [loading, setLoading] = useState(true);
  const [loadingPlayers, setLoadingPlayers] = useState(false);
  const { token } = useAuth();

  // Accordion — which player is expanded for reassignment
  const [expandedPlayerId, setExpandedPlayerId] = useState<number | null>(null);
  const [reassigning, setReassigning] = useState(false);

  // Invite by player tag
  const [playerTag, setPlayerTag] = useState('');
  const [tagLooking, setTagLooking] = useState(false);
  const [tagPlayer, setTagPlayer] = useState<{ id: number; name: string; position?: string; city?: string } | null>(null);
  const [tagError, setTagError] = useState('');
  const [sendingInvite, setSendingInvite] = useState(false);
  const [inviteMsg, setInviteMsg] = useState('');

  // Copy state
  const [copiedCode, setCopiedCode] = useState<string | null>(null);

  // Direct invite state
  const [directCode, setDirectCode] = useState<string | null>(null);
  const [generatingDirect, setGeneratingDirect] = useState(false);

  useEffect(() => {
    if (!token || !teamId) return;
    loadDivisions();
  }, [teamId]);

  const loadDivisions = async () => {
    setLoading(true);
    try {
      // Fetch ALL divisions (for reassignment dropdown)
      const allRes = await fetch(`${API}/teams/${teamId}/divisions`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      const allDivs: Division[] = allRes.ok ? await allRes.json() : [];
      setAllDivisions(allDivs);

      // Fetch managed divisions (coach's selected set)
      let data: Division[] = [];
      const managedRes = await fetch(`${API}/coach/managed-divisions?teamId=${teamId}`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (managedRes.ok) {
        const managed = await managedRes.json();
        if (Array.isArray(managed) && managed.length > 0) {
          const managedIds = new Set(managed.map((m: { id: number }) => m.id));
          data = allDivs.filter(d => managedIds.has(d.id));
        }
      }
      if (data.length === 0) data = allDivs;

      data.sort((a, b) => (DIV_ORDER[a.name.toLowerCase()] ?? 99) - (DIV_ORDER[b.name.toLowerCase()] ?? 99));
      setDivisions(data);

      // Fetch coaches per division for tab labels
      const cMap: Record<number, DivisionCoach[]> = {};
      await Promise.all(data.map(async (d) => {
        try {
          const r = await fetch(`${API}/divisions/${d.id}/coaches`, { headers: { Authorization: `Bearer ${token}` } });
          cMap[d.id] = r.ok ? await r.json() : [];
        } catch { cMap[d.id] = []; }
      }));
      setCoachMap(cMap);

      if (data.length > 0 && !selectedDiv) {
        selectDivision(data[0]);
      }
    } catch {
      // silent
    } finally {
      setLoading(false);
    }
  };

  const selectDivision = async (div: Division) => {
    setSelectedDiv(div);
    setLoadingPlayers(true);
    setExpandedPlayerId(null);
    setInviteMsg('');
    setTagError('');
    setTagPlayer(null);
    setPlayerTag('');
    // Load coaches for the selected division detail
    try {
      const cRes = await fetch(`${API}/divisions/${div.id}/coaches`, { headers: { Authorization: `Bearer ${token}` } });
      setCoaches(cRes.ok ? await cRes.json() : []);
    } catch { setCoaches([]); }
    try {
      const res = await fetch(`${API}/divisions/${div.id}/players`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (res.ok) {
        const d = await res.json();
        setPlayers(
          d.map((p: Record<string, unknown>) => ({
            id: p.id as number,
            name: ((p.name || `${p.firstName || ''} ${p.lastName || ''}`) as string).trim(),
            position: (p.position || '') as string,
            number: (p.number || 0) as number,
          }))
        );
      }
    } catch {
      setPlayers([]);
    } finally {
      setLoadingPlayers(false);
    }
  };

  const reassignPlayer = async (playerId: number, targetDivId: number) => {
    setReassigning(true);
    try {
      const res = await fetch(`${API}/players/${playerId}/division`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ divisionId: targetDivId }),
      });
      if (res.ok && selectedDiv) {
        setExpandedPlayerId(null);
        selectDivision(selectedDiv);
      }
    } catch { /* silent */ }
    setReassigning(false);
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
      const d = await res.json();
      setTagPlayer({
        id: d.id,
        name: d.name || `${d.firstName || ''} ${d.lastName || ''}`.trim(),
        position: d.position,
        city: d.city,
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
      const d = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(d.message || d.error || 'Failed to send invite');
      setInviteMsg(d.message || `Invite sent to ${tagPlayer.name}!`);
      setTagPlayer(null);
      setPlayerTag('');
    } catch (err: unknown) {
      setTagError(err instanceof Error ? err.message : 'Failed to send invite');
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
      {/* Division Tabs — coach name under each */}
      <div className="flex gap-2 overflow-x-auto pb-1">
        {divisions.map((div) => {
          const active = selectedDiv?.id === div.id;
          const divCoaches = coachMap[div.id] || [];
          return (
            <button
              key={div.id}
              onClick={() => selectDivision(div)}
              className={`flex flex-col items-center px-4 py-2 rounded-xl text-xs font-bold uppercase tracking-wider whitespace-nowrap transition-all ${
                active
                  ? 'bg-yellow-500/10 text-yellow-500 border border-yellow-500/20'
                  : 'bg-zinc-800/50 text-zinc-400 border border-zinc-800 hover:text-white hover:border-zinc-700'
              }`}
            >
              <span>{div.name}</span>
              {divCoaches.length > 0 && (
                <span className={`text-[8px] mt-0.5 font-normal normal-case tracking-normal ${active ? 'text-yellow-500/60' : 'text-zinc-600'}`}>
                  {divCoaches.map(c => c.name.split(' ')[0]).join(', ')}
                </span>
              )}
            </button>
          );
        })}
      </div>

      {selectedDiv && (
        <div className="space-y-4">
          {/* Coach(es) managing this division */}
          {coaches.length > 0 && (
            <div className="flex items-center gap-2 px-3 py-2 bg-zinc-800/30 border border-zinc-800 rounded-xl">
              <Briefcase className="w-3.5 h-3.5 text-purple-400 shrink-0" />
              <span className="text-[10px] text-zinc-400">
                Managed by:{' '}
                {coaches.map((c, i) => (
                  <span key={c.staffId}>
                    <span className="text-white font-bold">{c.name}</span>
                    <span className="text-zinc-600 ml-0.5">({c.role.replace('_', ' ')})</span>
                    {i < coaches.length - 1 && ', '}
                  </span>
                ))}
              </span>
            </div>
          )}

          {/* Invite Codes Card */}
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-5 space-y-4">
            <div className="flex items-center gap-2">
              <Link2 className="w-4 h-4 text-yellow-500" />
              <h4 className="text-xs font-black text-white uppercase tracking-tight">
                {selectedDiv.name} Invite Codes
              </h4>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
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
                  {selectedDiv.playerCodeMaxUses && (
                    <p className="text-[9px] text-zinc-500 mt-1">
                      {selectedDiv.playerCodeUseCount || 0} / {selectedDiv.playerCodeMaxUses} used
                    </p>
                  )}
                </div>
              )}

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

          {/* Generate Direct Invite */}
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-5 space-y-3">
            <div className="flex items-center gap-2 mb-1">
              <Ticket className="w-4 h-4 text-yellow-500" />
              <h4 className="text-xs font-black text-white uppercase tracking-tight">Generate Direct Invite</h4>
            </div>
            <p className="text-[10px] text-zinc-500">
              Generate a one-time invite code for a player to join {selectedDiv.name}.
            </p>
            <button
              onClick={async () => {
                if (!token || !selectedDiv) return;
                setGeneratingDirect(true);
                setDirectCode(null);
                try {
                  const res = await fetch(`${API}/teams/${teamId}/invite`, {
                    method: 'POST',
                    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
                    body: JSON.stringify({ targetAccountType: 'PLAYER', divisionId: selectedDiv.id }),
                  });
                  const d = await res.json().catch(() => ({}));
                  if (!res.ok) throw new Error(d.message || d.error || 'Failed to generate invite');
                  setDirectCode(d.inviteCode);
                } catch {
                  setDirectCode(null);
                } finally {
                  setGeneratingDirect(false);
                }
              }}
              disabled={generatingDirect}
              className="px-4 py-2.5 bg-yellow-500 text-black font-black text-[10px] uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center gap-1.5"
            >
              {generatingDirect ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <UserPlus className="w-3.5 h-3.5" />}
              Generate One-Time Code
            </button>
            {directCode && (
              <div className="flex items-center gap-2 mt-2">
                <code className="flex-1 text-xs font-mono text-white bg-zinc-800 px-3 py-2 rounded-lg truncate">
                  {directCode}
                </code>
                <button
                  onClick={() => copyCode(directCode)}
                  className="p-2 rounded-lg bg-zinc-800 hover:bg-zinc-700 transition-colors"
                >
                  {copiedCode === directCode
                    ? <Check className="w-3.5 h-3.5 text-green-400" />
                    : <Copy className="w-3.5 h-3.5 text-zinc-400" />}
                </button>
              </div>
            )}
          </div>

          {/* Invite by Player Tag */}
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-5 space-y-3">
            <div className="flex items-center gap-2 mb-1">
              <Send className="w-4 h-4 text-yellow-500" />
              <h4 className="text-xs font-black text-white uppercase tracking-tight">Invite by Player Tag</h4>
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

          {/* Player Roster — clickable accordion rows */}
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
                {players.map((player) => {
                  const isExpanded = expandedPlayerId === player.id;
                  const otherDivs = allDivisions.filter(d => d.id !== selectedDiv?.id);
                  return (
                    <div key={player.id}>
                      <button
                        onClick={() => setExpandedPlayerId(isExpanded ? null : player.id)}
                        className={`w-full flex items-center gap-3 px-4 py-3 bg-zinc-900 border rounded-xl transition-colors text-left ${
                          isExpanded ? 'border-yellow-500/30 bg-zinc-900/80' : 'border-zinc-800 hover:border-zinc-700'
                        }`}
                      >
                        <div className="w-8 h-8 rounded-lg bg-zinc-800 flex items-center justify-center text-xs font-bold text-yellow-500">
                          {player.number || '—'}
                        </div>
                        <div className="flex-1 min-w-0">
                          <p className="text-sm font-bold text-white truncate">{player.name}</p>
                          <p className="text-[10px] text-zinc-500 uppercase tracking-widest">{player.position || 'Unset'}</p>
                        </div>
                        {isExpanded
                          ? <ChevronDown className="w-4 h-4 text-yellow-500" />
                          : <ChevronRight className="w-4 h-4 text-zinc-600" />}
                      </button>

                      {/* Accordion — reassign to another division */}
                      {isExpanded && (
                        <div className="ml-11 mt-1 mb-2 p-3 bg-zinc-800/50 border border-zinc-700/50 rounded-xl space-y-2">
                          <div className="flex items-center gap-2 text-[10px] text-zinc-400">
                            <ArrowRightLeft className="w-3.5 h-3.5" />
                            <span className="font-bold uppercase tracking-widest">Move to another division</span>
                          </div>
                          {otherDivs.length === 0 ? (
                            <p className="text-[10px] text-zinc-500">No other divisions available</p>
                          ) : (
                            <div className="flex flex-wrap gap-2">
                              {otherDivs.map(d => (
                                <button
                                  key={d.id}
                                  onClick={() => reassignPlayer(player.id, d.id)}
                                  disabled={reassigning}
                                  className="px-3 py-1.5 bg-zinc-700 text-white text-[10px] font-bold uppercase rounded-lg hover:bg-yellow-500 hover:text-zinc-950 transition-all disabled:opacity-50"
                                >
                                  {d.name}
                                </button>
                              ))}
                            </div>
                          )}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
