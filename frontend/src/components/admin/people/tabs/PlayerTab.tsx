import React, { useEffect, useState } from 'react';
import { motion } from 'motion/react';
import { Save, BarChart3, Trash2, CheckCircle, XCircle, Sparkles, Edit2, Camera, ImagePlus, Loader2 } from 'lucide-react';
import { api, API_URL } from '../../../../lib/api';
import { useLanguage } from '../../../../lib/LanguageContext';
import { useToast } from '../../../../hooks/useToast';
import type { AdminPlayer, TeamStandings } from '../../../../types';

const POSITIONS = ['QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'ATH'];

interface PlayerTabProps {
  player: AdminPlayer;
  teams: TeamStandings[];
  onPlayerChange: (updated: AdminPlayer) => void;
  onPlayerDeleted: () => void;
}

type PlayerFormState = Partial<AdminPlayer>;

export function PlayerTab({ player, teams, onPlayerChange, onPlayerDeleted }: PlayerTabProps) {
  const { t } = useLanguage();
  const { showToast, ToastOverlay } = useToast();

  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState<PlayerFormState>({});
  const [statsForm, setStatsForm] = useState<Record<string, number>>({});
  const [savingStats, setSavingStats] = useState(false);
  const [uploading, setUploading] = useState<null | 'photoUrl' | 'cardPhotoUrl'>(null);

  useEffect(() => {
    setForm({
      ...player,
      firstName: player.firstName || player.name?.split(' ')[0] || '',
      lastName: player.lastName || player.name?.split(' ').slice(1).join(' ') || '',
      teamId: player.team?.id || player.teamId,
      gender: player.gender || 'Boy',
      dob: player.dob || '',
    });
    setStatsForm({
      totalYards: player.totalYards || 0,
      totalCatches: player.totalCatches || 0,
      totalTouchdowns: player.totalTouchdowns || 0,
      totalInterceptions: player.totalInterceptions || 0,
      totalPassYards: player.totalPassYards || 0,
      totalPassAttempts: player.totalPassAttempts || 0,
      totalPassCompletions: player.totalPassCompletions || 0,
      totalSacks: player.totalSacks || 0,
    });
  }, [player]);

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

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!player.id) return;
    const payload = {
      firstName: form.firstName || '',
      lastName: form.lastName || '',
      position: form.position || '',
      jerseyNumber: form.number ?? null,
      teamId: form.teamId || null,
      dob: form.dob || '',
      gender: form.gender || '',
    };
    try {
      const updated: AdminPlayer = await api.admin.updatePlayer(player.id, payload);
      showToast(t('admin.players.toast_updated'));
      onPlayerChange(updated);
      setEditing(false);
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.players.toast_save_failed'), 'error');
    }
  };

  const saveStats = async () => {
    if (!player.id) return;
    setSavingStats(true);
    try {
      await api.admin.updateStats({ playerId: player.id, stats: statsForm });
      showToast(t('admin.players.toast_stats_updated'));
    } catch {
      showToast(t('admin.players.toast_stats_failed'), 'error');
    }
    setSavingStats(false);
  };

  // Upload a headshot (photoUrl) or card photo (cardPhotoUrl) and persist it via
  // the dedicated photo endpoint — never updatePlayer, which would drop the
  // player's team (the admin list carries no teamId to resend). See #975.
  const uploadPhoto = async (file: File | undefined, kind: 'photoUrl' | 'cardPhotoUrl') => {
    if (!file || !player.id) return;
    setUploading(kind);
    try {
      const formData = new FormData();
      formData.append('file', file);
      const { url } = await api.uploads.image(formData);
      const base = API_URL?.replace('/api', '') || '';
      const resolved = url.startsWith('/api/') ? `${base}${url}` : url;
      const updated: AdminPlayer = await api.admin.updatePlayerPhoto(player.id, { [kind]: resolved });
      showToast(t('admin.players.toast_photo_updated'));
      onPlayerChange(updated);
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.players.toast_photo_failed'), 'error');
    } finally {
      setUploading(null);
    }
  };

  const verify = async () => {
    try {
      await api.admin.verifyPlayer(player.id);
      showToast(t('admin.players.toast_verified'));
      onPlayerChange({ ...player, isVerified: true });
    } catch {
      showToast(t('admin.players.toast_verify_failed'), 'error');
    }
  };

  const remove = async () => {
    if (!confirm(t('admin.players.confirm_delete'))) return;
    try {
      await api.admin.deletePlayer(player.id);
      showToast(t('admin.players.toast_deleted'));
      onPlayerDeleted();
    } catch {
      showToast(t('admin.players.toast_delete_failed'), 'error');
    }
  };

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* Summary */}
      <div className="flex items-start gap-6 flex-wrap">
        {/* Headshot + upload (#975) */}
        <div className="flex flex-col items-center gap-1.5">
          <div className="relative w-20 h-20 rounded-xl overflow-hidden bg-zinc-800 border border-zinc-700/50 flex items-center justify-center">
            {player.photoUrl ? (
              <img src={player.photoUrl} alt={player.name} className="w-full h-full object-cover" />
            ) : (
              <Camera className="w-6 h-6 text-zinc-600" />
            )}
            {uploading && (
              <div className="absolute inset-0 bg-black/60 flex items-center justify-center">
                <Loader2 className="w-5 h-5 text-white animate-spin" />
              </div>
            )}
          </div>
          <label className="cursor-pointer text-[10px] font-bold uppercase text-yellow-500 hover:text-yellow-400 flex items-center gap-1">
            <Camera className="w-3 h-3" /> {t('admin.players.upload_photo')}
            <input
              type="file" accept="image/*" className="hidden" disabled={!!uploading}
              onChange={e => { uploadPhoto(e.target.files?.[0], 'photoUrl'); e.target.value = ''; }}
            />
          </label>
          <label className="cursor-pointer text-[9px] font-bold uppercase text-zinc-500 hover:text-zinc-300 flex items-center gap-1">
            <ImagePlus className="w-3 h-3" /> {t('admin.players.upload_card_photo')}
            <input
              type="file" accept="image/*" className="hidden" disabled={!!uploading}
              onChange={e => { uploadPhoto(e.target.files?.[0], 'cardPhotoUrl'); e.target.value = ''; }}
            />
          </label>
        </div>
        <div className="flex-1 min-w-[200px] grid grid-cols-2 sm:grid-cols-3 gap-x-6 gap-y-2 text-xs">
          <div>
            <span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_city')}</span>
            <span className="text-zinc-300">{player.city || '\u2014'}{player.provinceState ? `, ${player.provinceState}` : ''}</span>
          </div>
          <div>
            <span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_dob')}</span>
            <span className="text-zinc-300">{player.dob || '\u2014'}</span>
          </div>
          <div>
            <span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_gender')}</span>
            <span className="text-zinc-300">{player.gender || '\u2014'}</span>
          </div>
          {player.height && (
            <div>
              <span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_height')}</span>
              <span className="text-zinc-300">{player.height}</span>
            </div>
          )}
          {player.weight && (
            <div>
              <span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_weight')}</span>
              <span className="text-zinc-300">{player.weight}</span>
            </div>
          )}
          {player.jerseySize && (
            <div>
              <span className="text-zinc-600 text-[9px] uppercase font-bold tracking-wider block">{t('admin.players.info_jersey')}</span>
              <span className="text-zinc-300">{player.jerseySize}</span>
            </div>
          )}
        </div>

        <div className="flex items-center gap-1.5 flex-wrap">
          <button
            onClick={() => setEditing(e => !e)}
            className="flex items-center gap-1 px-3 py-1.5 bg-zinc-800/80 text-white text-[10px] font-bold uppercase rounded-lg hover:bg-zinc-700 border border-zinc-700/50 transition-all"
          >
            <Edit2 className="w-3 h-3" /> {editing ? t('common.cancel') : t('admin.players.btn_edit')}
          </button>
          {!player.isVerified && (
            <button
              onClick={verify}
              className="flex items-center gap-1 px-3 py-1.5 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded-lg hover:bg-green-500/20 transition-all"
            >
              <CheckCircle className="w-3 h-3" /> {t('admin.players.btn_verify')}
            </button>
          )}
          {player.isVerified && (
            <span className="flex items-center gap-1 px-3 py-1.5 bg-green-500/5 text-green-400 text-[10px] font-bold uppercase rounded-lg">
              <CheckCircle className="w-3 h-3" /> {t('admin.players.verified')}
            </span>
          )}
          {!player.isVerified && (
            <span className="flex items-center gap-1 px-3 py-1.5 bg-zinc-800/60 text-zinc-400 text-[10px] font-bold uppercase rounded-lg">
              <XCircle className="w-3 h-3" /> {t('admin.players.pending')}
            </span>
          )}
          <button
            onClick={remove}
            className="flex items-center gap-1 px-3 py-1.5 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-lg hover:bg-red-500/20 transition-all"
          >
            <Trash2 className="w-3 h-3" /> {t('admin.players.btn_delete')}
          </button>
        </div>
      </div>

      {/* Edit form */}
      {editing && (
        <motion.form
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          onSubmit={handleSave}
          className="bg-zinc-900/60 backdrop-blur-sm p-6 rounded-2xl border border-zinc-800/50 space-y-4"
        >
          <div className="flex items-center gap-2 mb-2">
            <div className="p-1.5 bg-zinc-800 rounded-lg">
              <Sparkles className="w-3.5 h-3.5 text-zinc-300" />
            </div>
            <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">
              {t('admin.players.edit_title')}
            </h4>
          </div>
          <div className="grid grid-cols-2 md:grid-cols-3 gap-4">
            <input
              placeholder={t('admin.players.first_name_placeholder')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={form.firstName || ''}
              onChange={e => setForm({ ...form, firstName: e.target.value })}
              required
            />
            <input
              placeholder={t('admin.players.last_name_placeholder')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={form.lastName || ''}
              onChange={e => setForm({ ...form, lastName: e.target.value })}
              required
            />
            <input
              type="number"
              placeholder={t('admin.players.number_placeholder')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={form.number ?? ''}
              onChange={e => setForm({ ...form, number: e.target.value === '' ? undefined : parseInt(e.target.value) })}
            />
            <select
              aria-label={t('admin.players.col_position')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={form.position || 'WR'}
              onChange={e => setForm({ ...form, position: e.target.value })}
            >
              {POSITIONS.map(p => <option key={p} value={p}>{p}</option>)}
            </select>
            <select
              aria-label={t('admin.players.col_team')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={form.teamId ?? ''}
              onChange={e => {
                const id = e.target.value === '' ? undefined : parseInt(e.target.value);
                setForm({ ...form, teamId: id });
              }}
            >
              <option value="">{t('filter.no_team')}</option>
              {teams.map(tm => <option key={tm.id} value={tm.id}>{tm.name}</option>)}
            </select>
            <input
              type="date"
              aria-label={t('admin.players.dob_placeholder')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={form.dob || ''}
              onChange={e => setForm({ ...form, dob: e.target.value })}
            />
            <select
              aria-label={t('admin.players.info_gender')}
              className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl p-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
              value={form.gender || 'Boy'}
              onChange={e => setForm({ ...form, gender: e.target.value })}
            >
              <option value="Boy">{t('form.boy')}</option>
              <option value="Girl">{t('form.girl')}</option>
            </select>
          </div>
          <div className="flex justify-end gap-3">
            <button
              type="button"
              onClick={() => setEditing(false)}
              className="px-6 py-2 text-zinc-500 hover:text-white font-bold text-xs uppercase transition-colors"
            >
              {t('common.cancel')}
            </button>
            <button
              type="submit"
              className="px-6 py-2 bg-yellow-500 text-zinc-950 font-bold rounded-full text-xs uppercase flex items-center gap-2 hover:bg-yellow-400 transition-all"
            >
              <Save className="w-4 h-4" /> {t('admin.players.save_profile')}
            </button>
          </div>
        </motion.form>
      )}

      {/* Stats */}
      <div className="border-t border-zinc-800/50 pt-4 space-y-3">
        <div className="flex items-center justify-between">
          <h5 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em] flex items-center gap-1.5">
            <BarChart3 className="w-3 h-3" /> {t('admin.players.stats_title')}
          </h5>
          <button
            type="button"
            onClick={saveStats}
            disabled={savingStats}
            className="px-4 py-1.5 bg-blue-500/10 text-blue-400 text-[10px] font-bold uppercase rounded-lg hover:bg-blue-500/20 disabled:opacity-50 flex items-center gap-1 transition-all"
          >
            <Save className="w-3 h-3" /> {savingStats ? t('admin.players.saving_stats') : t('admin.players.save_stats')}
          </button>
        </div>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
          {STAT_FIELDS.map(({ key, label }) => (
            <div key={key} className="space-y-0.5">
              <label className="text-[8px] text-zinc-600 uppercase font-bold tracking-wider">{label}</label>
              <input
                type="number"
                min="0"
                aria-label={label}
                className="w-full bg-zinc-900/80 border border-zinc-800/50 rounded-lg px-3 py-2 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
                value={statsForm[key] ?? ''}
                onChange={e => setStatsForm({ ...statsForm, [key]: parseInt(e.target.value) || 0 })}
              />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
