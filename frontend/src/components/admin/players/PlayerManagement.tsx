import React, { useState, useEffect, useMemo } from 'react';
import { Plus, Save, Edit2, Search, RefreshCw, Trash2, CheckCircle, XCircle, BarChart3, ChevronDown, Download, UserCheck, Sparkles } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { cn } from '../../../lib/utils';
import type { Player, TeamStandings, AdminPlayer } from '../../../types';
import { api } from '../../../lib/apiService';
import { useLanguage } from '../../../lib/LanguageContext';
import { useToast } from '../../../hooks/useToast';

const STATUSES = ['', 'ON_TEAM', 'FREE_AGENT', 'PENDING_TRANSFER', 'PENDING_MATCH', 'INACTIVE'];
const POSITIONS = ['', 'QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'ATH'];

const PlayerManagement = ({ teams, onUpdate }: { teams: TeamStandings[]; onUpdate: () => void }) => {
  const { t } = useLanguage();
  const [editingPlayer, setEditingPlayer] = useState<AdminPlayer | null>(null);
  const [allPlayers, setAllPlayers] = useState<AdminPlayer[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState('');
  const [positionFilter, setPositionFilter] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [teamFilter, setTeamFilter] = useState('');
  const [verifiedFilter, setVerifiedFilter] = useState('');
  const { showToast, ToastOverlay } = useToast();
  const [statsForm, setStatsForm] = useState<Record<string, number>>({});
  const [savingStats, setSavingStats] = useState(false);
  const [expandedPlayerId, setExpandedPlayerId] = useState<number | null>(null);

  const loadPlayers = () => {
    setLoading(true);
    api.admin.getPlayers({
      status: statusFilter || undefined,
      position: positionFilter || undefined,
    })
      .then((data: AdminPlayer[]) => { setAllPlayers(data); setLoading(false); })
      .catch((err) => { console.warn('Failed to load players:', err.message); setAllPlayers([]); setLoading(false); });
  };

  useEffect(() => { loadPlayers(); }, [statusFilter, positionFilter]);

  const deletePlayer = async (playerId: number) => {
    if (!confirm(t('admin.players.confirm_delete'))) return;
    try {
      await api.admin.deletePlayer(playerId);
      showToast(t('admin.players.toast_deleted')); loadPlayers(); onUpdate();
    } catch { showToast(t('admin.players.toast_delete_failed'), 'error'); }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingPlayer) return;

    const payload = {
      firstName: editingPlayer.firstName || '',
      lastName: editingPlayer.lastName || '',
      position: editingPlayer.position || '',
      jerseyNumber: editingPlayer.number ?? null,
      teamId: editingPlayer.teamId || editingPlayer.teamId || null,
      dob: editingPlayer.dob || '',
      gender: editingPlayer.gender || '',
    };

    try {
      if (editingPlayer.id) {
        await api.admin.updatePlayer(editingPlayer.id, payload);
      } else {
        await api.admin.createPlayer(payload);
      }
      showToast(editingPlayer.id ? t('admin.players.toast_updated') : t('admin.players.toast_created'));
      setEditingPlayer(null);
      onUpdate();
      loadPlayers();
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.players.toast_save_failed'), 'error');
    }
  };

  const STAT_FIELDS = [
    { key: 'totalYards', label: t('admin.players.stat_total_yards') },
    { key: 'totalCatches', label: t('admin.players.stat_catches') },
    { key: 'totalTouchdowns', label: t('admin.players.stat_touchdowns') },
    { key: 'totalInterceptions', label: t('admin.players.stat_interceptions') },
    { key: 'totalPassYards', label: t('admin.players.stat_pass_yards') },
    { key: 'totalPassAttempts', label: t('admin.players.stat_pass_attempts') },
    { key: 'totalPassCompletions', label: t('admin.players.stat_pass_completions') },
    { key: 'totalSacks', label: t('admin.players.stat_sacks') },
  ];

  const saveStats = async () => {
    if (!editingPlayer?.id) return;
    setSavingStats(true);
    try {
      await api.admin.updateStats({ playerId: editingPlayer.id, stats: statsForm });
      showToast(t('admin.players.toast_stats_updated'));
    } catch { showToast(t('admin.players.toast_stats_failed'), 'error'); }
    setSavingStats(false);
  };

  // Client-side filters (search, team, verified)
  const displayPlayers = useMemo(() => allPlayers.filter(p => {
    if (searchQuery.trim()) {
      const q = searchQuery.toLowerCase();
      const name = (p.firstName || '') + ' ' + (p.lastName || '') + ' ' + (p.name || '');
      if (!name.toLowerCase().includes(q) && !(p.position || '').toLowerCase().includes(q)) return false;
    }
    if (teamFilter) {
      const playerTeamId = String(p.team?.id || p.teamId || p.teamId || '');
      if (playerTeamId !== teamFilter) return false;
    }
    if (verifiedFilter === 'VERIFIED' && !p.isVerified) return false;
    if (verifiedFilter === 'UNVERIFIED' && p.isVerified) return false;
    return true;
  }), [allPlayers, searchQuery, teamFilter, verifiedFilter]);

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

  const openEdit = (p: AdminPlayer) => {
    setEditingPlayer({
      ...p,
      firstName: p.firstName || p.name?.split(' ')[0] || '',
      lastName: p.lastName || p.name?.split(' ').slice(1).join(' ') || '',
      team_id: p.team?.id || p.teamId || p.teamId || null,
      gender: p.gender || 'Boy',
      dob: p.dob || '',
    });
    setStatsForm({
      totalYards: p.totalYards || p.totalYards || 0,
      totalCatches: p.totalCatches || p.totalCatches || 0,
      totalTouchdowns: p.totalTouchdowns || p.totalTouchdowns || 0,
      totalInterceptions: p.totalInterceptions || p.totalInterceptions || 0,
      totalPassYards: p.totalPassYards || p.totalPassYards || 0,
      totalPassAttempts: p.totalPassAttempts || p.totalPassAttempts || 0,
      totalPassCompletions: p.totalPassCompletions || p.totalPassCompletions || 0,
      totalSacks: p.totalSacks || p.totalSacks || 0,
    });
    setExpandedPlayerId(null);
  };

  return (
    <div className="space-y-6">
      {ToastOverlay}

      <motion.div
        initial={{ opacity: 0, y: -10 }}
        animate={{ opacity: 1, y: 0 }}
        className="flex justify-between items-center flex-wrap gap-4"
      >
        <div className="flex items-center gap-3">
          <div className="p-2.5 bg-green-500/10 rounded-xl border border-green-500/20">
            <UserCheck className="w-5 h-5 text-green-400" />
          </div>
          <div>
            <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">{t('admin.players.title')}</h3>
            <p className="text-[11px] text-zinc-500 mt-0.5">{t('admin.players.subtitle')}</p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <button onClick={() => api.admin.exportPlayers()} className="group flex items-center gap-1.5 px-3.5 py-2 text-xs font-bold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 hover:border-zinc-700 rounded-xl transition-all">
            <Download className="w-3.5 h-3.5 text-zinc-500 group-hover:text-zinc-300 transition-colors" /> {t('admin.players.export_csv')}
          </button>
          <div className="w-px h-6 bg-zinc-800/40" />
          <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest">{displayPlayers.length} {t('admin.players.count_suffix')}</span>
          <div className="w-px h-6 bg-zinc-800/40" />
          <button
            onClick={() => setEditingPlayer({ firstName: '', lastName: '', number: 0, position: 'WR', team_id: null, dob: '', gender: 'Boy' })}
            className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all"
          >
            <Plus className="w-4 h-4" /> {t('admin.players.create_profile')}
          </button>
        </div>
      </motion.div>

      {/* Filters */}
      <motion.div
        initial={{ opacity: 0, y: 8 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.05 }}
        className="flex items-center gap-3 flex-wrap bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-3"
      >
        <div className="relative flex-1 min-w-[200px]">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
          <input
            type="text"
            placeholder={t('admin.players.search_placeholder')}
            value={searchQuery}
            onChange={e => setSearchQuery(e.target.value)}
            className="w-full pl-10 pr-4 py-2 bg-zinc-900/80 border border-zinc-800/50 rounded-xl text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors"
          />
        </div>
        <select
          value={statusFilter}
          onChange={e => setStatusFilter(e.target.value)}
          className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl px-4 py-2 text-xs text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
        >
          <option value="">{t('filter.all_statuses')}</option>
          {STATUSES.filter(Boolean).map(s => <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>)}
        </select>
        <select
          value={positionFilter}
          onChange={e => setPositionFilter(e.target.value)}
          className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl px-4 py-2 text-xs text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
        >
          <option value="">{t('filter.all_positions')}</option>
          {POSITIONS.filter(Boolean).map(p => <option key={p} value={p}>{p}</option>)}
        </select>
        <select
          value={teamFilter}
          onChange={e => setTeamFilter(e.target.value)}
          className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl px-4 py-2 text-xs text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
        >
          <option value="">{t('filter.all_teams')}</option>
          {teams.map(t => <option key={t.id} value={String(t.id)}>{t.name}</option>)}
        </select>
        <select
          value={verifiedFilter}
          onChange={e => setVerifiedFilter(e.target.value)}
          className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl px-4 py-2 text-xs text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
        >
          <option value="">{t('filter.all_verification')}</option>
          <option value="VERIFIED">{t('common.verified')}</option>
          <option value="UNVERIFIED">{t('common.unverified')}</option>
        </select>
        <button onClick={loadPlayers} className="text-zinc-500 hover:text-white hover:rotate-180 p-1.5 transition-all duration-300"><RefreshCw className="w-4 h-4" /></button>
      </motion.div>

      {/* Edit/Create Form */}
      {editingPlayer && (
        <motion.form
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.25 }}
          onSubmit={handleSave}
          className="bg-zinc-900/60 backdrop-blur-sm p-6 rounded-2xl border border-zinc-800/50 space-y-4"
        >
          <div className="flex items-center gap-2 mb-2">
            <div className="p-1.5 bg-zinc-800 rounded-lg">
              <Sparkles className="w-3.5 h-3.5 text-zinc-300" />
            </div>
            <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">
              {editingPlayer.id ? t('admin.players.edit_title') : t('admin.players.create_title')}
            </h4>
          </div>
          <div className="grid grid-cols-2 md:grid-cols-3 gap-4">
            <input
              placeholder={t('admin.players.first_name_placeholder')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={editingPlayer.firstName || ''}
              onChange={e => setEditingPlayer({...editingPlayer, firstName: e.target.value})}
              required
            />
            <input
              placeholder={t('admin.players.last_name_placeholder')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={editingPlayer.lastName || ''}
              onChange={e => setEditingPlayer({...editingPlayer, lastName: e.target.value})}
              required
            />
            <input
              type="number"
              placeholder={t('admin.players.number_placeholder')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={editingPlayer.number ?? ''}
              onChange={e => setEditingPlayer({...editingPlayer, number: parseInt(e.target.value)})}
            />
            <select
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={editingPlayer.position || 'WR'}
              onChange={e => setEditingPlayer({...editingPlayer, position: e.target.value})}
            >
              {POSITIONS.filter(Boolean).map(p => <option key={p} value={p}>{p}</option>)}
            </select>
            <select
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={editingPlayer.teamId || editingPlayer.teamId || ''}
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
              placeholder={t('admin.players.dob_placeholder')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={editingPlayer.dob || ''}
              onChange={e => setEditingPlayer({...editingPlayer, dob: e.target.value})}
            />
            <select
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={editingPlayer.gender || 'Boy'}
              onChange={e => setEditingPlayer({...editingPlayer, gender: e.target.value})}
            >
              <option value="Boy">{t('form.boy')}</option>
              <option value="Girl">{t('form.girl')}</option>
            </select>
          </div>

          {/* Stats Section — only for existing players */}
          {editingPlayer.id && (
            <div className="border-t border-zinc-800/50 pt-4 space-y-3">
              <div className="flex items-center justify-between">
                <h5 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em] flex items-center gap-1.5"><BarChart3 className="w-3 h-3" /> {t('admin.players.stats_title')}</h5>
                <button type="button" onClick={saveStats} disabled={savingStats} className="px-4 py-1.5 bg-blue-500/10 text-blue-400 text-[10px] font-bold uppercase rounded-lg hover:bg-blue-500/20 hover:shadow-lg hover:shadow-blue-500/10 disabled:opacity-50 flex items-center gap-1 transition-all">
                  <Save className="w-3 h-3" /> {savingStats ? t('admin.players.saving_stats') : t('admin.players.save_stats')}
                </button>
              </div>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                {STAT_FIELDS.map(({ key, label }) => (
                  <div key={key} className="space-y-0.5">
                    <label className="text-[8px] text-zinc-600 uppercase font-bold tracking-wider">{label}</label>
                    <input
                      type="number" min="0"
                      className="w-full bg-zinc-900/80 border border-zinc-800/50 rounded-lg px-3 py-2 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
                      value={statsForm[key] ?? ''}
                      onChange={e => setStatsForm({ ...statsForm, [key]: parseInt(e.target.value) || 0 })}
                    />
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="flex justify-end gap-3">
            <button type="button" onClick={() => setEditingPlayer(null)} className="px-6 py-2 text-zinc-500 hover:text-white font-bold text-xs uppercase transition-colors">{t('common.cancel')}</button>
            <button type="submit" className="px-6 py-2 bg-yellow-500 text-zinc-950 font-bold rounded-full text-xs uppercase flex items-center gap-2 hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all">
              <Save className="w-4 h-4" /> {t('admin.players.save_profile')}
            </button>
          </div>
        </motion.form>
      )}

      {/* Player List — Accordion */}
      {loading ? (
        <div className="flex justify-center py-12"><div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" /></div>
      ) : displayPlayers.length > 0 ? (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden divide-y divide-zinc-800/30">
          {/* Table header */}
          <div className="grid grid-cols-[40px_1fr_80px_50px_1fr_90px_70px_28px] gap-2 px-5 py-2.5 bg-zinc-900/60 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
            <span></span>
            <span>{t('admin.players.col_name')}</span>
            <span>{t('admin.players.col_position')}</span>
            <span>#</span>
            <span>{t('admin.players.col_team')}</span>
            <span>{t('admin.players.col_status')}</span>
            <span>{t('admin.players.col_card')}</span>
            <span></span>
          </div>
          {displayPlayers.map((p: AdminPlayer, i: number) => {
            const isExpanded = expandedPlayerId === p.id;
            const playerName = `${p.firstName || p.name?.split(' ')[0] || ''} ${p.lastName || p.name?.split(' ').slice(1).join(' ') || ''}`.trim();
            return (
              <motion.div
                key={p.id}
                initial={{ opacity: 0, y: 12 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: i * 0.04 }}
              >
                {/* Row */}
                <button
                  type="button"
                  onClick={() => setExpandedPlayerId(isExpanded ? null : p.id)}
                  className={cn(
                    "w-full grid grid-cols-[40px_1fr_80px_50px_1fr_90px_70px_28px] gap-2 items-center px-5 py-2.5 text-left transition-all cursor-pointer relative",
                    isExpanded ? "bg-zinc-800/40" : "hover:bg-zinc-800/20",
                    p.isVerified ? "bg-green-500/5" : "bg-zinc-800/20"
                  )}
                >
                  {/* Avatar */}
                  <div className="w-8 h-8 rounded-lg bg-zinc-800/80 overflow-hidden flex items-center justify-center shrink-0 border border-zinc-700/30">
                    {(p.photoUrl || p.photoUrl || p.photo) ? (
                      <img src={p.photoUrl || p.photoUrl || p.photo} className="w-full h-full object-cover" alt="" onError={(e) => { (e.target as HTMLImageElement).style.display = 'none'; }} />
                    ) : (
                      <svg className="w-4 h-4 text-zinc-600" fill="currentColor" viewBox="0 0 24 24"><path d="M12 12c2.7 0 4.8-2.1 4.8-4.8S14.7 2.4 12 2.4 7.2 4.5 7.2 7.2 9.3 12 12 12zm0 2.4c-3.2 0-9.6 1.6-9.6 4.8v2.4h19.2v-2.4c0-3.2-6.4-4.8-9.6-4.8z"/></svg>
                    )}
                  </div>
                  {/* Name */}
                  <span className="text-sm font-bold text-white truncate">{playerName || t('admin.players.unnamed')}</span>
                  {/* Position */}
                  <span className="text-xs text-zinc-300 font-bold">{p.position || '—'}</span>
                  {/* Number */}
                  <span className="text-xs text-zinc-400 font-mono">{p.number !== null && p.number !== undefined ? `#${p.number}` : '—'}</span>
                  {/* Team */}
                  <span className="text-xs text-zinc-400 truncate">{p.team?.name || p.teamName || '—'}</span>
                  {/* Status */}
                  <span className={`px-2 py-0.5 rounded-md text-[8px] font-black uppercase text-center ${statusBadge(p.status)}`}>
                    {(p.status || 'N/A').replace(/_/g, ' ')}
                  </span>
                  {/* Verified */}
                  {p.isVerified ? (
                    <span className="flex items-center gap-0.5 text-[9px] text-green-400 font-bold"><CheckCircle className="w-3 h-3" /> {t('admin.players.verified')}</span>
                  ) : (
                    <span className="flex items-center gap-0.5 text-[9px] text-zinc-400 font-bold"><XCircle className="w-3 h-3" /> {t('admin.players.pending')}</span>
                  )}
                  {/* Chevron */}
                  <motion.div animate={{ rotate: isExpanded ? 180 : 0 }} transition={{ duration: 0.2 }}>
                    <ChevronDown className="w-4 h-4 text-zinc-500" />
                  </motion.div>
                </button>

                {/* Expanded accordion panel */}
                <AnimatePresence initial={false}>
                {isExpanded && (
                  <motion.div
                    initial={{ opacity: 0, height: 0 }}
                    animate={{ opacity: 1, height: 'auto' }}
                    exit={{ opacity: 0, height: 0 }}
                    transition={{ duration: 0.25, ease: [0.4, 0, 0.2, 1] }}
                    className="overflow-hidden"
                  >
                  <div className="px-5 py-4 bg-zinc-900/60 backdrop-blur-sm border-t border-zinc-800/30 space-y-3">
                    <div className="flex items-start gap-6 flex-wrap">
                      {/* Info */}
                      <div className="flex-1 min-w-[200px] grid grid-cols-2 sm:grid-cols-3 gap-x-6 gap-y-2 text-xs">
                        <div><span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_city')}</span><span className="text-zinc-300">{p.city || '—'}{p.provinceState ? `, ${p.provinceState}` : ''}</span></div>
                        <div><span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_dob')}</span><span className="text-zinc-300">{p.dob || '—'}</span></div>
                        <div><span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_gender')}</span><span className="text-zinc-300">{p.gender || '—'}</span></div>
                        {p.height && <div><span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_height')}</span><span className="text-zinc-300">{p.height}</span></div>}
                        {p.weight && <div><span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_weight')}</span><span className="text-zinc-300">{p.weight}</span></div>}
                        {p.jerseySize && <div><span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_jersey')}</span><span className="text-zinc-300">{p.jerseySize}</span></div>}
                      </div>

                      {/* Actions */}
                      <div className="flex items-center gap-1.5">
                        <button
                          onClick={() => openEdit(p)}
                          className="flex items-center gap-1 px-3 py-1.5 bg-zinc-800/80 text-white text-[10px] font-bold uppercase rounded-lg hover:bg-zinc-700 hover:shadow-lg hover:shadow-zinc-900/20 border border-zinc-700/50 transition-all"
                        >
                          <Edit2 className="w-3 h-3" /> {t('admin.players.btn_edit')}
                        </button>
                        <div className="w-px h-5 bg-zinc-800/40" />
                        {!p.isVerified && (
                          <>
                            <button
                              onClick={async () => {
                                try {
                                  await api.admin.verifyPlayer(p.id);
                                  showToast(t('admin.players.toast_verified')); loadPlayers();
                                } catch { showToast(t('admin.players.toast_verify_failed'), 'error'); }
                              }}
                              className="flex items-center gap-1 px-3 py-1.5 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded-lg hover:bg-green-500/20 hover:shadow-lg hover:shadow-green-500/10 transition-all"
                            >
                              <CheckCircle className="w-3 h-3" /> {t('admin.players.btn_verify')}
                            </button>
                            <div className="w-px h-5 bg-zinc-800/40" />
                          </>
                        )}
                        <button
                          onClick={() => deletePlayer(p.id)}
                          className="flex items-center gap-1 px-3 py-1.5 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-lg hover:bg-red-500/20 hover:shadow-lg hover:shadow-red-500/10 transition-all"
                        >
                          <Trash2 className="w-3 h-3" /> {t('admin.players.btn_delete')}
                        </button>
                      </div>
                    </div>
                  </div>
                  </motion.div>
                )}
                </AnimatePresence>
              </motion.div>
            );
          })}
        </div>
      ) : (
        <motion.div
          initial={{ opacity: 0, scale: 0.95 }}
          animate={{ opacity: 1, scale: 1 }}
          className="p-12 text-center bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 border-dashed rounded-2xl"
        >
          <Search className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-zinc-500 font-medium italic">{t('admin.players.empty_filter')}</p>
        </motion.div>
      )}
    </div>
  );
};

export default PlayerManagement;
