import React, { useState } from 'react';
import { Plus, Save, Edit2, Zap, Video, Camera, Link, Upload, Gamepad2 } from 'lucide-react';
import { cn } from '../../lib/utils';
import type { Player, TeamStandings, Game } from '../../types';
import { API_URL as API } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';

type Section = 'matchups' | 'stats' | 'livestream';

const GameManagement = ({ teams, games, players, onUpdate }: { teams: TeamStandings[]; games: Game[]; players?: Player[]; onUpdate: () => void }) => {
  const { t } = useLanguage();
  const [editingGame, setEditingGame] = useState<Partial<Game> | null>(null);
  const [section, setSection] = useState<Section>('matchups');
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

  // ── Stats state ──
  const [selectedPlayerId, setSelectedPlayerId] = useState<number | ''>('');
  const [stats, setStats] = useState({
    totalYards: 0, totalTouchdowns: 0, totalCatches: 0, totalInterceptions: 0,
    totalPassYards: 0, totalPassAttempts: 0, totalPassCompletions: 0, totalSacks: 0
  });
  const [saving, setSaving] = useState(false);

  // ── Livestream state ──
  const [selectedGameId, setSelectedGameId] = useState<number | ''>('');
  const [streamUrl, setStreamUrl] = useState('');
  const [homeScore, setHomeScore] = useState(0);
  const [awayScore, setAwayScore] = useState(0);
  const [currentDown, setCurrentDown] = useState(1);
  const [yardLine, setYardLine] = useState('');

  // ── Media state ──
  const [mediaUrl, setMediaUrl] = useState('');
  const [mediaType, setMediaType] = useState<'photo' | 'video'>('photo');

  const statLabels: Record<string, string> = {
    totalYards: 'Yards', totalTouchdowns: 'TDs', totalCatches: 'Catches', totalInterceptions: 'INTs',
    totalPassYards: 'Pass Yds', totalPassAttempts: 'Pass Att', totalPassCompletions: 'Pass Comp', totalSacks: 'Sacks'
  };

  const handleSaveGame = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await fetch(`${API}/admin/games`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({
          id: editingGame?.id || null,
          homeTeamId: editingGame?.home_team_id,
          awayTeamId: editingGame?.away_team_id,
          field: editingGame?.field,
          type: editingGame?.type,
          status: editingGame?.status,
          homeScore: editingGame?.home_score || 0,
          awayScore: editingGame?.away_score || 0,
        })
      });
      if (!res.ok) throw new Error('Failed to save game');
      showToast(editingGame?.id ? 'Game updated' : 'Game created');
      setEditingGame(null);
      onUpdate();
    } catch (e: any) {
      showToast(e.message || 'Failed to save game', 'error');
    }
  };

  const handleUpdateStats = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedPlayerId) return;
    setSaving(true);
    try {
      const res = await fetch(`${API}/admin/stats/update`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({ playerId: selectedPlayerId, stats })
      });
      if (!res.ok) throw new Error('Failed to update stats');
      showToast('Stats updated successfully');
      setStats({ totalYards: 0, totalTouchdowns: 0, totalCatches: 0, totalInterceptions: 0, totalPassYards: 0, totalPassAttempts: 0, totalPassCompletions: 0, totalSacks: 0 });
      onUpdate();
    } catch (e: any) {
      showToast(e.message || 'Failed to update stats', 'error');
    }
    setSaving(false);
  };

  const handleStreamUpdate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedGameId) return;
    try {
      const res = await fetch(`${API}/staff/games/${selectedGameId}/livestream`, {
        method: 'PUT',
        headers: authHeaders,
        body: JSON.stringify({ streamUrl, homeScore, awayScore, currentDown, yardLine }),
      });
      if (!res.ok) throw new Error('Failed to update stream');
      showToast('Livestream updated');
      onUpdate();
    } catch (e: any) {
      showToast(e.message || 'Failed to update stream', 'error');
    }
  };

  const handleMediaUpload = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await fetch(`${API}/staff/media`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({ url: mediaUrl, type: mediaType }),
      });
      if (!res.ok) throw new Error('Failed to upload media');
      showToast('Media uploaded');
      setMediaUrl('');
      onUpdate();
    } catch (e: any) {
      showToast(e.message || 'Upload failed', 'error');
    }
  };

  const selectedGame = games.find(g => g.id === selectedGameId);
  const allPlayers = players || [];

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

      {/* Section toggle */}
      <div className="flex items-center justify-between flex-wrap gap-3">
        <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">Games & Stats</h3>
        <div className="flex gap-1 bg-zinc-800 p-1 rounded-xl">
          {[
            { key: 'matchups' as Section, label: 'Matchups', icon: Plus },
            { key: 'stats' as Section, label: 'Stats', icon: Zap },
            { key: 'livestream' as Section, label: 'Live & Media', icon: Video },
          ].map(s => (
            <button
              key={s.key}
              onClick={() => setSection(s.key)}
              className={cn(
                "flex items-center gap-1 px-3 py-1.5 text-[10px] font-bold uppercase rounded-lg transition-all",
                section === s.key ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white'
              )}
            >
              <s.icon className="w-3 h-3" /> {s.label}
            </button>
          ))}
        </div>
      </div>

      {/* ═══════ MATCHUPS ═══════ */}
      {section === 'matchups' && (
        <div className="space-y-6">
          <div className="flex justify-end">
            <button
              onClick={() => setEditingGame({
                home_team_id: teams[0]?.id, away_team_id: teams[1]?.id,
                field: 'Field 1', type: '7v7', status: 'scheduled',
                home_score: 0, away_score: 0, start_time: new Date().toISOString()
              })}
              className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs hover:bg-yellow-400 transition-all"
            >
              <Plus className="w-4 h-4" /> Create Matchup
            </button>
          </div>

          {editingGame && (
            <form onSubmit={handleSaveGame} className="bg-zinc-800/50 p-6 rounded-3xl border border-zinc-700 space-y-4">
              <div className="grid grid-cols-2 md:grid-cols-3 gap-4">
                <select className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingGame.home_team_id || ''} onChange={e => setEditingGame({...editingGame, home_team_id: parseInt(e.target.value)})}>
                  <option value="">{t('game.home_team')}</option>
                  {teams.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
                </select>
                <select className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingGame.away_team_id || ''} onChange={e => setEditingGame({...editingGame, away_team_id: parseInt(e.target.value)})}>
                  <option value="">{t('game.away_team')}</option>
                  {teams.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
                </select>
                <select className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingGame.field || ''} onChange={e => setEditingGame({...editingGame, field: e.target.value})}>
                  <option value="">{t('game.select_field')}</option>
                  {['Field 1','Field 2','Field 3','Field 4','Field 5'].map(f => <option key={f} value={f}>{f}</option>)}
                </select>
                <select className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingGame.type || '7v7'} onChange={e => setEditingGame({...editingGame, type: e.target.value as any})}>
                  <option value="7v7">7v7</option>
                  <option value="Flag">{t('game.flag')}</option>
                </select>
                <select className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingGame.status || 'scheduled'} onChange={e => setEditingGame({...editingGame, status: e.target.value as any})}>
                  <option value="scheduled">{t('game.scheduled')}</option>
                  <option value="live">{t('game.live')}</option>
                  <option value="finished">{t('game.finished')}</option>
                </select>
                <input type="datetime-local" className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingGame.start_time?.slice(0, 16) || ''} onChange={e => setEditingGame({...editingGame, start_time: e.target.value})} />
                <div className="flex items-center gap-2">
                  <input type="number" placeholder="Home" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingGame.home_score ?? 0} onChange={e => setEditingGame({...editingGame, home_score: parseInt(e.target.value)})} />
                  <span className="text-zinc-500">-</span>
                  <input type="number" placeholder="Away" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingGame.away_score ?? 0} onChange={e => setEditingGame({...editingGame, away_score: parseInt(e.target.value)})} />
                </div>
              </div>
              <div className="flex justify-end gap-3">
                <button type="button" onClick={() => setEditingGame(null)} className="px-6 py-2 text-zinc-500 font-bold text-xs uppercase">Cancel</button>
                <button type="submit" className="px-6 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs uppercase flex items-center gap-2"><Save className="w-4 h-4" /> Save</button>
              </div>
            </form>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {games.map(game => (
              <div key={game.id} className="bg-zinc-900/50 p-4 rounded-2xl border border-zinc-800 flex justify-between items-center group">
                <div className="flex-1">
                  <div className="flex items-center justify-between mb-2">
                    <span className={cn("text-[8px] font-black uppercase tracking-widest px-2 py-0.5 rounded-full",
                      game.status === 'live' ? "bg-red-500 text-white animate-pulse" :
                      game.status === 'finished' ? "bg-zinc-700 text-zinc-300" : "bg-zinc-800 text-zinc-500"
                    )}>{game.status}</span>
                    <span className="text-[8px] text-zinc-500 font-bold uppercase">{game.field}</span>
                  </div>
                  <div className="flex items-center justify-between">
                    <div className="text-center"><p className="text-xs font-bold text-white">{game.home_team}</p><p className="text-lg font-mono font-black text-yellow-500">{game.home_score}</p></div>
                    <span className="text-zinc-700 font-black italic">VS</span>
                    <div className="text-center"><p className="text-xs font-bold text-white">{game.away_team}</p><p className="text-lg font-mono font-black text-yellow-500">{game.away_score}</p></div>
                  </div>
                </div>
                <button onClick={() => setEditingGame(game)} className="p-2 text-zinc-500 hover:text-yellow-500 transition-colors ml-4"><Edit2 className="w-4 h-4" /></button>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* ═══════ STATS ═══════ */}
      {section === 'stats' && (
        <form onSubmit={handleUpdateStats} className="space-y-6">
          <select
            className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-4 text-sm text-white"
            value={selectedPlayerId}
            onChange={e => setSelectedPlayerId(parseInt(e.target.value))}
            required
          >
            <option value="">{t('game.select_player')}</option>
            {allPlayers.map(p => <option key={p.id} value={p.id}>{p.name} ({p.team_name})</option>)}
          </select>

          <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
            {Object.entries(stats).map(([key, val]) => (
              <div key={key}>
                <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1 block">{statLabels[key] || key}</label>
                <input type="number" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white font-mono" value={val} onChange={e => setStats({...stats, [key]: parseInt(e.target.value) || 0})} />
              </div>
            ))}
          </div>

          <button type="submit" disabled={saving} className="w-full py-4 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all flex items-center justify-center gap-2 disabled:opacity-50">
            <Save className="w-5 h-5" /> {saving ? 'Updating...' : 'Submit Stats Update'}
          </button>
        </form>
      )}

      {/* ═══════ LIVESTREAM & MEDIA ═══════ */}
      {section === 'livestream' && (
        <div className="space-y-10">
          {/* Livestream */}
          <form onSubmit={handleStreamUpdate} className="space-y-4">
            <h4 className="text-sm font-black text-white uppercase tracking-widest flex items-center gap-2"><Video className="w-4 h-4 text-red-500" /> Livestream & Scores</h4>
            <select className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-4 text-sm text-white" value={selectedGameId} onChange={e => {
              const id = parseInt(e.target.value);
              setSelectedGameId(id || '');
              const game = games.find(g => g.id === id);
              if (game) { setStreamUrl(game.stream_url || ''); setHomeScore(game.home_score || 0); setAwayScore(game.away_score || 0); }
            }} required>
              <option value="">{t('game.select_game')}</option>
              {games.map(g => <option key={g.id} value={g.id}>{g.home_team} vs {g.away_team} — {g.field} ({g.status})</option>)}
            </select>

            {selectedGameId && (
              <>
                <div className="flex items-center gap-2">
                  <Link className="w-4 h-4 text-zinc-500 flex-shrink-0" />
                  <input placeholder="Stream URL (YouTube, Twitch, etc.)" value={streamUrl} onChange={e => setStreamUrl(e.target.value)} className="flex-1 bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" />
                </div>
                <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                  <div>
                    <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1 block">{selectedGame?.home_team || 'Home'} Score</label>
                    <input type="number" value={homeScore} onChange={e => setHomeScore(parseInt(e.target.value) || 0)} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white font-mono" />
                  </div>
                  <div>
                    <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1 block">{selectedGame?.away_team || 'Away'} Score</label>
                    <input type="number" value={awayScore} onChange={e => setAwayScore(parseInt(e.target.value) || 0)} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white font-mono" />
                  </div>
                  <div>
                    <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1 block">Down</label>
                    <select value={currentDown} onChange={e => setCurrentDown(parseInt(e.target.value))} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white">
                      {[1,2,3,4].map(d => <option key={d} value={d}>{d}</option>)}
                    </select>
                  </div>
                  <div>
                    <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1 block">Yard Line</label>
                    <input placeholder="e.g. OPP 35" value={yardLine} onChange={e => setYardLine(e.target.value)} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" />
                  </div>
                </div>
                <button type="submit" className="w-full py-3 bg-red-500 text-white font-black uppercase tracking-widest rounded-xl hover:bg-red-400 transition-all flex items-center justify-center gap-2">
                  <Gamepad2 className="w-5 h-5" /> Update Livestream
                </button>
              </>
            )}
          </form>

          {/* Media Upload */}
          <form onSubmit={handleMediaUpload} className="space-y-4">
            <h4 className="text-sm font-black text-white uppercase tracking-widest flex items-center gap-2"><Camera className="w-4 h-4 text-yellow-500" /> Upload Media</h4>
            <div className="flex items-center gap-2">
              <Link className="w-4 h-4 text-zinc-500 flex-shrink-0" />
              <input placeholder="Media URL (image or video link)" value={mediaUrl} onChange={e => setMediaUrl(e.target.value)} className="flex-1 bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" required />
            </div>
            <select value={mediaType} onChange={e => setMediaType(e.target.value as 'photo' | 'video')} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white">
              <option value="photo">{t('game.photo')}</option>
              <option value="video">{t('game.video')}</option>
            </select>
            <button type="submit" className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all flex items-center justify-center gap-2">
              <Upload className="w-5 h-5" /> Upload Media
            </button>
          </form>
        </div>
      )}
    </div>
  );
};

export default GameManagement;
