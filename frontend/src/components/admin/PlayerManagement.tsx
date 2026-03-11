import React, { useState, useEffect } from 'react';
import { Plus, Save, Edit2, Search, Users, RefreshCw, Trash2, CheckCircle, XCircle, BarChart3 } from 'lucide-react';
import { cn } from '../../lib/utils';
import type { Player, TeamStandings } from '../../types';
import { API_URL as API } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';

const STATUSES = ['', 'ON_TEAM', 'FREE_AGENT', 'PENDING_TRANSFER', 'PENDING_MATCH', 'INACTIVE'];
const POSITIONS = ['', 'QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'ATH'];

const PlayerManagement = ({ teams, onUpdate }: { teams: TeamStandings[]; onUpdate: () => void }) => {
  const { t } = useLanguage();
  const [editingPlayer, setEditingPlayer] = useState<any | null>(null);
  const [allPlayers, setAllPlayers] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState('');
  const [positionFilter, setPositionFilter] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [teamFilter, setTeamFilter] = useState('');
  const [verifiedFilter, setVerifiedFilter] = useState('');
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'error' } | null>(null);
  const [statsForm, setStatsForm] = useState<Record<string, number>>({}); 
  const [savingStats, setSavingStats] = useState(false);
  const token = localStorage.getItem('dtached_token');

  const authHeaders = {
    'Content-Type': 'application/json',
    Authorization: `Bearer ${token}`,
  };

  const showToast = (message: string, type: 'success' | 'error' = 'success') => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 3000);
  };

  const loadPlayers = () => {
    setLoading(true);
    let url = `${API}/admin/players`;
    const params = new URLSearchParams();
    if (statusFilter) params.set('status', statusFilter);
    if (positionFilter) params.set('position', positionFilter);
    if (params.toString()) url += '?' + params.toString();

    fetch(url, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : [])
      .then(data => { setAllPlayers(data); setLoading(false); })
      .catch(() => { setAllPlayers([]); setLoading(false); });
  };

  useEffect(() => { loadPlayers(); }, [statusFilter, positionFilter]);

  const deletePlayer = async (playerId: number) => {
    if (!confirm('Permanently delete this player?')) return;
    try {
      const res = await fetch(`${API}/admin/players/${playerId}`, { method: 'DELETE', headers: authHeaders });
      if (res.ok) { showToast('Player deleted'); loadPlayers(); onUpdate(); }
      else showToast('Failed to delete player', 'error');
    } catch { showToast('Network error', 'error'); }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingPlayer) return;

    const payload = {
      firstName: editingPlayer.firstName || '',
      lastName: editingPlayer.lastName || '',
      position: editingPlayer.position || '',
      jerseyNumber: editingPlayer.number ?? null,
      teamId: editingPlayer.team_id || editingPlayer.teamId || null,
      dob: editingPlayer.dob || '',
      gender: editingPlayer.gender || '',
    };

    try {
      const res = await fetch(editingPlayer.id ? `${API}/admin/players/${editingPlayer.id}` : `${API}/admin/players`, {
        method: editingPlayer.id ? 'PUT' : 'POST',
        headers: authHeaders,
        body: JSON.stringify(payload)
      });
      if (!res.ok) throw new Error('Failed to save player');
      showToast(editingPlayer.id ? 'Player updated' : 'Player created');
      setEditingPlayer(null);
      onUpdate();
      loadPlayers();
    } catch (e: any) {
      showToast(e.message || 'Failed to save player', 'error');
    }
  };

  const STAT_FIELDS = [
    { key: 'totalYards', label: 'Total Yards' },
    { key: 'totalCatches', label: 'Catches' },
    { key: 'totalTouchdowns', label: 'Touchdowns' },
    { key: 'totalInterceptions', label: 'Interceptions' },
    { key: 'totalPassYards', label: 'Pass Yards' },
    { key: 'totalPassAttempts', label: 'Pass Att' },
    { key: 'totalPassCompletions', label: 'Pass Comp' },
    { key: 'totalSacks', label: 'Sacks' },
  ];

  const saveStats = async () => {
    if (!editingPlayer?.id) return;
    setSavingStats(true);
    try {
      const res = await fetch(`${API}/admin/stats/update`, {
        method: 'POST', headers: authHeaders,
        body: JSON.stringify({ playerId: editingPlayer.id, stats: statsForm }),
      });
      if (res.ok) showToast('Stats updated');
      else showToast('Failed to save stats', 'error');
    } catch { showToast('Network error', 'error'); }
    setSavingStats(false);
  };

  // Client-side filters (search, team, verified)
  const displayPlayers = allPlayers.filter(p => {
    if (searchQuery.trim()) {
      const q = searchQuery.toLowerCase();
      const name = (p.firstName || '') + ' ' + (p.lastName || '') + ' ' + (p.name || '');
      if (!name.toLowerCase().includes(q) && !(p.position || '').toLowerCase().includes(q)) return false;
    }
    if (teamFilter) {
      const playerTeamId = String(p.team?.id || p.teamId || p.team_id || '');
      if (playerTeamId !== teamFilter) return false;
    }
    if (verifiedFilter === 'VERIFIED' && !p.isVerified) return false;
    if (verifiedFilter === 'UNVERIFIED' && p.isVerified) return false;
    return true;
  });

  const statusBadge = (status: string) => {
    const colors: Record<string, string> = {
      ON_TEAM: 'bg-green-500/10 text-green-400',
      FREE_AGENT: 'bg-blue-500/10 text-blue-400',
      PENDING_TRANSFER: 'bg-orange-500/10 text-orange-400',
      PENDING_MATCH: 'bg-pink-500/10 text-pink-400',
      INACTIVE: 'bg-zinc-500/10 text-zinc-400',
    };
    return colors[status] || 'bg-zinc-500/10 text-zinc-400';
  };

  return (
    <div className="space-y-6">
      {toast && (
        <div className={cn(
          "fixed top-6 right-6 z-50 px-5 py-3 rounded-xl text-sm font-bold shadow-2xl",
          toast.type === 'success' ? 'bg-green-500 text-black' : 'bg-red-500 text-white'
        )}>
          {toast.message}
        </div>
      )}

      <div className="flex justify-between items-center flex-wrap gap-3">
        <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">Player Management</h3>
        <div className="flex items-center gap-2">
          <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest">{displayPlayers.length} players</span>
          <button
            onClick={() => setEditingPlayer({ firstName: '', lastName: '', number: 0, position: 'WR', team_id: null, dob: '', gender: 'Boy' })}
            className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs hover:bg-yellow-400 transition-all"
          >
            <Plus className="w-4 h-4" /> Create Profile
          </button>
        </div>
      </div>

      {/* Filters */}
      <div className="flex items-center gap-3 flex-wrap">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
          <input
            type="text"
            placeholder="Search by name or position..."
            value={searchQuery}
            onChange={e => setSearchQuery(e.target.value)}
            className="w-full pl-10 pr-4 py-2 bg-zinc-800 border border-zinc-700 rounded-xl text-sm text-white placeholder:text-zinc-600"
          />
        </div>
        <select
          value={statusFilter}
          onChange={e => setStatusFilter(e.target.value)}
          className="bg-zinc-800 border border-zinc-700 rounded-xl px-4 py-2 text-xs text-white"
        >
          <option value="">{t('filter.all_statuses')}</option>
          {STATUSES.filter(Boolean).map(s => <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>)}
        </select>
        <select
          value={positionFilter}
          onChange={e => setPositionFilter(e.target.value)}
          className="bg-zinc-800 border border-zinc-700 rounded-xl px-4 py-2 text-xs text-white"
        >
          <option value="">{t('filter.all_positions')}</option>
          {POSITIONS.filter(Boolean).map(p => <option key={p} value={p}>{p}</option>)}
        </select>
        <select
          value={teamFilter}
          onChange={e => setTeamFilter(e.target.value)}
          className="bg-zinc-800 border border-zinc-700 rounded-xl px-4 py-2 text-xs text-white"
        >
          <option value="">{t('filter.all_teams')}</option>
          {teams.map(t => <option key={t.id} value={String(t.id)}>{t.name}</option>)}
        </select>
        <select
          value={verifiedFilter}
          onChange={e => setVerifiedFilter(e.target.value)}
          className="bg-zinc-800 border border-zinc-700 rounded-xl px-4 py-2 text-xs text-white"
        >
          <option value="">{t('filter.all_verification')}</option>
          <option value="VERIFIED">{t('common.verified')}</option>
          <option value="UNVERIFIED">{t('common.unverified')}</option>
        </select>
        <button onClick={loadPlayers} className="text-zinc-500 hover:text-white p-1"><RefreshCw className="w-4 h-4" /></button>
      </div>

      {/* Edit/Create Form */}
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
              {POSITIONS.filter(Boolean).map(p => <option key={p} value={p}>{p}</option>)}
            </select>
            <select
              className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white"
              value={editingPlayer.team_id || editingPlayer.teamId || ''}
              onChange={e => {
                const selectedId = parseInt(e.target.value);
                const team = teams.find(t => t.id === selectedId);
                setEditingPlayer({...editingPlayer, team_id: team?.id || null, teamId: team?.id || null});
              }}
            >
              <option value="">{t('filter.no_team')}</option>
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
              <option value="Boy">{t('form.boy')}</option>
              <option value="Girl">{t('form.girl')}</option>
            </select>
          </div>

          {/* Stats Section — only for existing players */}
          {editingPlayer.id && (
            <div className="border-t border-zinc-700 pt-4 space-y-3">
              <div className="flex items-center justify-between">
                <h5 className="text-[10px] font-black text-zinc-400 uppercase tracking-widest flex items-center gap-1.5"><BarChart3 className="w-3 h-3" /> Player Stats</h5>
                <button type="button" onClick={saveStats} disabled={savingStats} className="px-4 py-1.5 bg-blue-500/10 text-blue-400 text-[10px] font-bold uppercase rounded-lg hover:bg-blue-500/20 disabled:opacity-50 flex items-center gap-1">
                  <Save className="w-3 h-3" /> {savingStats ? 'Saving...' : 'Save Stats'}
                </button>
              </div>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                {STAT_FIELDS.map(({ key, label }) => (
                  <div key={key} className="space-y-0.5">
                    <label className="text-[8px] text-zinc-600 uppercase font-bold">{label}</label>
                    <input
                      type="number" min="0"
                      className="w-full bg-zinc-900 border border-zinc-700 rounded-lg px-3 py-2 text-sm text-white"
                      value={statsForm[key] ?? ''}
                      onChange={e => setStatsForm({ ...statsForm, [key]: parseInt(e.target.value) || 0 })}
                    />
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="flex justify-end gap-3">
            <button type="button" onClick={() => setEditingPlayer(null)} className="px-6 py-2 text-zinc-500 font-bold text-xs uppercase">Cancel</button>
            <button type="submit" className="px-6 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs uppercase flex items-center gap-2">
              <Save className="w-4 h-4" /> Save Profile
            </button>
          </div>
        </form>
      )}

      {/* Player List */}
      {loading ? (
        <div className="flex justify-center py-8"><div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" /></div>
      ) : displayPlayers.length > 0 ? (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
          {displayPlayers.map((p: any) => (
            <div key={p.id} className="bg-zinc-800/40 border border-zinc-700/50 rounded-2xl p-4 group">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 rounded-xl bg-zinc-700 overflow-hidden flex items-center justify-center">
                    {(p.photoUrl || p.photo_url || p.photo) ? (
                      <img src={p.photoUrl || p.photo_url || p.photo} className="w-full h-full object-cover" alt="" onError={(e) => { (e.target as HTMLImageElement).style.display = 'none'; }} />
                    ) : (
                      <svg className="w-5 h-5 text-zinc-600" fill="currentColor" viewBox="0 0 24 24"><path d="M12 12c2.7 0 4.8-2.1 4.8-4.8S14.7 2.4 12 2.4 7.2 4.5 7.2 7.2 9.3 12 12 12zm0 2.4c-3.2 0-9.6 1.6-9.6 4.8v2.4h19.2v-2.4c0-3.2-6.4-4.8-9.6-4.8z"/></svg>
                    )}
                  </div>
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-bold text-white truncate">
                      {p.firstName || p.name?.split(' ')[0] || ''} {p.lastName || p.name?.split(' ').slice(1).join(' ') || ''}
                    </p>
                    <div className="flex items-center gap-2 mt-0.5 flex-wrap">
                      <span className={`px-2 py-0.5 rounded text-[8px] font-black uppercase ${statusBadge(p.status)}`}>
                        {(p.status || 'N/A').replace(/_/g, ' ')}
                      </span>
                      {p.position && <span className="text-[9px] text-yellow-500 font-bold">{p.position}</span>}
                      {p.number != null && <span className="text-[9px] text-zinc-500">#{p.number}</span>}
                      {p.isVerified ? (
                        <span className="flex items-center gap-0.5 text-[8px] text-green-400 font-bold"><CheckCircle className="w-2.5 h-2.5" /> Verified</span>
                      ) : (
                        <span className="flex items-center gap-0.5 text-[8px] text-red-400 font-bold"><XCircle className="w-2.5 h-2.5" /> Unverified</span>
                      )}
                    </div>
                  </div>
                </div>
                <div className="flex flex-col gap-1 opacity-0 group-hover:opacity-100 transition-opacity">
                  <button
                    onClick={() => {
                      const player = {
                        ...p,
                        firstName: p.firstName || p.name?.split(' ')[0] || '',
                        lastName: p.lastName || p.name?.split(' ').slice(1).join(' ') || '',
                        team_id: p.team?.id || p.teamId || p.team_id || null,
                        gender: p.gender || 'Boy',
                        dob: p.dob || '',
                      };
                      setEditingPlayer(player);
                      setStatsForm({
                        totalYards: p.totalYards || p.total_yards || 0,
                        totalCatches: p.totalCatches || p.total_catches || 0,
                        totalTouchdowns: p.totalTouchdowns || p.total_touchdowns || 0,
                        totalInterceptions: p.totalInterceptions || p.total_interceptions || 0,
                        totalPassYards: p.totalPassYards || p.total_pass_yards || 0,
                        totalPassAttempts: p.totalPassAttempts || p.total_pass_attempts || 0,
                        totalPassCompletions: p.totalPassCompletions || p.total_pass_completions || 0,
                        totalSacks: p.totalSacks || p.total_sacks || 0,
                      });
                    }}
                    className="p-1.5 text-zinc-500 hover:text-yellow-500 transition-colors"
                    title="Edit"
                  >
                    <Edit2 className="w-3.5 h-3.5" />
                  </button>
                  {!p.isVerified && (
                    <button
                      onClick={async () => {
                        try {
                          const res = await fetch(`${API}/admin/players/${p.id}/verify`, {
                            method: 'POST', headers: authHeaders,
                          });
                          if (res.ok) { showToast('Player verified (grace)'); loadPlayers(); }
                          else showToast('Failed to verify', 'error');
                        } catch { showToast('Network error', 'error'); }
                      }}
                      className="p-1.5 text-zinc-500 hover:text-green-400 transition-colors"
                      title="Grace Verify"
                    >
                      <CheckCircle className="w-3.5 h-3.5" />
                    </button>
                  )}
                  <button onClick={() => deletePlayer(p.id)} className="p-1.5 text-zinc-500 hover:text-red-400 transition-colors" title="Delete">
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
              <div className="mt-2 text-[9px] text-zinc-500 space-y-0.5">
                {(p.team?.name || p.team_name) && <p><Users className="w-3 h-3 inline mr-1" />{p.team?.name || p.team_name}</p>}
                {p.city && <p>{p.city}{p.provinceState ? `, ${p.provinceState}` : ''}</p>}
              </div>
            </div>
          ))}
        </div>
      ) : (
        <div className="p-12 text-center border border-zinc-800 border-dashed rounded-2xl">
          <Search className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-zinc-500 font-medium italic">No players match your filters.</p>
        </div>
      )}
    </div>
  );
};

export default PlayerManagement;
