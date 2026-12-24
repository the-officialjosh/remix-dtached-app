import { isPresent } from '../../../lib/utils';
import { useCallback, useEffect, useState } from 'react';
import { Layers, Trash2, Wand2 } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';
import { Modal } from '../../shared/Modal';
import { api } from '../../../lib/api';
import type { Venue, VenueField, FieldCondition, FieldBulkConditionInput } from '../../../types/venue';

const CONDITIONS: FieldCondition[] = ['EXCELLENT', 'GOOD', 'FAIR', 'POOR'];

const conditionColor = (c: FieldCondition | null): string => {
  switch (c) {
    case 'EXCELLENT': return 'text-green-400';
    case 'GOOD': return 'text-blue-400';
    case 'FAIR': return 'text-yellow-400';
    case 'POOR': return 'text-red-400';
    default: return 'text-zinc-500';
  }
};

/**
 * Admin Field list page (A.8 — #730). Filters by venue, supports bulk
 * condition updates after rain / inspections via FieldVenueService.
 */
export default function AdminFieldListPage() {
  const { t } = useLanguage();
  const [venues, setVenues] = useState<Venue[]>([]);
  const [selectedVenueId, setSelectedVenueId] = useState<number | null>(null);
  const [fields, setFields] = useState<VenueField[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [selectedIds, setSelectedIds] = useState<Set<number>>(new Set());
  const [bulkOpen, setBulkOpen] = useState(false);

  useEffect(() => {
    void (async () => {
      try {
        const v = await api.adminVenues.list();
        setVenues(v);
        if (v.length > 0 && !isPresent(selectedVenueId)) setSelectedVenueId(v[0].id);
      } catch (err) {
        setError(err instanceof Error ? err.message : t('admin.fields.load_error'));
      }
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const loadFields = useCallback(async (venueId: number) => {
    setLoading(true);
    setError(null);
    try {
      const data = await api.adminFields.listByVenue(venueId);
      setFields(data);
      setSelectedIds(new Set());
    } catch (err) {
      setError(err instanceof Error ? err.message : t('admin.fields.load_error'));
      setFields([]);
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    if (isPresent(selectedVenueId)) void loadFields(selectedVenueId);
  }, [selectedVenueId, loadFields]);

  const toggleSelected = (id: number) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id); else next.add(id);
      return next;
    });
  };

  const handleDelete = async (field: VenueField) => {
    if (!window.confirm(t('admin.fields.confirm_delete'))) return;
    try {
      await api.adminFields.delete(field.id);
      setFields((prev) => prev.filter((f) => f.id !== field.id));
    } catch (err) {
      setError(err instanceof Error ? err.message : t('admin.fields.delete_error'));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col lg:flex-row lg:items-end lg:justify-between gap-4">
        <div>
          <h1 className="text-2xl lg:text-3xl font-black uppercase italic tracking-tighter text-white">
            {t('admin.fields.title')}
          </h1>
          <p className="text-sm text-zinc-500 mt-1">{t('admin.fields.subtitle')}</p>
        </div>
        <div className="flex items-center gap-2">
          <select
            value={selectedVenueId ?? ''}
            onChange={(e) => setSelectedVenueId(e.target.value ? Number(e.target.value) : null)}
            className="px-3 py-2 bg-zinc-950/50 border border-zinc-800 rounded-lg text-white text-sm"
            aria-label={t('admin.fields.select_venue')}
          >
            <option value="">{t('admin.fields.select_venue')}</option>
            {venues.map((v) => (
              <option key={v.id} value={v.id}>{v.name}</option>
            ))}
          </select>
          <button
            type="button"
            onClick={() => setBulkOpen(true)}
            disabled={selectedIds.size === 0}
            className="inline-flex items-center gap-2 px-4 py-2.5 text-sm font-black uppercase tracking-wider text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 disabled:opacity-40"
          >
            <Wand2 className="w-4 h-4" />
            {t('admin.fields.bulk_update')}
          </button>
        </div>
      </div>

      {error && <ErrorBanner message={error} />}

      {loading ? (
        <div className="flex items-center justify-center py-16">
          <LoadingSpinner size="lg" />
          <span className="ml-3 text-sm text-zinc-500">{t('admin.fields.loading')}</span>
        </div>
      ) : !isPresent(selectedVenueId) ? (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center">
          <Layers className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-sm text-zinc-500">{t('admin.fields.select_venue')}</p>
        </div>
      ) : fields.length === 0 ? (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center">
          <Layers className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-sm text-zinc-500">{t('admin.fields.empty')}</p>
        </div>
      ) : (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
          <ul className="divide-y divide-zinc-800/50">
            {fields.map((field) => {
              const cond = field.fieldCondition;
              const condLabel = cond
                ? t(`admin.fields.condition.${cond}`)
                : t('admin.fields.condition.unknown');
              return (
                <li key={field.id} className="flex flex-col lg:flex-row lg:items-center gap-3 p-4 lg:p-5">
                  <input
                    type="checkbox"
                    checked={selectedIds.has(field.id)}
                    onChange={() => toggleSelected(field.id)}
                    aria-label={t('admin.fields.select_field')}
                    className="w-4 h-4"
                  />
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-black uppercase tracking-tight text-white">
                      {isPresent(field.fieldNumber) ? `#${field.fieldNumber} · ` : ''}{field.name}
                    </p>
                    <p className="text-xs mt-1">
                      <span className={conditionColor(cond)}>{condLabel}</span>
                      {isPresent(field.weatherTempCelsius) && (
                        <span className="text-zinc-500 ml-2">
                          {field.weatherTempCelsius}°C
                          {isPresent(field.weatherHumidityPct) ? `, ${field.weatherHumidityPct}%` : ''}
                        </span>
                      )}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => void handleDelete(field)}
                    className="px-3 py-2 text-xs font-bold text-red-400 bg-red-500/10 border border-red-500/20 rounded-lg inline-flex items-center gap-1.5"
                    aria-label={t('admin.venues.actions.delete')}
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    {t('admin.venues.actions.delete')}
                  </button>
                </li>
              );
            })}
          </ul>
        </div>
      )}

      <BulkConditionModal
        open={bulkOpen}
        fieldIds={Array.from(selectedIds)}
        onClose={() => setBulkOpen(false)}
        onSaved={() => {
          setBulkOpen(false);
          if (isPresent(selectedVenueId)) void loadFields(selectedVenueId);
        }}
      />
    </div>
  );
}

function BulkConditionModal({
  open, fieldIds, onClose, onSaved,
}: {
  open: boolean;
  fieldIds: number[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const { t } = useLanguage();
  const [condition, setCondition] = useState<FieldCondition>('GOOD');
  const [temp, setTemp] = useState('');
  const [humidity, setHumidity] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setCondition('GOOD');
    setTemp('');
    setHumidity('');
    setReason('');
    setError(null);
  }, [open]);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (fieldIds.length === 0) return;
    setSubmitting(true);
    setError(null);
    const body: FieldBulkConditionInput = {
      fieldIds,
      condition,
      weatherTempCelsius: temp ? Number(temp) : undefined,
      weatherHumidityPct: humidity ? Number(humidity) : undefined,
      reason: reason || undefined,
    };
    try {
      await api.adminFields.bulkCondition(body);
      onSaved();
    } catch (err) {
      setError(err instanceof Error ? err.message : t('admin.fields.bulk.error'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal open={open} onClose={onClose} size="md">
      <form onSubmit={submit} className="space-y-4 p-6">
        <h2 className="text-xl font-black uppercase italic tracking-tighter text-white">
          {t('admin.fields.bulk.title')}
        </h2>
        {error && <ErrorBanner message={error} />}
        <label className="block">
          <span className="text-xs font-bold uppercase text-zinc-400">{t('admin.fields.bulk.condition')}</span>
          <select
            value={condition}
            onChange={(e) => setCondition(e.target.value as FieldCondition)}
            className="mt-1 block w-full px-3 py-2 bg-zinc-950/50 border border-zinc-800 rounded-lg text-white"
          >
            {CONDITIONS.map((c) => (
              <option key={c} value={c}>{t(`admin.fields.condition.${c}`)}</option>
            ))}
          </select>
        </label>
        <div className="grid grid-cols-2 gap-3">
          <label className="block">
            <span className="text-xs font-bold uppercase text-zinc-400">{t('admin.fields.bulk.temp')}</span>
            <input
              type="number"
              value={temp}
              onChange={(e) => setTemp(e.target.value)}
              className="mt-1 block w-full px-3 py-2 bg-zinc-950/50 border border-zinc-800 rounded-lg text-white"
            />
          </label>
          <label className="block">
            <span className="text-xs font-bold uppercase text-zinc-400">{t('admin.fields.bulk.humidity')}</span>
            <input
              type="number"
              value={humidity}
              onChange={(e) => setHumidity(e.target.value)}
              className="mt-1 block w-full px-3 py-2 bg-zinc-950/50 border border-zinc-800 rounded-lg text-white"
            />
          </label>
        </div>
        <label className="block">
          <span className="text-xs font-bold uppercase text-zinc-400">{t('admin.fields.bulk.reason')}</span>
          <input
            type="text"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            maxLength={500}
            className="mt-1 block w-full px-3 py-2 bg-zinc-950/50 border border-zinc-800 rounded-lg text-white"
          />
        </label>
        <div className="flex items-center justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="px-4 py-2 text-sm font-bold text-zinc-300">
            {t('admin.fields.cancel')}
          </button>
          <button
            type="submit"
            disabled={submitting || fieldIds.length === 0}
            className="px-4 py-2 text-sm font-black uppercase tracking-wider text-black bg-yellow-500 rounded-lg disabled:opacity-50"
          >
            {t('admin.fields.bulk.apply')}
          </button>
        </div>
      </form>
    </Modal>
  );
}
