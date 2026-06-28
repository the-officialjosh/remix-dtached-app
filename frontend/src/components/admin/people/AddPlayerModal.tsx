import { useEffect, useState, type ReactNode } from 'react';
import { Modal } from '../../shared/Modal';
import { ErrorBanner } from '../../shared/ErrorBanner';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { AdminPlayer } from '../../../types';

interface TeamOpt { id: number; name: string; }

const inputCls =
  'w-full bg-zinc-900 border border-zinc-800 rounded-lg px-3 py-2 text-sm text-white outline-none focus:border-yellow-500/50';

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="block">
      <span className="text-xs uppercase font-bold tracking-widest text-zinc-500 mb-1 block">{label}</span>
      {children}
    </label>
  );
}

const EMPTY = { firstName: '', lastName: '', position: '', jerseyNumber: '', teamId: '', dob: '' };

/**
 * Admin "Add Player" form (#978) — creates a player via POST /api/admin/players
 * for registrants who didn't come through online registration.
 */
export default function AddPlayerModal({ open, onClose, onCreated }: {
  open: boolean;
  onClose: () => void;
  onCreated: (player: AdminPlayer) => void;
}) {
  const { t } = useLanguage();
  const [form, setForm] = useState({ ...EMPTY });
  const [teams, setTeams] = useState<TeamOpt[]>([]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setForm({ ...EMPTY });
    setError(null);
    api.admin.getTeams()
      .then((res) => {
        const list = Array.isArray(res) ? res : [];
        setTeams(
          list
            .map((tm: Record<string, unknown>) => ({ id: Number(tm.id), name: String(tm.name ?? `#${tm.id}`) }))
            .filter((x: TeamOpt) => Number.isFinite(x.id)),
        );
      })
      .catch(() => setTeams([]));
  }, [open]);

  const set = (patch: Partial<typeof form>) => setForm((f) => ({ ...f, ...patch }));

  const submit = async () => {
    if (!form.firstName.trim() || !form.lastName.trim()) {
      setError(t('admin.add_player.name_required'));
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const created = (await api.admin.createPlayer({
        firstName: form.firstName.trim(),
        lastName: form.lastName.trim(),
        position: form.position.trim() || undefined,
        jerseyNumber: form.jerseyNumber ? Number(form.jerseyNumber) : undefined,
        teamId: form.teamId ? Number(form.teamId) : undefined,
        dob: form.dob || undefined,
      })) as AdminPlayer;
      onCreated(created);
    } catch (e) {
      setError((e as Error).message || t('admin.add_player.error'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal open={open} onClose={onClose} size="md">
      <div className="space-y-4">
        <h3 className="text-lg font-black uppercase italic tracking-tighter text-white">{t('admin.add_player.title')}</h3>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Field label={`${t('admin.add_player.first_name')} *`}>
            <input value={form.firstName} onChange={(e) => set({ firstName: e.target.value })} className={inputCls} />
          </Field>
          <Field label={`${t('admin.add_player.last_name')} *`}>
            <input value={form.lastName} onChange={(e) => set({ lastName: e.target.value })} className={inputCls} />
          </Field>
          <Field label={t('admin.add_player.position')}>
            <input value={form.position} onChange={(e) => set({ position: e.target.value })} className={inputCls} />
          </Field>
          <Field label={t('admin.add_player.jersey')}>
            <input type="number" min={0} value={form.jerseyNumber} onChange={(e) => set({ jerseyNumber: e.target.value })} className={inputCls} />
          </Field>
          <Field label={t('admin.add_player.team')}>
            <select value={form.teamId} onChange={(e) => set({ teamId: e.target.value })} className={inputCls}>
              <option value="">{t('admin.add_player.free_agent')}</option>
              {teams.map((tm) => (
                <option key={tm.id} value={tm.id}>{tm.name}</option>
              ))}
            </select>
          </Field>
          <Field label={t('admin.add_player.dob')}>
            <input type="date" value={form.dob} onChange={(e) => set({ dob: e.target.value })} className={inputCls} />
          </Field>
        </div>
        {error && <ErrorBanner message={error} />}
        <div className="flex justify-end gap-2 pt-1">
          <button onClick={onClose} className="px-4 py-2 rounded-xl bg-zinc-800 text-white text-xs font-bold uppercase tracking-widest hover:bg-zinc-700">
            {t('admin.add_player.cancel')}
          </button>
          <button onClick={submit} disabled={saving} className="px-5 py-2 rounded-xl bg-yellow-500 text-zinc-950 text-xs font-black uppercase tracking-widest hover:bg-yellow-400 disabled:opacity-50">
            {saving ? t('admin.add_player.saving') : t('admin.add_player.create')}
          </button>
        </div>
      </div>
    </Modal>
  );
}
