import React, { useState } from 'react';
import { Plus, Save, Edit2, Zap, Video, Camera, Link, Upload, Gamepad2 } from 'lucide-react';
import { motion } from 'motion/react';
import { cn } from '../../../lib/utils';
import type { Player, TeamStandings, Game } from '../../../types';
import { GAME_STATUSES } from '../../../lib/api/admin';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { useToast } from '../../../hooks/useToast';

type Section = 'matchups' | 'stats' | 'livestream';

const EASE = [0.25, 0.46, 0.45, 0.94] as const;

const cardVariants = {
  hidden: { opacity: 0, y: 20 },
  visible: (i: number) => ({ opacity: 1, y: 0, transition: { delay: i * 0.06, duration: 0.4, ease: EASE } }),
};

const sectionVariants = {
  hidden: { opacity: 0, y: 12 },
  visible: { opacity: 1, y: 0, transition: { duration: 0.35, ease: EASE } },
};

const inputClasses = 'bg-zinc-900 border border-zinc-800 rounded-xl p-3 text-sm text-white focus:border-yellow-500 focus:ring-1 focus:ring-yellow-500/20 focus:outline-none transition-all';

function localDateTimeInput(date: Date) {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}

const GameManagement = ({ teams, games, players, onUpdate }: { teams: TeamStandings[]; games: Game[]; players?: Player[]; onUpdate: () => void }) => {
  const { t } = useLanguage();
  const [editingGame, setEditingGame] = useState<Partial<Game> | null>(null);
  const [section, setSection] = useState<Section>('matchups');
  const { showToast, ToastOverlay } = useToast();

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
    totalYards: t('admin.games_mgmt.stat_yards'),
    totalTouchdowns: t('admin.games_mgmt.stat_tds'),
    totalCatches: t('admin.games_mgmt.stat_catches'),
    totalInterceptions: t('admin.games_mgmt.stat_ints'),
    totalPassYards: t('admin.games_mgmt.stat_pass_yds'),
    totalPassAttempts: t('admin.games_mgmt.stat_pass_att'),
    totalPassCompletions: t('admin.games_mgmt.stat_pass_comp'),
    totalSacks: t('admin.games_mgmt.stat_sacks'),
  };

  const handleSaveGame = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.admin.createGame({
        id: editingGame?.id || null,
        homeTeamId: editingGame?.homeTeamId,
        awayTeamId: editingGame?.awayTeamId,
        field: editingGame?.field,
        type: editingGame?.type,
        status: editingGame?.status,
        startTime: editingGame?.startTime?.slice(0, 16),
        homeScore: editingGame?.homeScore || 0,
        awayScore: editingGame?.awayScore || 0,
      });
      showToast(editingGame?.id ? t('admin.games_mgmt.toast_game_updated') : t('admin.games_mgmt.toast_game_created'));
      setEditingGame(null);
      onUpdate();
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.games_mgmt.toast_game_save_failed'), 'error');
    }
  };

  const handleUpdateStats = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedPlayerId) return;
    setSaving(true);
    try {
      await api.admin.updateStats({ playerId: selectedPlayerId, stats });
      showToast(t('admin.games_mgmt.toast_stats_updated'));
      setStats({ totalYards: 0, totalTouchdowns: 0, totalCatches: 0, totalInterceptions: 0, totalPassYards: 0, totalPassAttempts: 0, totalPassCompletions: 0, totalSacks: 0 });
      onUpdate();
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.games_mgmt.toast_stats_failed'), 'error');
    }
    setSaving(false);
  };

  const handleStreamUpdate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedGameId) return;
    try {
      await api.staff.updateLivestream(selectedGameId as number, { streamUrl, homeScore, awayScore, currentDown, yardLine });
      showToast(t('admin.games_mgmt.toast_stream_updated'));
      onUpdate();
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.games_mgmt.toast_stream_failed'), 'error');
    }
  };

  const handleMediaUpload = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.staff.uploadMedia({ url: mediaUrl, type: mediaType });
      showToast(t('admin.games_mgmt.toast_media_uploaded'));
      setMediaUrl('');
      onUpdate();
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.games_mgmt.toast_upload_failed'), 'error');
    }
  };

  const selectedGame = games.find(g => g.id === selectedGameId);
  const allPlayers = players || [];

  return (
    <div className="space-y-8">
      {ToastOverlay}

      {/* ── Premium Section Header ── */}
      <div className="flex items-center justify-between flex-wrap gap-4">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-xl bg-yellow-500/10 border border-yellow-500/20 flex items-center justify-center">
            <Gamepad2 className="w-5 h-5 text-yellow-500" />
          </div>
          <div>
            <h3 className="text-lg font-bold text-white tracking-tight">{t('admin.games_mgmt.games_stats')}</h3>
            <p className="text-xs text-zinc-500">{t('admin.games_mgmt.games_stats_desc')}</p>
          </div>
        </div>

        {/* ── Sub-tab bar ── */}
        <div className="flex gap-1 bg-zinc-900/60 backdrop-blur-sm p-1.5 rounded-2xl border border-zinc-800/50">
          {[
            { key: 'matchups' as Section, label: t('admin.games_mgmt.matchups'), icon: Plus },
            { key: 'stats' as Section, label: t('admin.games_mgmt.stats'), icon: Zap },
            { key: 'livestream' as Section, label: t('admin.games_mgmt.live_media'), icon: Video },
          ].map(s => (
            <button
              key={s.key}
              onClick={() => setSection(s.key)}
              className={cn(
                "flex items-center gap-1.5 px-4 py-2 text-[11px] font-bold uppercase rounded-xl transition-all duration-200",
                section === s.key
                  ? 'bg-yellow-500 text-black shadow-lg shadow-yellow-500/20'
                  : 'text-zinc-500 hover:text-zinc-300 hover:bg-zinc-800/50'
              )}
            >
              <s.icon className="w-3.5 h-3.5" /> {s.label}
            </button>
          ))}
        </div>
      </div>

      {/* ═══════ MATCHUPS ═══════ */}
      {section === 'matchups' && (
        <motion.div
          key="matchups"
          variants={sectionVariants}
          initial="hidden"
          animate="visible"
          className="space-y-6"
        >
          <div className="flex justify-end">
            <button
              onClick={() => setEditingGame({
                homeTeamId: teams[0]?.id, awayTeamId: teams[1]?.id,
                field: 'Field 1', type: '7v7', status: 'SCHEDULED',
                homeScore: 0, awayScore: 0, startTime: localDateTimeInput(new Date())
              })}
              className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black font-bold rounded-full text-xs hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all duration-200"
            >
              <Plus className="w-4 h-4" /> {t('admin.games_mgmt.create_matchup')}
            </button>
          </div>

          {editingGame && (
            <motion.form
              initial={{ opacity: 0, y: -10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.3 }}
              onSubmit={handleSaveGame}
              className="bg-zinc-900/40 backdrop-blur-sm p-6 rounded-2xl border border-zinc-800/50 space-y-4"
            >
              <div className="grid grid-cols-2 md:grid-cols-3 gap-4">
                <select className={inputClasses} value={editingGame.homeTeamId || ''} onChange={e => setEditingGame({...editingGame, homeTeamId: parseInt(e.target.value)})}>
                  <option value="">{t('game.home_team')}</option>
                  {teams.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
                </select>
                <select className={inputClasses} value={editingGame.awayTeamId || ''} onChange={e => setEditingGame({...editingGame, awayTeamId: parseInt(e.target.value)})}>
                  <option value="">{t('game.away_team')}</option>
                  {teams.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
                </select>
                <select className={inputClasses} value={editingGame.field || ''} onChange={e => setEditingGame({...editingGame, field: e.target.value})}>
                  <option value="">{t('game.select_field')}</option>
                  {[
                    { value: 'Field 1', label: t('admin.games_mgmt.field_1') },
                    { value: 'Field 2', label: t('admin.games_mgmt.field_2') },
                    { value: 'Field 3', label: t('admin.games_mgmt.field_3') },
                    { value: 'Field 4', label: t('admin.games_mgmt.field_4') },
                    { value: 'Field 5', label: t('admin.games_mgmt.field_5') },
                  ].map(f => <option key={f.value} value={f.value}>{f.label}</option>)}
                </select>
                <select className={inputClasses} value={editingGame.type || '7v7'} onChange={e => setEditingGame({...editingGame, type: e.target.value as Game['type']})}>
                  <option value="7v7">7v7</option>
                  <option value="Flag">{t('game.flag')}</option>
                </select>
                <select className={inputClasses} value={editingGame.status || 'SCHEDULED'} onChange={e => setEditingGame({...editingGame, status: e.target.value})}>
                  {GAME_STATUSES.map(status => (
                    <option key={status} value={status}>{t(`staff.score.status.${status}`)}</option>
                  ))}
                </select>
                <input type="datetime-local" required className={inputClasses} value={editingGame.startTime?.slice(0, 16) || ''} onChange={e => setEditingGame({...editingGame, startTime: e.target.value})} />
                <div className="flex items-center gap-2">
                  <input type="number" placeholder={t('admin.games_mgmt.home_placeholder')} className={cn(inputClasses, 'w-full font-mono')} value={editingGame.homeScore ?? 0} onChange={e => setEditingGame({...editingGame, homeScore: parseInt(e.target.value)})} />
                  <span className="text-zinc-600 font-black text-lg">-</span>
                  <input type="number" placeholder={t('admin.games_mgmt.away_placeholder')} className={cn(inputClasses, 'w-full font-mono')} value={editingGame.awayScore ?? 0} onChange={e => setEditingGame({...editingGame, awayScore: parseInt(e.target.value)})} />
                </div>
              </div>
              <div className="flex justify-end gap-3 pt-2">
                <button type="button" onClick={() => setEditingGame(null)} className="px-6 py-2.5 text-zinc-500 hover:text-zinc-300 font-bold text-xs uppercase transition-colors">{t('admin.games_mgmt.cancel')}</button>
                <button type="submit" className="px-6 py-2.5 bg-yellow-500 text-zinc-950 font-bold rounded-full text-xs uppercase flex items-center gap-2 hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all duration-200"><Save className="w-4 h-4" /> {t('admin.games_mgmt.save')}</button>
              </div>
            </motion.form>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {games.map((game, i) => (
              <motion.div
                key={game.id}
                custom={i}
                variants={cardVariants}
                initial="hidden"
                animate="visible"
                className={cn(
                  "bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 overflow-hidden flex group hover:border-zinc-700/60 transition-all duration-200"
                )}
              >
                {/* Status-colored left border */}
                <div className={cn(
                  "w-1 flex-shrink-0",
                  game.status.toUpperCase() === 'LIVE' ? "bg-red-500 animate-pulse" :
                  ['FINAL', 'FINISHED'].includes(game.status.toUpperCase()) ? "bg-emerald-500" :
                  "bg-yellow-500"
                )} />

                <div className="flex-1 p-4 flex justify-between items-center">
                  <div className="flex-1">
                    <div className="flex items-center justify-between mb-3">
                      <span className={cn(
                        "text-[9px] font-black uppercase tracking-widest px-2.5 py-1 rounded-full",
                        game.status.toUpperCase() === 'LIVE' ? "bg-red-500/15 text-red-400 ring-1 ring-red-500/30" :
                        ['FINAL', 'FINISHED'].includes(game.status.toUpperCase()) ? "bg-emerald-500/15 text-emerald-400 ring-1 ring-emerald-500/30" :
                        "bg-yellow-500/15 text-yellow-400 ring-1 ring-yellow-500/30"
                      )}>{game.status}</span>
                      <span className="text-[9px] text-zinc-600 font-bold uppercase tracking-wider">{game.field}</span>
                    </div>
                    <div className="flex items-center justify-between px-1">
                      <div className="text-center">
                        <p className="text-xs font-bold text-zinc-300 mb-1">{game.homeTeam}</p>
                        <p className="text-2xl font-mono font-black text-white">{game.homeScore}</p>
                      </div>
                      <span className="text-zinc-700 font-black italic text-xs tracking-widest">VS</span>
                      <div className="text-center">
                        <p className="text-xs font-bold text-zinc-300 mb-1">{game.awayTeam}</p>
                        <p className="text-2xl font-mono font-black text-white">{game.awayScore}</p>
                      </div>
                    </div>
                  </div>
                  <button
                    onClick={() => setEditingGame(game)}
                    className="p-2.5 text-zinc-600 hover:text-yellow-500 hover:bg-yellow-500/10 rounded-xl transition-all duration-200 ml-3"
                  >
                    <Edit2 className="w-4 h-4" />
                  </button>
                </div>
              </motion.div>
            ))}
          </div>
        </motion.div>
      )}

      {/* ═══════ STATS ═══════ */}
      {section === 'stats' && (
        <motion.form
          key="stats"
          variants={sectionVariants}
          initial="hidden"
          animate="visible"
          onSubmit={handleUpdateStats}
          className="space-y-6"
        >
          <div className="bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 p-6 space-y-6">
            <select
              className={cn(inputClasses, 'w-full p-4')}
              value={selectedPlayerId}
              onChange={e => setSelectedPlayerId(parseInt(e.target.value))}
              required
            >
              <option value="">{t('game.select_player')}</option>
              {allPlayers.map(p => <option key={p.id} value={p.id}>{p.name} ({p.teamName})</option>)}
            </select>

            <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
              {Object.entries(stats).map(([key, val], i) => (
                <motion.div
                  key={key}
                  custom={i}
                  variants={cardVariants}
                  initial="hidden"
                  animate="visible"
                >
                  <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1.5 block tracking-wider">{statLabels[key] || key}</label>
                  <input type="number" className={cn(inputClasses, 'w-full font-mono')} value={val} onChange={e => setStats({...stats, [key]: parseInt(e.target.value) || 0})} />
                </motion.div>
              ))}
            </div>
          </div>

          <button type="submit" disabled={saving} className="w-full py-4 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/25 transition-all duration-200 flex items-center justify-center gap-2 disabled:opacity-50 disabled:hover:shadow-none">
            <Save className="w-5 h-5" /> {saving ? t('admin.games_mgmt.updating') : t('admin.games_mgmt.submit_stats')}
          </button>
        </motion.form>
      )}

      {/* ═══════ LIVESTREAM & MEDIA ═══════ */}
      {section === 'livestream' && (
        <motion.div
          key="livestream"
          variants={sectionVariants}
          initial="hidden"
          animate="visible"
          className="space-y-8"
        >
          {/* Livestream */}
          <form onSubmit={handleStreamUpdate} className="bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 p-6 space-y-5">
            <div className="flex items-center gap-3 mb-1">
              <div className="w-8 h-8 rounded-lg bg-red-500/10 border border-red-500/20 flex items-center justify-center">
                <Video className="w-4 h-4 text-red-500" />
              </div>
              <div>
                <h4 className="text-sm font-bold text-white tracking-tight">{t('admin.games_mgmt.livestream_scores')}</h4>
                <p className="text-[10px] text-zinc-500">{t('admin.games_mgmt.livestream_scores_desc')}</p>
              </div>
            </div>

            <select className={cn(inputClasses, 'w-full p-4')} value={selectedGameId} onChange={e => {
              const id = parseInt(e.target.value);
              setSelectedGameId(id || '');
              const game = games.find(g => g.id === id);
              if (game) { setStreamUrl(game.streamUrl || ''); setHomeScore(game.homeScore || 0); setAwayScore(game.awayScore || 0); }
            }} required>
              <option value="">{t('game.select_game')}</option>
              {games.map(g => <option key={g.id} value={g.id}>{g.homeTeam} vs {g.awayTeam} — {g.field} ({g.status})</option>)}
            </select>

            {selectedGameId && (
              <motion.div
                initial={{ opacity: 0, height: 0 }}
                animate={{ opacity: 1, height: 'auto' }}
                transition={{ duration: 0.3 }}
                className="space-y-4"
              >
                <div className="flex items-center gap-2">
                  <Link className="w-4 h-4 text-zinc-600 flex-shrink-0" />
                  <input placeholder={t('admin.games_mgmt.stream_url_placeholder')} value={streamUrl} onChange={e => setStreamUrl(e.target.value)} className={cn(inputClasses, 'flex-1')} />
                </div>
                <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                  <div>
                    <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1.5 block tracking-wider">{selectedGame?.homeTeam || t('admin.games_mgmt.home_fallback')} {t('admin.games_mgmt.score_suffix')}</label>
                    <input type="number" value={homeScore} onChange={e => setHomeScore(parseInt(e.target.value) || 0)} className={cn(inputClasses, 'w-full font-mono text-lg font-black')} />
                  </div>
                  <div>
                    <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1.5 block tracking-wider">{selectedGame?.awayTeam || t('admin.games_mgmt.away_fallback')} {t('admin.games_mgmt.score_suffix')}</label>
                    <input type="number" value={awayScore} onChange={e => setAwayScore(parseInt(e.target.value) || 0)} className={cn(inputClasses, 'w-full font-mono text-lg font-black')} />
                  </div>
                  <div>
                    <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1.5 block tracking-wider">{t('admin.games_mgmt.down')}</label>
                    <select value={currentDown} onChange={e => setCurrentDown(parseInt(e.target.value))} className={cn(inputClasses, 'w-full')}>
                      {[1,2,3,4].map(d => <option key={d} value={d}>{d}</option>)}
                    </select>
                  </div>
                  <div>
                    <label className="text-[10px] text-zinc-500 uppercase font-bold mb-1.5 block tracking-wider">{t('admin.games_mgmt.yard_line')}</label>
                    <input placeholder={t('admin.games_mgmt.yard_line_placeholder')} value={yardLine} onChange={e => setYardLine(e.target.value)} className={cn(inputClasses, 'w-full')} />
                  </div>
                </div>
                <button type="submit" className="w-full py-3 bg-red-500 text-white font-black uppercase tracking-widest rounded-xl hover:bg-red-400 hover:shadow-lg hover:shadow-red-500/25 transition-all duration-200 flex items-center justify-center gap-2">
                  <Gamepad2 className="w-5 h-5" /> {t('admin.games_mgmt.update_livestream')}
                </button>
              </motion.div>
            )}
          </form>

          {/* Media Upload */}
          <form onSubmit={handleMediaUpload} className="bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 p-6 space-y-5">
            <div className="flex items-center gap-3 mb-1">
              <div className="w-8 h-8 rounded-lg bg-yellow-500/10 border border-yellow-500/20 flex items-center justify-center">
                <Camera className="w-4 h-4 text-yellow-500" />
              </div>
              <div>
                <h4 className="text-sm font-bold text-white tracking-tight">{t('admin.games_mgmt.upload_media')}</h4>
                <p className="text-[10px] text-zinc-500">{t('admin.games_mgmt.upload_media_desc')}</p>
              </div>
            </div>

            <div className="flex items-center gap-2">
              <Link className="w-4 h-4 text-zinc-600 flex-shrink-0" />
              <input placeholder={t('admin.games_mgmt.media_url_placeholder')} value={mediaUrl} onChange={e => setMediaUrl(e.target.value)} className={cn(inputClasses, 'flex-1')} required />
            </div>
            <select value={mediaType} onChange={e => setMediaType(e.target.value as 'photo' | 'video')} className={cn(inputClasses, 'w-full')}>
              <option value="photo">{t('game.photo')}</option>
              <option value="video">{t('game.video')}</option>
            </select>
            <button type="submit" className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/25 transition-all duration-200 flex items-center justify-center gap-2">
              <Upload className="w-5 h-5" /> {t('admin.games_mgmt.upload_media')}
            </button>
          </form>
        </motion.div>
      )}
    </div>
  );
};

export default GameManagement;
