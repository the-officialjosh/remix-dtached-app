import React, { useState, useEffect } from 'react';
import { Plus, Save, Edit2, CheckCircle, XCircle, Clock } from 'lucide-react';
import { cn } from '../../lib/utils';
import type { TeamStandings } from '../../types';
import { API_URL as API } from '../../lib/api';

const TeamManagement = ({ teams, onUpdate }: { teams: TeamStandings[]; onUpdate: () => void }) => {
  const [editingTeam, setEditingTeam] = useState<any | null>(null);
  const [adminTeams, setAdminTeams] = useState<any[]>([]);
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'error' } | null>(null);
  const token = localStorage.getItem('dtached_token');

  const authHeaders = {
    'Content-Type': 'application/json',
    Authorization: `Bearer ${token}`,
  };

  const showToast = (message: string, type: 'success' | 'error' = 'success') => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 3000);
  };

  const refreshTeams = () => {
    fetch(`${API}/admin/teams`, { headers: { Authorization: `Bearer ${token}` } })
      .then(res => res.ok ? res.json() : [])
      .then(setAdminTeams);
  };

  useEffect(() => {
    fetch(`${API}/admin/teams`, { headers: { Authorization: `Bearer ${token}` } })
      .then(res => res.ok ? res.json() : [])
      .then(setAdminTeams)
      .catch(() => setAdminTeams(teams as any[]));
  }, [teams, token]);

  const handleApprove = async (teamId: number) => {
    try {
      const res = await fetch(`${API}/admin/teams/${teamId}/approve`, {
        method: 'PUT', headers: authHeaders,
      });
      if (!res.ok) throw new Error('Failed to approve team');
      showToast('Team approved successfully');
      onUpdate();
      refreshTeams();
    } catch (e: any) {
      showToast(e.message || 'Failed to approve team', 'error');
    }
  };

  const handleReject = async (teamId: number) => {
    try {
      const res = await fetch(`${API}/admin/teams/${teamId}/reject`, {
        method: 'PUT', headers: authHeaders,
      });
      if (!res.ok) throw new Error('Failed to reject team');
      showToast('Team rejected');
      onUpdate();
      refreshTeams();
    } catch (e: any) {
      showToast(e.message || 'Failed to reject team', 'error');
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingTeam) return;

    const payload = {
      name: editingTeam.name,
      type: editingTeam.type || '7v7',
      division: editingTeam.division || 'Elite',
      city: editingTeam.city || '',
      provinceState: editingTeam.provinceState || editingTeam.province_state || '',
      bio: editingTeam.bio || '',
    };

    try {
      const res = await fetch(editingTeam?.id ? `${API}/admin/teams/${editingTeam.id}` : `${API}/admin/teams`, {
        method: editingTeam?.id ? 'PUT' : 'POST',
        headers: authHeaders,
        body: JSON.stringify(payload)
      });
      if (!res.ok) throw new Error('Failed to save team');
      showToast(editingTeam.id ? 'Team updated' : 'Team created');
      setEditingTeam(null);
      onUpdate();
      refreshTeams();
    } catch (e: any) {
      showToast(e.message || 'Failed to save team', 'error');
    }
  };

  const statusIcon = (status: string) => {
    switch (status?.toUpperCase()) {
      case 'APPROVED': return <CheckCircle className="w-3 h-3 text-green-500" />;
      case 'REJECTED': return <XCircle className="w-3 h-3 text-red-500" />;
      default: return <Clock className="w-3 h-3 text-yellow-500" />;
    }
  };

  const displayTeams = adminTeams.length > 0 ? adminTeams : teams;

  return (
    <div className="space-y-6">
      {/* Toast */}
      {toast && (
        <div className={cn(
          "fixed top-6 right-6 z-50 px-5 py-3 rounded-xl text-sm font-bold shadow-2xl transition-all animate-in slide-in-from-right",
          toast.type === 'success' ? 'bg-green-500 text-black' : 'bg-red-500 text-white'
        )}>
          {toast.message}
        </div>
      )}

      <div className="flex justify-between items-center">
        <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">Team Management</h3>
        <button 
          onClick={() => setEditingTeam({ name: '', type: '7v7', division: 'Elite', city: '', provinceState: '', bio: '' })}
          className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs hover:bg-yellow-400 transition-all"
        >
          <Plus className="w-4 h-4" /> Add Team
        </button>
      </div>

      {editingTeam && (
        <form onSubmit={handleSave} className="bg-zinc-800/50 p-6 rounded-3xl border border-zinc-700 space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <input 
              placeholder="Team Name" 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingTeam.name || ''}
              onChange={e => setEditingTeam({...editingTeam, name: e.target.value})}
              required
            />
            <select 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingTeam.type || '7v7'}
              onChange={e => setEditingTeam({...editingTeam, type: e.target.value})}
            >
              <option value="7v7">7v7</option>
              <option value="Flag">Flag</option>
            </select>
            <select 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingTeam.division || 'Elite'}
              onChange={e => setEditingTeam({...editingTeam, division: e.target.value as any})}
            >
              <option value="Elite">Elite</option>
              <option value="16U">16U</option>
              <option value="14U">14U</option>
            </select>
            <input 
              placeholder="City" 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingTeam.city || ''}
              onChange={e => setEditingTeam({...editingTeam, city: e.target.value})}
            />
            <input 
              placeholder="Province / State" 
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingTeam.provinceState || editingTeam.province_state || ''}
              onChange={e => setEditingTeam({...editingTeam, provinceState: e.target.value})}
            />
          </div>
          <textarea 
            placeholder="Team Bio" 
            className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white h-24"
            value={editingTeam.bio || ''}
            onChange={e => setEditingTeam({...editingTeam, bio: e.target.value})}
          />
          <div className="flex justify-end gap-3">
            <button type="button" onClick={() => setEditingTeam(null)} className="px-6 py-2 text-zinc-500 font-bold text-xs uppercase">Cancel</button>
            <button type="submit" className="px-6 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs uppercase flex items-center gap-2">
              <Save className="w-4 h-4" /> Save Team
            </button>
          </div>
        </form>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {displayTeams.map((team: any) => (
          <div key={team.id} className="bg-zinc-900/50 p-4 rounded-2xl border border-zinc-800 group">
            <div className="flex justify-between items-start mb-3">
              <div>
                <p className="text-white font-bold">{team.name}</p>
                <p className="text-[10px] text-zinc-500 uppercase font-bold">{team.type || '7V7'} • {team.division} • {team.city || 'No City'}</p>
              </div>
              <div className="flex items-center gap-1">
                {statusIcon(team.status)}
                <span className={cn(
                  "text-[9px] font-black uppercase tracking-widest",
                  team.status === 'APPROVED' ? 'text-green-500' : team.status === 'REJECTED' ? 'text-red-500' : 'text-yellow-500'
                )}>{team.status || 'PENDING'}</span>
              </div>
            </div>
            {(team.invite_code || team.inviteCode) && (
              <p className="text-[10px] text-zinc-600 font-mono mb-2">Code: {team.inviteCode || team.invite_code}</p>
            )}
            {(team.coachName || team.coach_name) && (
              <p className="text-[10px] text-zinc-500 mb-2">Coach: {team.coachName || team.coach_name}</p>
            )}
            {(!team.status || team.status === 'PENDING') && (
              <div className="flex gap-2 mt-2">
                <button onClick={() => handleApprove(team.id)} className="flex-1 py-1.5 bg-green-500/10 text-green-500 text-[10px] font-bold uppercase rounded-lg hover:bg-green-500/20 transition-all">
                  Approve
                </button>
                <button onClick={() => handleReject(team.id)} className="flex-1 py-1.5 bg-red-500/10 text-red-500 text-[10px] font-bold uppercase rounded-lg hover:bg-red-500/20 transition-all">
                  Reject
                </button>
              </div>
            )}
            <button onClick={() => setEditingTeam(team)} className="mt-2 p-2 text-zinc-500 hover:text-yellow-500 transition-colors w-full flex items-center justify-center gap-1 text-[10px] uppercase font-bold">
              <Edit2 className="w-3 h-3" /> Edit
            </button>
          </div>
        ))}
      </div>
    </div>
  );
};

export default TeamManagement;
