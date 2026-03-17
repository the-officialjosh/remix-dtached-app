import type { Team, Player, TeamStaffMember } from '../../../types';
import React, { useState, useEffect } from 'react';
import { Users, Lock, Unlock, AlertTriangle, ShieldCheck, Edit3, Save, X, CreditCard } from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { useToast } from '../../../hooks/useToast';

export default function RosterTab({ team, onUpdate, onNavigate }: { team: Team, onUpdate: () => void, onNavigate?: (tab: string) => void }) {
  if (!team) return null;

  const rosterCount = team.roster?.length || 0;
  const isLocked = team.rosterLocked || false;
  const { token } = useAuth();
  const authJson = { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` };

  // Inline edit state
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editPosition, setEditPosition] = useState('');
  const [editNumber, setEditNumber] = useState('');
  const [saving, setSaving] = useState(false);
  const { showToast, ToastOverlay } = useToast();
  const [confirmLock, setConfirmLock] = useState(false);
  const [confirmReleaseId, setConfirmReleaseId] = useState<number | null>(null);

  // Division reassignment
  const [divisions, setDivisions] = useState<{ id: number; name: string }[]>([]);
  useEffect(() => {
    if (!token || !team?.id) return;
    fetch(`${API}/teams/${team.id}/divisions`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : [])
      .then((d: { id: number; name: string }[]) => setDivisions(d))
      .catch(() => {});
  }, [team?.id, token]);

  const reassignDivision = async (playerId: number, divisionId: number) => {
    try {
      const res = await fetch(`${API}/players/${playerId}/division`, {
        method: 'PUT', headers: authJson,
        body: JSON.stringify({ divisionId }),
      });
      if (res.ok) { showToast('Division updated'); onUpdate(); }
      else showToast('Failed to reassign', 'error');
    } catch { showToast('Network error', 'error'); }
  };

  const toggleRosterLock = async () => {
    const endpoint = isLocked ? 'unlock' : 'lock';
    await fetch(`${API}/my/team/roster/${endpoint}`, { method: 'PUT', headers: authJson });
    setConfirmLock(false);
    onUpdate();
  };

  const releasePlayer = async (playerId: number) => {
    const res = await fetch(`${API}/my/team/players/${playerId}`, { method: 'DELETE', headers: authJson });
    if (res.ok) {
      showToast('Player released to free agency');
      setConfirmReleaseId(null);
      onUpdate();
    } else showToast('Failed to release player', 'error');
  };

  const startEdit = ( p: Player) => {
    setEditingId(p.id);
    setEditPosition(p.teamPosition || p.team_position || p.position || '');
    setEditNumber(p.number?.toString() || '');
  };

  const cancelEdit = () => {
    setEditingId(null);
    setEditPosition('');
    setEditNumber('');
  };

  const saveEdit = async (playerId: number) => {
    // Duplicate jersey number check
    if (editNumber) {
      const num = parseInt(editNumber);
      const dup = (team.roster || []).find(( p: Player) => p.id !== playerId && p.number === num);
      if (dup) {
        const dupName = dup.name || `${dup.firstName || dup.firstName || ''} ${dup.lastName || dup.lastName || ''}`.trim();
        showToast(`#${num} is already assigned to ${dupName}`, 'error');
        return;
      }
    }
    setSaving(true);
    try {
      const res = await fetch(`${API}/my/team/players/${playerId}/football-profile`, {
        method: 'PUT',
        headers: authJson,
        body: JSON.stringify({
          position: editPosition,
          number: editNumber === '' ? null : editNumber
        }),
      });
      if (res.ok) {
        showToast('Player updated');
        setEditingId(null);
        onUpdate();
      } else {
        const data = await res.json().catch(() => ({}));
        showToast(data.message || 'Failed to update', 'error');
      }
    } catch { showToast('Network error', 'error'); }
    setSaving(false);
  };

  const [sortBy, setSortBy] = useState<'division' | 'position' | 'alpha'>('division');

  const POSITIONS = ['QB', 'RB', 'WR', 'TE', 'OL', 'DL', 'LB', 'CB', 'S', 'K', 'P', 'ATH'];

  const sortedRoster = [...(team.roster || [])].sort((a: Player, b: Player) => {
    if (sortBy === 'division') {
      const divA = (a.divisionName || a.division_name || 'ZZZ').toLowerCase();
      const divB = (b.divisionName || b.division_name || 'ZZZ').toLowerCase();
      return divA.localeCompare(divB);
    }
    if (sortBy === 'position') {
      const posA = (a.teamPosition || a.team_position || a.position || 'ZZZ').toUpperCase();
      const posB = (b.teamPosition || b.team_position || b.position || 'ZZZ').toUpperCase();
      return posA.localeCompare(posB);
    }
    const nameA = (a.name || `${a.firstName || a.firstName || ''} ${a.lastName || a.lastName || ''}`).toLowerCase();
    const nameB = (b.name || `${b.firstName || b.firstName || ''} ${b.lastName || b.lastName || ''}`).toLowerCase();
    return nameA.localeCompare(nameB);
  });

  return (
    <div className="space-y-6">
      {ToastOverlay}

      <div className="flex items-center justify-between">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">
          Team Roster <span className="text-zinc-500 text-sm ml-2">({rosterCount})</span>
        </h3>
        <div className="flex items-center gap-2">
          {confirmLock ? (
            <div className="flex items-center gap-2">
              <span className="text-xs text-zinc-400">{isLocked ? 'Unlock roster?' : 'Lock roster?'}</span>
              <button onClick={toggleRosterLock} className="px-3 py-1.5 bg-yellow-500 text-black text-[10px] font-bold uppercase rounded-lg">Yes</button>
              <button onClick={() => setConfirmLock(false)} className="px-3 py-1.5 bg-zinc-700 text-zinc-300 text-[10px] font-bold uppercase rounded-lg">No</button>
            </div>
          ) : (
            <button
              onClick={() => setConfirmLock(true)}
              className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold uppercase transition-all ${
                isLocked
                  ? 'bg-green-500/10 text-green-400 border border-green-500/20 hover:bg-green-500/20'
                  : 'bg-red-500/10 text-red-400 border border-red-500/20 hover:bg-red-500/20'
              }`}
            >
              {isLocked ? <><Unlock className="w-3.5 h-3.5" /> Unlock Roster</> : <><Lock className="w-3.5 h-3.5" /> Lock Roster</>}
            </button>
          )}
        </div>
      </div>

      {/* Sort Controls */}
      <div className="flex items-center gap-2">
        <span className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Sort by:</span>
        {(['division', 'position', 'alpha'] as const).map(s => (
          <button
            key={s}
            onClick={() => setSortBy(s)}
            className={`px-3 py-1 rounded-lg text-[10px] font-bold uppercase tracking-wider transition-all ${
              sortBy === s
                ? 'bg-yellow-500/10 text-yellow-500 border border-yellow-500/20'
                : 'bg-zinc-800 text-zinc-500 border border-zinc-800 hover:text-white'
            }`}
          >
            {s === 'alpha' ? 'A–Z' : s === 'division' ? 'Division' : 'Position'}
          </button>
        ))}
      </div>

      {isLocked && (
        <div className="flex items-center gap-2 bg-red-500/5 border border-red-500/20 px-4 py-3 rounded-xl">
          <AlertTriangle className="w-4 h-4 text-red-400 shrink-0" />
          <p className="text-sm text-red-400">Roster is locked. No new joins allowed. Editing and removals are still permitted.</p>
        </div>
      )}

      {rosterCount === 0 ? (
        <div className="text-center py-12">
          <Users className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
          <p className="text-zinc-500 text-sm">No players on the roster yet.</p>
        </div>
      ) : (
        <div className="bg-zinc-800/20 rounded-xl overflow-hidden border border-zinc-800">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
                  <th className="px-4 py-3">Player</th>
                  <th className="px-4 py-3">Division</th>
                  <th className="px-4 py-3">Position</th>
                  <th className="px-4 py-3">Jersey #</th>
                  <th className="px-4 py-3">Player Card</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {sortedRoster.map(( p: Player) => (
                  <tr key={p.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                    <td className="px-4 py-3">
                      <p className="text-sm font-bold text-white">{p.name || `${p.firstName || p.firstName || ''} ${p.lastName || p.lastName || ''}`}</p>
                      <span className="text-[10px] font-mono text-zinc-500">{p.playerTag || p.player_tag || ''}</span>
                    </td>

                    {/* Division — dropdown for reassignment */}
                    <td className="px-4 py-3">
                      {divisions.length > 0 ? (
                        <select
                          value={divisions.find(d => d.name === (p.divisionName || p.division_name))?.id || ''}
                          onChange={e => { if (e.target.value) reassignDivision(p.id, Number(e.target.value)); }}
                          className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-24 appearance-none cursor-pointer"
                        >
                          <option value="">—</option>
                          {divisions.map(d => <option key={d.id} value={d.id}>{d.name}</option>)}
                        </select>
                      ) : (
                        <span className="text-xs text-zinc-300">{p.divisionName || p.division_name || '—'}</span>
                      )}
                    </td>

                    {/* Position — shows teamPosition (coach-assigned) with fallback to self-declared */}
                    <td className="px-4 py-3">
                      {editingId === p.id ? (
                        <select
                          value={editPosition}
                          onChange={e => setEditPosition(e.target.value)}
                          className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-20"
                        >
                          <option value="">—</option>
                          {POSITIONS.map(pos => <option key={pos} value={pos}>{pos}</option>)}
                        </select>
                      ) : (
                        <div>
                          <span className="text-xs text-zinc-300">{p.teamPosition || p.team_position || p.position || '—'}</span>
                          {(p.teamPosition || p.team_position) && p.position && (p.teamPosition || p.team_position) !== p.position && (
                            <span className="block text-[9px] text-zinc-600" title="Player's self-declared position">Self: {p.position}</span>
                          )}
                        </div>
                      )}
                    </td>

                    {/* Jersey # */}
                    <td className="px-4 py-3">
                      {editingId === p.id ? (
                        <input
                          type="number"
                          min={0}
                          max={99}
                          value={editNumber}
                          onChange={e => setEditNumber(e.target.value)}
                          className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-16 text-center"
                          placeholder="#"
                        />
                      ) : (
                        <span className="w-7 h-7 rounded bg-zinc-700 flex items-center justify-center text-[11px] font-bold text-zinc-300">
                          {p.number ?? '—'}
                        </span>
                      )}
                    </td>

                    {/* Player Card Status */}
                    <td className="px-4 py-3">
                      {(p.isVerified || p.isVerified) ? (
                        <span className="inline-flex items-center gap-1 text-[10px] font-bold uppercase tracking-widest text-green-400 bg-green-500/10 px-2 py-1 rounded border border-green-500/20">
                          <ShieldCheck className="w-3 h-3" /> Active
                        </span>
                      ) : (
                        <button
                          className="inline-flex items-center gap-1 text-[10px] font-bold uppercase tracking-widest text-amber-400 bg-amber-500/10 px-2 py-1 rounded border border-amber-500/20 hover:bg-amber-500/20 transition-colors cursor-pointer"
                          onClick={() => onNavigate ? onNavigate('payments') : showToast('Payment flow will be connected when Stripe is configured')}
                          title="Player card not active — go to Payments to initiate checkout"
                        >
                          <CreditCard className="w-3 h-3" /> Pay for Card
                        </button>
                      )}
                    </td>

                    {/* Actions */}
                    <td className="px-4 py-3 text-right">
                      <div className="flex items-center justify-end gap-2">
                        {editingId === p.id ? (
                          <>
                            <button
                              onClick={() => saveEdit(p.id)}
                              disabled={saving}
                              className="px-2 py-1 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded hover:bg-green-500/20 transition-all border border-green-500/20 disabled:opacity-50"
                            >
                              <Save className="w-3 h-3" />
                            </button>
                            <button
                              onClick={cancelEdit}
                              className="px-2 py-1 bg-zinc-700 text-zinc-400 text-[10px] rounded hover:bg-zinc-600 transition-all"
                            >
                              <X className="w-3 h-3" />
                            </button>
                          </>
                        ) : (
                          <button
                            onClick={() => startEdit(p)}
                            className="px-2 py-1 bg-zinc-800 text-zinc-400 text-[10px] font-bold uppercase rounded hover:bg-zinc-700 hover:text-white transition-all border border-zinc-700"
                            title="Edit position & jersey"
                          >
                            <Edit3 className="w-3 h-3" />
                          </button>
                        )}
                        {confirmReleaseId === p.id ? (
                          <div className="flex items-center gap-1">
                            <span className="text-[9px] text-red-400">Release?</span>
                            <button onClick={() => releasePlayer(p.id)} className="px-2 py-1 bg-red-500 text-white text-[9px] font-bold uppercase rounded">Yes</button>
                            <button onClick={() => setConfirmReleaseId(null)} className="px-2 py-1 bg-zinc-700 text-zinc-300 text-[9px] font-bold uppercase rounded">No</button>
                          </div>
                        ) : (
                          <button
                            onClick={() => setConfirmReleaseId(p.id)}
                            className="px-3 py-1 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded hover:bg-red-500/20 transition-all border border-red-500/20"
                          >
                            Remove
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
