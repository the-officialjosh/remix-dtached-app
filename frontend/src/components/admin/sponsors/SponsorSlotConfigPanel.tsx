import { useCallback, useEffect, useState } from 'react';
import { Pencil, Save, X } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';
import { api } from '../../../lib/api';
import type { SponsorSlot } from '../../../types/sponsorPlacement';
import type { SponsorSlotConfig } from '../../../types/sponsorSlotConfig';

const MIN_MAX = 1;
const MAX_MAX = 100;

/**
 * Admin panel for the per-slot {@code maxPlacements} cap defined in V120
 * (J.5 / #842). Renders one editable row per SponsorSlot; PATCH on save.
 *
 * <p>The cap is enforced server-side in the placement-create flow — this UI
 * only mutates the config rows. No create / delete: rows are seeded by V120.
 */
export default function SponsorSlotConfigPanel() {
  const { t } = useLanguage();
  const [rows, setRows] = useState<SponsorSlotConfig[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [editingSlot, setEditingSlot] = useState<SponsorSlot | null>(null);
  const [draftValue, setDraftValue] = useState<string>('');
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const data = await api.admin.getSponsorSlotConfigs();
      setRows(data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : t('admin.sponsorSlots.load_error');
      setLoadError(msg);
      setRows([]);
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    void load();
  }, [load]);

  const beginEdit = (row: SponsorSlotConfig) => {
    setEditingSlot(row.slot);
    setDraftValue(String(row.maxPlacements));
    setSaveError(null);
  };

  const cancelEdit = () => {
    setEditingSlot(null);
    setDraftValue('');
    setSaveError(null);
  };

  const save = async (slot: SponsorSlot) => {
    const parsed = Number.parseInt(draftValue, 10);
    if (!Number.isFinite(parsed) || parsed < MIN_MAX || parsed > MAX_MAX) {
      setSaveError(t('admin.sponsorSlots.invalid'));
      return;
    }
    setSaving(true);
    setSaveError(null);
    try {
      const updated = await api.admin.updateSponsorSlotConfig(slot, {
        maxPlacements: parsed,
      });
      setRows((prev) => prev.map((r) => (r.slot === slot ? updated : r)));
      cancelEdit();
    } catch (err) {
      const msg = err instanceof Error ? err.message : t('admin.sponsorSlots.save_error');
      setSaveError(msg);
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center py-16">
        <LoadingSpinner size="lg" />
        <span className="ml-3 text-sm text-zinc-500">{t('admin.sponsorSlots.loading')}</span>
      </div>
    );
  }
  if (loadError) return <ErrorBanner message={loadError} />;

  return (
    <section className="rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-4 md:p-6">
      <header className="mb-4">
        <h2 className="font-black uppercase italic tracking-tighter text-xl text-white">
          {t('admin.sponsorSlots.title')}
        </h2>
        <p className="text-sm text-zinc-400 mt-1">{t('admin.sponsorSlots.subtitle')}</p>
      </header>

      {saveError && (
        <div className="mb-4">
          <ErrorBanner message={saveError} />
        </div>
      )}

      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead>
            <tr className="text-left text-zinc-400 uppercase text-xs tracking-wider">
              <th className="py-2 pr-4">{t('admin.sponsorSlots.col_slot')}</th>
              <th className="py-2 pr-4">{t('admin.sponsorSlots.col_max')}</th>
              <th className="py-2 pr-4 text-right">{t('admin.sponsorSlots.col_actions')}</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => {
              const isEditing = editingSlot === row.slot;
              return (
                <tr key={row.slot} className="border-t border-zinc-800/50">
                  <td className="py-3 pr-4 text-zinc-100">
                    {t(`admin.placements.slot.${row.slot}`)}
                  </td>
                  <td className="py-3 pr-4">
                    {isEditing ? (
                      <input
                        type="number"
                        min={MIN_MAX}
                        max={MAX_MAX}
                        value={draftValue}
                        onChange={(e) => setDraftValue(e.target.value)}
                        className="w-20 rounded bg-zinc-800/60 border border-zinc-700 px-2 py-1 text-zinc-100"
                        aria-label={t('admin.sponsorSlots.col_max')}
                      />
                    ) : (
                      <span className="text-zinc-100 tabular-nums">{row.maxPlacements}</span>
                    )}
                  </td>
                  <td className="py-3 pr-0 text-right">
                    {isEditing ? (
                      <div className="inline-flex gap-2">
                        <button
                          type="button"
                          onClick={() => void save(row.slot)}
                          disabled={saving}
                          className="inline-flex items-center gap-1 rounded bg-emerald-600/80 hover:bg-emerald-600 px-3 py-1 text-white text-xs disabled:opacity-50"
                        >
                          <Save size={14} />
                          {saving ? t('admin.sponsorSlots.saving') : t('admin.sponsorSlots.save')}
                        </button>
                        <button
                          type="button"
                          onClick={cancelEdit}
                          disabled={saving}
                          className="inline-flex items-center gap-1 rounded bg-zinc-800/60 hover:bg-zinc-700 px-3 py-1 text-zinc-200 text-xs disabled:opacity-50"
                        >
                          <X size={14} />
                          {t('admin.sponsorSlots.cancel')}
                        </button>
                      </div>
                    ) : (
                      <button
                        type="button"
                        onClick={() => beginEdit(row)}
                        className="inline-flex items-center gap-1 rounded bg-zinc-800/60 hover:bg-zinc-700 px-3 py-1 text-zinc-200 text-xs"
                      >
                        <Pencil size={14} />
                        {t('admin.sponsorSlots.edit')}
                      </button>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </section>
  );
}
