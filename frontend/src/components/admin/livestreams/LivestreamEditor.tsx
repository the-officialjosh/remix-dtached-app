import React, { useEffect, useState } from 'react';
import { Save, Trash2, Radio } from 'lucide-react';
import { Modal } from '../../shared/Modal';
import { useLanguage } from '../../../lib/LanguageContext';
import {
  type Livestream,
  type LivestreamProvider,
  type UpsertLivestreamPayload,
  adminLivestreamsApi,
} from '../../../lib/api/livestream';

const PROVIDERS: LivestreamProvider[] = ['YOUTUBE', 'TWITCH', 'VIMEO', 'CUSTOM'];

interface LivestreamEditorProps {
  open: boolean;
  onClose: () => void;
  /** Pre-populated target. Exactly one of gameId/eventId must be set. */
  target: { gameId?: number; eventId?: number };
  /** Existing livestream to edit, or null to create. */
  initial?: Livestream | null;
  onSaved?: (livestream: Livestream) => void;
  onDeleted?: (id: number) => void;
}

interface FormState {
  provider: LivestreamProvider;
  url: string;
  title: string;
  startsAt: string;
  isLive: boolean;
}

const emptyForm: FormState = {
  provider: 'YOUTUBE',
  url: '',
  title: '',
  startsAt: '',
  isLive: false,
};

export function LivestreamEditor({
  open, onClose, target, initial, onSaved, onDeleted,
}: LivestreamEditorProps) {
  const { t } = useLanguage();
  const [form, setForm] = useState<FormState>(emptyForm);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setError(null);
    if (initial) {
      setForm({
        provider: initial.provider,
        url: initial.url,
        title: initial.title ?? '',
        startsAt: initial.startsAt ?? '',
        isLive: initial.isLive,
      });
    } else {
      setForm(emptyForm);
    }
  }, [open, initial]);

  const submit = async () => {
    setSaving(true);
    setError(null);
    try {
      const payload: UpsertLivestreamPayload = {
        ...target,
        provider: form.provider,
        url: form.url.trim(),
        title: form.title.trim() || undefined,
        startsAt: form.startsAt || undefined,
        isLive: form.isLive,
      };
      const saved = initial
        ? await adminLivestreamsApi.update(initial.id, payload)
        : await adminLivestreamsApi.create(payload);
      onSaved?.(saved);
      onClose();
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setSaving(false);
    }
  };

  const remove = async () => {
    if (!initial) return;
    setSaving(true);
    setError(null);
    try {
      await adminLivestreamsApi.delete(initial.id);
      onDeleted?.(initial.id);
      onClose();
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal open={open} onClose={onClose} size="md">
      <div className="p-6">
        <div className="flex items-center gap-2 mb-5">
          <Radio className="w-4 h-4 text-red-400" />
          <h3 className="font-black uppercase italic tracking-tighter text-white text-lg">
            {initial ? t('admin.livestream.edit_title') : t('admin.livestream.new_title')}
          </h3>
        </div>

        <div className="space-y-3">
          <label className="block">
            <span className="text-[11px] font-bold text-zinc-400 uppercase tracking-widest">
              {t('admin.livestream.provider')}
            </span>
            <select
              value={form.provider}
              onChange={(e) => setForm({ ...form, provider: e.target.value as LivestreamProvider })}
              className="mt-1 w-full bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50"
            >
              {PROVIDERS.map((p) => (
                <option key={p} value={p}>{p}</option>
              ))}
            </select>
          </label>

          <label className="block">
            <span className="text-[11px] font-bold text-zinc-400 uppercase tracking-widest">
              {t('admin.livestream.url')}
            </span>
            <input
              type="url"
              value={form.url}
              onChange={(e) => setForm({ ...form, url: e.target.value })}
              placeholder={t('admin.livestream.urlPlaceholder')}
              className="mt-1 w-full bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50 placeholder:text-zinc-600"
            />
          </label>

          <label className="block">
            <span className="text-[11px] font-bold text-zinc-400 uppercase tracking-widest">
              {t('admin.livestream.title')}
            </span>
            <input
              type="text"
              value={form.title}
              onChange={(e) => setForm({ ...form, title: e.target.value })}
              className="mt-1 w-full bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50"
            />
          </label>

          <label className="block">
            <span className="text-[11px] font-bold text-zinc-400 uppercase tracking-widest">
              {t('admin.livestream.starts_at')}
            </span>
            <input
              type="datetime-local"
              value={form.startsAt}
              onChange={(e) => setForm({ ...form, startsAt: e.target.value })}
              className="mt-1 w-full bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50"
            />
          </label>

          <label className="flex items-center gap-2 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={form.isLive}
              onChange={(e) => setForm({ ...form, isLive: e.target.checked })}
              className="accent-red-500"
            />
            <span className="text-sm text-white">{t('admin.livestream.is_live')}</span>
          </label>
        </div>

        {error && (
          <div className="mt-3 text-xs text-red-400 bg-red-500/10 border border-red-500/20 rounded-lg px-3 py-2">
            {error}
          </div>
        )}

        <div className="flex items-center justify-between gap-2 mt-6">
          {initial ? (
            <button
              onClick={remove}
              disabled={saving}
              className="flex items-center gap-1.5 text-red-400/80 hover:text-red-400 text-xs font-bold uppercase tracking-wider disabled:opacity-40"
            >
              <Trash2 className="w-3.5 h-3.5" />
              {t('admin.livestream.delete')}
            </button>
          ) : <span />}
          <div className="flex items-center gap-2">
            <button
              onClick={onClose}
              disabled={saving}
              className="px-4 py-2 text-zinc-400 hover:text-white text-xs font-bold uppercase tracking-wider disabled:opacity-40"
            >
              {t('admin.livestream.cancel')}
            </button>
            <button
              onClick={submit}
              disabled={saving || !form.url.trim()}
              className="flex items-center gap-1.5 px-4 py-2 bg-yellow-500 text-black font-bold text-xs uppercase tracking-wider rounded-lg hover:bg-yellow-400 disabled:opacity-40 transition-all"
            >
              <Save className="w-3.5 h-3.5" />
              {t('admin.livestream.save')}
            </button>
          </div>
        </div>
      </div>
    </Modal>
  );
}
