import React, { useState } from 'react';
import { Plus, Save, Shield, Edit2 } from 'lucide-react';
import type { Player, TeamStandings } from '../../types';
import { API_URL as API } from '../../lib/api';

const PlayerManagement = ({ players, teams, onUpdate }: { players: Player[]; teams: TeamStandings[]; onUpdate: () => void }) => {
  const [editingPlayer, setEditingPlayer] = useState<any | null>(null);
  const token = localStorage.getItem('dtached_token');

  const authHeaders = {
    'Content-Type': 'application/json',
    Authorization: `Bearer ${token}`,
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingPlayer) return;

    const payload = {
      firstName: editingPlayer.firstName || '',
      lastName: editingPlayer.lastName || '',
      position: editingPlayer.position || '',
      jerseyNumber: editingPlayer.number ?? null,
      teamId: editingPlayer.team_id || null,
      dob: editingPlayer.dob || '',
      gender: editingPlayer.gender || '',
    };

    await fetch(editingPlayer.id ? `${API}/admin/players/${editingPlayer.id}` : `${API}/admin/players`, {
      method: editingPlayer.id ? 'PUT' : 'POST',
      headers: authHeaders,
      body: JSON.stringify(payload)
    });

    setEditingPlayer(null);
    onUpdate();
  };

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">Player Profiles</h3>
        <button 
          onClick={() => setEditingPlayer({ firstName: '', lastName: '', number: 0, position: 'WR', team_name: '', team_id: null, dob: '', gender: 'Boy' })}
          className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs hover:bg-yellow-400 transition-all"
        >
          <Plus className="w-4 h-4" /> Create Profile
        </button>
      </div>

      {editingPlayer && (
        <form onSubmit={handleSave} className="bg-zinc-800/50 p-6 rounded-3xl border border-zinc-700 space-y-4">
          <div className="grid grid-cols-2 md:grid-cols-3 gap-4">
            <input 
              placeholder="First Name" 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingPlayer.firstName || ''}
              onChange={e => setEditingPlayer({...editingPlayer, firstName: e.target.value})}
              required
            />
            <input 
              placeholder="Last Name" 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingPlayer.lastName || ''}
              onChange={e => setEditingPlayer({...editingPlayer, lastName: e.target.value})}
              required
            />
            <input 
              type="number"
              placeholder="Number" 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingPlayer.number ?? ''}
              onChange={e => setEditingPlayer({...editingPlayer, number: parseInt(e.target.value)})}
            />
            <select 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingPlayer.position || 'WR'}
              onChange={e => setEditingPlayer({...editingPlayer, position: e.target.value})}
            >
              <option value="QB">QB</option>
              <option value="WR">WR</option>
              <option value="RB">RB</option>
              <option value="DB">DB</option>
              <option value="LB">LB</option>
              <option value="TE">TE</option>
              <option value="DL">DL</option>
              <option value="OL">OL</option>
              <option value="K">K</option>
              <option value="ATH">ATH</option>
            </select>
            <select 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingPlayer.team_id || teams.find(t => t.name === editingPlayer.team_name)?.id || ''}
              onChange={e => {
                const selectedId = parseInt(e.target.value);
                const team = teams.find(t => t.id === selectedId);
                setEditingPlayer({...editingPlayer, team_name: team?.name, team_id: team?.id} as any);
              }}
            >
              <option value="">No Team</option>
              {teams.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
            </select>
            <input 
              type="date"
              placeholder="DOB" 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingPlayer.dob || ''}
              onChange={e => setEditingPlayer({...editingPlayer, dob: e.target.value})}
            />
            <select 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingPlayer.gender || 'Boy'}
              onChange={e => setEditingPlayer({...editingPlayer, gender: e.target.value})}
            >
              <option value="Boy">Boy</option>
              <option value="Girl">Girl</option>
            </select>
          </div>
          <div className="flex justify-end gap-3">
            <button type="button" onClick={() => setEditingPlayer(null)} className="px-6 py-2 text-zinc-500 font-bold text-xs uppercase">Cancel</button>
            <button type="submit" className="px-6 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs uppercase flex items-center gap-2">
              <Save className="w-4 h-4" /> Save Profile
            </button>
          </div>
        </form>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {players.map(player => (
          <div key={player.id} className="bg-zinc-900/50 p-4 rounded-2xl border border-zinc-800 flex justify-between items-center group">
            <div className="flex items-center gap-3">
              <div className="w-8 h-8 rounded-full bg-zinc-800 overflow-hidden">
                <img src={player.photo || ''} className="w-full h-full object-cover" onError={(e) => { (e.target as HTMLImageElement).style.display = 'none'; }} />
                {!player.photo && (
                  <svg className="w-5 h-5 text-zinc-600" fill="currentColor" viewBox="0 0 24 24"><path d="M12 12c2.7 0 4.8-2.1 4.8-4.8S14.7 2.4 12 2.4 7.2 4.5 7.2 7.2 9.3 12 12 12zm0 2.4c-3.2 0-9.6 1.6-9.6 4.8v2.4h19.2v-2.4c0-3.2-6.4-4.8-9.6-4.8z"/></svg>
                )}
              </div>
              <div>
                <p className="text-white font-bold text-xs">{player.name}</p>
                <div className="flex items-center gap-2">
                  <p className="text-[9px] text-zinc-500 uppercase font-bold">{player.team_name} • #{player.number}</p>
                  {player.jersey_confirmed === 1 && (
                    <Shield className="w-2 h-2 text-yellow-500" />
                  )}
                </div>
              </div>
            </div>
            <button
              onClick={() => setEditingPlayer({
                ...player,
                firstName: player.firstName || player.name?.split(' ')[0] || '',
                lastName: player.lastName || player.name?.split(' ').slice(1).join(' ') || '',
                team_id: teams.find(t => t.name === player.team_name)?.id || null,
                gender: player.gender || 'Boy',
                dob: player.dob || '',
              })}
              className="p-2 text-zinc-500 hover:text-yellow-500 transition-colors"
            >
              <Edit2 className="w-3 h-3" />
            </button>
          </div>
        ))}
      </div>
    </div>
  );
};

export default PlayerManagement;
