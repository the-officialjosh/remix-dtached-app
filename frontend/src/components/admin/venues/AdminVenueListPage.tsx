import { isPresent } from '../../../lib/utils';
import { useCallback, useEffect, useState } from 'react';
import { MapPin, Pencil, Plus, Trash2 } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';
import { Modal } from '../../shared/Modal';
import { api } from '../../../lib/api';
import type { Venue, VenueCreateInput } from '../../../types/venue';

type ModalState =
  | { mode: 'closed' }
  | { mode: 'create' }
  | { mode: 'edit'; venue: Venue };

/**
 * Admin Venue list page (A.8 — #730).
 *
 * Backend: AdminVenueController. Defers field-level editing to the
 * sibling AdminFieldListPage. Form is intentionally minimal — name +
 * location + capacity covers the bulk of the spec; amenities map editing
 * is deferred to a richer panel in a follow-up.
 */
export default function AdminVenueListPage() {
  const { t } = useLanguage();
  const [venues, setVenues] = useState<Venue[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [modal, setModal] = useState<ModalState>({ mode: 'closed' });
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const data = await api.adminVenues.list();
      setVenues(data);
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.venues.load_error');
      setLoadError(message);
      setVenues([]);
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => { void load(); }, [load]);

  const handleDelete = async (venue: Venue) => {
    if (!window.confirm(t('admin.venues.confirm_delete'))) return;
    setDeletingId(venue.id);
    setDeleteError(null);
    try {
      await api.adminVenues.delete(venue.id);
      setVenues((prev) => prev.filter((v) => v.id !== venue.id));
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.venues.delete_error');
      setDeleteError(message);
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col lg:flex-row lg:items-end lg:justify-between gap-4">
        <div>
          <h1 className="text-2xl lg:text-3xl font-black uppercase italic tracking-tighter text-white">
            {t('admin.venues.title')}
          </h1>
          <p className="text-sm text-zinc-500 mt-1">{t('admin.venues.subtitle')}</p>
        </div>
        <button
          type="button"
          onClick={() => setModal({ mode: 'create' })}
          className="inline-flex items-center justify-center gap-2 px-4 py-2.5 text-sm font-black uppercase tracking-wider text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 transition-colors"
        >
          <Plus className="w-4 h-4" />
          {t('admin.venues.new')}
        </button>
      </div>

      {loadError && <ErrorBanner message={loadError} />}
      {deleteError && <ErrorBanner message={deleteError} />}

      {loading ? (
        <div className="flex items-center justify-center py-16">
          <LoadingSpinner size="lg" />
          <span className="ml-3 text-sm text-zinc-500">{t('admin.venues.loading')}</span>
        </div>
      ) : venues.length === 0 && !loadError ? (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center">
          <MapPin className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-sm text-zinc-500">{t('admin.venues.empty')}</p>
        </div>
      ) : (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
          <ul className="divide-y divide-zinc-800/50">
            {venues.map((venue) => (
              <li key={venue.id} className="flex flex-col lg:flex-row lg:items-center gap-3 p-4 lg:p-5">
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-black uppercase tracking-tight text-white truncate">
                    {venue.name}
                  </p>
                  {venue.location && (
                    <p className="text-xs text-zinc-500 mt-0.5 truncate">{venue.location}</p>
                  )}
                  <p className="text-xs text-zinc-400 mt-1">
                    {t('admin.venues.field.fields_count').replace('{count}', String(venue.fieldCount))}
                  </p>
                </div>
                <div className="flex items-center gap-2 shrink-0 lg:ml-4">
                  <button
                    type="button"
                    onClick={() => setModal({ mode: 'edit', venue })}
                    className="px-3 py-2 text-xs font-bold text-zinc-300 bg-zinc-800/60 border border-zinc-800 rounded-lg hover:bg-zinc-800 transition-colors inline-flex items-center gap-1.5"
                    aria-label={t('admin.venues.actions.edit')}
                  >
                    <Pencil className="w-3.5 h-3.5" />
                    {t('admin.venues.actions.edit')}
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleDelete(venue)}
                    disabled={deletingId === venue.id}
                    className="px-3 py-2 text-xs font-bold text-red-400 bg-red-500/10 border border-red-500/20 rounded-lg hover:bg-red-500/20 transition-colors inline-flex items-center gap-1.5 disabled:opacity-50"
                    aria-label={t('admin.venues.actions.delete')}
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    {t('admin.venues.actions.delete')}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        </div>
      )}

      <VenueFormModal
        state={modal}
        onClose={() => setModal({ mode: 'closed' })}
        onSaved={() => {
          setModal({ mode: 'closed' });
          void load();
        }}
      />
    </div>
  );
}

function VenueFormModal({
  state, onClose, onSaved,
}: { state: ModalState; onClose: () => void; onSaved: () => void }) {
  const { t } = useLanguage();
  const open = state.mode !== 'closed';
  const editing = state.mode === 'edit' ? state.venue : null;

  const [name, setName] = useState('');
  const [location, setLocation] = useState('');
  const [capacity, setCapacity] = useState<string>('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setName(editing?.name ?? '');
    setLocation(editing?.location ?? '');
    setCapacity(isPresent(editing?.capacity) ? String(editing.capacity) : '');
    setError(null);
  }, [open, editing]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    const body: VenueCreateInput = {
      name,
      location: location || undefined,
      capacity: capacity ? Number(capacity) : undefined,
    };
    try {
      if (editing) {
        await api.adminVenues.update(editing.id, body);
      } else {
        await api.adminVenues.create(body);
      }
      onSaved();
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.venues.load_error');
      setError(message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal open={open} onClose={onClose} size="md">
      <form onSubmit={handleSubmit} className="space-y-4 p-6">
        <h2 className="text-xl font-black uppercase italic tracking-tighter text-white">
          {editing ? t('admin.venues.modal.edit_title') : t('admin.venues.modal.create_title')}
        </h2>
        {error && <ErrorBanner message={error} />}
        <label className="block">
          <span className="text-xs font-bold uppercase text-zinc-400">{t('admin.venues.field.name')}</span>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
            className="mt-1 block w-full px-3 py-2 bg-zinc-950/50 border border-zinc-800 rounded-lg text-white"
          />
        </label>
        <label className="block">
          <span className="text-xs font-bold uppercase text-zinc-400">{t('admin.venues.field.location')}</span>
          <input
            type="text"
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            className="mt-1 block w-full px-3 py-2 bg-zinc-950/50 border border-zinc-800 rounded-lg text-white"
          />
        </label>
        <label className="block">
          <span className="text-xs font-bold uppercase text-zinc-400">{t('admin.venues.field.capacity')}</span>
          <input
            type="number"
            min={1}
            value={capacity}
            onChange={(e) => setCapacity(e.target.value)}
            className="mt-1 block w-full px-3 py-2 bg-zinc-950/50 border border-zinc-800 rounded-lg text-white"
          />
        </label>
        <div className="flex items-center justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="px-4 py-2 text-sm font-bold text-zinc-300">
            {t('admin.venues.cancel')}
          </button>
          <button
            type="submit"
            disabled={submitting || !name.trim()}
            className="px-4 py-2 text-sm font-black uppercase tracking-wider text-black bg-yellow-500 rounded-lg disabled:opacity-50"
          >
            {t('admin.venues.save')}
          </button>
        </div>
      </form>
    </Modal>
  );
}
