import { useCallback, useEffect, useState } from 'react';
import { CalendarClock, Plus, Trash2 } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { AgendaItemInput } from '../../../lib/api/event';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';

interface AgendaRow {
  key: string;
  startTime: string; // datetime-local: "2026-06-27T13:00"
  label: string;
  labelFr: string;
  location: string;
}

const emptyRow = (): AgendaRow => ({
  key: `agenda-${Math.random().toString(36).slice(2, 10)}`,
  startTime: '',
  label: '',
  labelFr: '',
  location: '',
});

/**
 * Admin editor for an event's non-match agenda (#968). Loads the current items
 * for the selected event and saves the whole set in one PUT (full replace).
 */
export default function AgendaEditor({ eventId }: { eventId: number }) {
  const { t } = useLanguage();
  const [rows, setRows] = useState<AgendaRow[]>([emptyRow()]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    setSaved(false);
    (async () => {
      try {
        const items = await api.events.getAgenda(eventId);
        if (cancelled) return;
        const loaded: AgendaRow[] = (items ?? []).map((it) => ({
          key: `agenda-${it.id}`,
          startTime: (it.startTime ?? '').slice(0, 16),
          label: it.label ?? '',
          labelFr: it.labelFr ?? '',
          location: it.location ?? '',
        }));
        setRows(loaded.length > 0 ? loaded : [emptyRow()]);
      } catch (err) {
        if (!cancelled) setError((err as Error).message || t('admin.agenda.error_load'));
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => { cancelled = true; };
  }, [eventId, t]);

  const addRow = useCallback(() => setRows((p) => [...p, emptyRow()]), []);
  const removeRow = useCallback(
    (key: string) => setRows((p) => (p.length <= 1 ? [emptyRow()] : p.filter((r) => r.key !== key))),
    [],
  );
  const updateRow = useCallback(
    (key: string, patch: Partial<AgendaRow>) =>
      setRows((p) => p.map((r) => (r.key === key ? { ...r, ...patch } : r))),
    [],
  );

  async function handleSave() {
    setSaving(true);
    setError(null);
    setSaved(false);
    try {
      const items: AgendaItemInput[] = rows
        .filter((r) => r.startTime.trim() !== '' && r.label.trim() !== '')
        .map((r, i) => ({
          startTime: r.startTime,
          label: r.label.trim(),
          labelFr: r.labelFr.trim() || undefined,
          location: r.location.trim() || undefined,
          sortOrder: i,
        }));
      await api.events.setAgenda(eventId, items);
      setSaved(true);
    } catch (err) {
      setError((err as Error).message || t('admin.agenda.error_save'));
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 space-y-3">
      <div className="flex items-center gap-2">
        <CalendarClock className="w-4 h-4 text-yellow-500" />
        <h3 className="text-sm font-black uppercase tracking-tighter text-white">{t('admin.agenda.title')}</h3>
      </div>
      <p className="text-xs text-zinc-500">{t('admin.agenda.subtitle')}</p>

      {loading ? (
        <LoadingSpinner size="sm" />
      ) : (
        <>
          {rows.map((row) => (
            <div
              key={row.key}
              className="grid grid-cols-1 lg:grid-cols-12 gap-2 p-3 rounded-xl bg-zinc-950/60 border border-zinc-800/50"
            >
              <input
                type="datetime-local"
                aria-label={t('admin.agenda.time')}
                value={row.startTime}
                onChange={(e) => updateRow(row.key, { startTime: e.target.value })}
                className="lg:col-span-3 bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
              />
              <input
                type="text"
                aria-label={t('admin.agenda.label_en')}
                placeholder={t('admin.agenda.label_en')}
                value={row.label}
                onChange={(e) => updateRow(row.key, { label: e.target.value })}
                className="lg:col-span-3 bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
              />
              <input
                type="text"
                aria-label={t('admin.agenda.label_fr')}
                placeholder={t('admin.agenda.label_fr')}
                value={row.labelFr}
                onChange={(e) => updateRow(row.key, { labelFr: e.target.value })}
                className="lg:col-span-3 bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
              />
              <input
                type="text"
                aria-label={t('admin.agenda.location')}
                placeholder={t('admin.agenda.location')}
                value={row.location}
                onChange={(e) => updateRow(row.key, { location: e.target.value })}
                className="lg:col-span-2 bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
              />
              <div className="lg:col-span-1 flex items-center justify-end">
                <button
                  type="button"
                  onClick={() => removeRow(row.key)}
                  aria-label={t('admin.agenda.remove_row')}
                  className="p-1.5 rounded-lg text-zinc-500 hover:text-red-400"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            </div>
          ))}

          <div className="flex flex-col lg:flex-row gap-2 pt-1">
            <button
              type="button"
              onClick={addRow}
              className="flex items-center gap-1.5 px-3 py-2 rounded-lg bg-zinc-800 hover:bg-zinc-700 text-xs font-bold text-white"
            >
              <Plus className="w-3.5 h-3.5" />
              {t('admin.agenda.add_row')}
            </button>
            <button
              type="button"
              onClick={handleSave}
              disabled={saving}
              className="flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg bg-yellow-500 hover:bg-yellow-400 text-xs font-black uppercase text-zinc-950 disabled:opacity-40 lg:ml-auto"
            >
              {saving ? t('admin.agenda.saving') : t('admin.agenda.save')}
            </button>
          </div>

          {error && <ErrorBanner message={error} />}
          {saved && !error && <p className="text-xs text-green-400">{t('admin.agenda.saved')}</p>}
        </>
      )}
    </div>
  );
}
