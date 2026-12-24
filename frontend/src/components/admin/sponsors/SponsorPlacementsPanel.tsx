import { isPresent } from '../../../lib/utils';
import { useCallback, useEffect, useState } from 'react';
import { Pencil, Plus, Trash2, MapPin } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';
import { api } from '../../../lib/api';
import type { Sponsor } from '../../../types/sponsor';
import type { SponsorPlacement } from '../../../types/sponsorPlacement';
import type { TournamentEvent } from '../../../types/event';
import SponsorPlacementFormModal from './SponsorPlacementFormModal';

type ModalState =
  | { mode: 'closed' }
  | { mode: 'create' }
  | { mode: 'edit'; placement: SponsorPlacement };

const formatDateTime = (iso: string | null | undefined): string => {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '—';
  return d.toLocaleString();
};

interface Props {
  /** Sponsors list is loaded by the parent SponsorsHub; pass it down so
   *  switching tabs doesn't force a refetch. */
  sponsors: Sponsor[];
}

export default function SponsorPlacementsPanel({ sponsors }: Props) {
  const { t } = useLanguage();
  const [events, setEvents] = useState<TournamentEvent[]>([]);
  const [selectedEventId, setSelectedEventId] = useState<number | null>(null);
  const [placements, setPlacements] = useState<SponsorPlacement[]>([]);
  const [loadingEvents, setLoadingEvents] = useState(true);
  const [loadingPlacements, setLoadingPlacements] = useState(false);
  const [eventsError, setEventsError] = useState<string | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [deleteError, setDeleteError] = useState<string | null>(null);
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const [modal, setModal] = useState<ModalState>({ mode: 'closed' });

  // ─── Load events once ───
  useEffect(() => {
    (async () => {
      setLoadingEvents(true);
      setEventsError(null);
      try {
        const data = (await api.admin.getEvents()) as TournamentEvent[];
        setEvents(data ?? []);
        if (data && data.length > 0) {
          setSelectedEventId((prev) => prev ?? data[0].id);
        }
      } catch (err) {
        const message = err instanceof Error ? err.message : t('admin.placements.load_events_error');
        setEventsError(message);
      } finally {
        setLoadingEvents(false);
      }
    })();
  }, [t]);

  // ─── Load placements whenever the selected event changes ───
  const loadPlacements = useCallback(async () => {
    if (!isPresent(selectedEventId)) {
      setPlacements([]);
      return;
    }
    setLoadingPlacements(true);
    setLoadError(null);
    try {
      const data = await api.admin.getSponsorPlacements(selectedEventId);
      setPlacements(data);
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.placements.load_error');
      setLoadError(message);
      setPlacements([]);
    } finally {
      setLoadingPlacements(false);
    }
  }, [selectedEventId, t]);

  useEffect(() => { void loadPlacements(); }, [loadPlacements]);

  const openCreate = () => setModal({ mode: 'create' });
  const openEdit = (placement: SponsorPlacement) => setModal({ mode: 'edit', placement });
  const closeModal = () => setModal({ mode: 'closed' });

  const handleSaved = () => {
    closeModal();
    void loadPlacements();
  };

  const handleDelete = async (placement: SponsorPlacement) => {
    if (!window.confirm(t('admin.placements.confirm_delete'))) return;
    setDeletingId(placement.id);
    setDeleteError(null);
    try {
      await api.admin.deleteSponsorPlacement(placement.id);
      setPlacements((prev) => prev.filter((p) => p.id !== placement.id));
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.placements.delete_error');
      setDeleteError(message);
    } finally {
      setDeletingId(null);
    }
  };

  const editingPlacement = modal.mode === 'edit' ? modal.placement : null;
  const modalOpen = modal.mode !== 'closed';

  return (
    <div className="space-y-5">
      {/* Header: event selector + assign button */}
      <div className="flex flex-col lg:flex-row lg:items-end lg:justify-between gap-3">
        <div className="flex-1 max-w-md space-y-1.5">
          <label htmlFor="placements-event" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
            {t('admin.placements.select_event_label')}
          </label>
          <select
            id="placements-event"
            value={selectedEventId ?? ''}
            onChange={(e) => setSelectedEventId(e.target.value ? Number(e.target.value) : null)}
            disabled={loadingEvents || events.length === 0}
            className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:outline-none disabled:opacity-50"
          >
            {events.length === 0 ? (
              <option value="">
                {loadingEvents ? t('admin.placements.loading') : t('admin.placements.no_events')}
              </option>
            ) : (
              <>
                <option value="" disabled>{t('admin.placements.select_event')}</option>
                {events.map((ev) => (
                  <option key={ev.id} value={ev.id}>{ev.name}</option>
                ))}
              </>
            )}
          </select>
        </div>
        <button
          type="button"
          onClick={openCreate}
          disabled={!isPresent(selectedEventId) || sponsors.length === 0}
          className="inline-flex items-center justify-center gap-2 px-4 py-2.5 text-sm font-black uppercase tracking-wider text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 transition-colors disabled:opacity-50 disabled:hover:bg-yellow-500"
        >
          <Plus className="w-4 h-4" />
          {t('admin.placements.assign')}
        </button>
      </div>

      {eventsError && <ErrorBanner message={eventsError} />}
      {loadError && <ErrorBanner message={loadError} />}
      {deleteError && <ErrorBanner message={deleteError} />}

      {/* Placements list */}
      {loadingPlacements ? (
        <div className="flex items-center justify-center py-16">
          <LoadingSpinner size="lg" />
          <span className="ml-3 text-sm text-zinc-500">{t('admin.placements.loading')}</span>
        </div>
      ) : placements.length === 0 && !loadError ? (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center">
          <MapPin className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-sm text-zinc-500">{t('admin.placements.empty')}</p>
        </div>
      ) : (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
          {/* Desktop table */}
          <div className="hidden lg:block overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-zinc-900/60 text-[10px] font-bold uppercase tracking-widest text-zinc-500">
                <tr>
                  <th className="text-left px-4 py-3">{t('admin.placements.slot')}</th>
                  <th className="text-left px-4 py-3">{t('admin.placements.sponsor')}</th>
                  <th className="text-left px-4 py-3">{t('admin.placements.active_from')}</th>
                  <th className="text-left px-4 py-3">{t('admin.placements.active_to')}</th>
                  <th className="text-right px-4 py-3">{t('admin.placements.clicks')}</th>
                  <th className="px-4 py-3" />
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-800/50">
                {placements.map((p) => (
                  <tr key={p.id}>
                    <td className="px-4 py-3 text-xs font-bold uppercase tracking-wider text-zinc-300">
                      {t(`admin.placements.slot.${p.slot}`)}
                    </td>
                    <td className="px-4 py-3 text-white">{p.sponsorName}</td>
                    <td className="px-4 py-3 text-zinc-400 text-xs">{formatDateTime(p.activeFrom)}</td>
                    <td className="px-4 py-3 text-zinc-400 text-xs">{formatDateTime(p.activeTo)}</td>
                    <td className="px-4 py-3 text-right tabular-nums text-zinc-400">{p.clickCount}</td>
                    <td className="px-4 py-3">
                      <div className="flex items-center justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => openEdit(p)}
                          className="px-3 py-1.5 text-xs font-bold text-zinc-300 bg-zinc-800/60 border border-zinc-800 rounded-lg hover:bg-zinc-800 transition-colors inline-flex items-center gap-1.5"
                          aria-label={t('admin.placements.actions.edit')}
                        >
                          <Pencil className="w-3.5 h-3.5" />
                          {t('admin.placements.actions.edit')}
                        </button>
                        <button
                          type="button"
                          onClick={() => void handleDelete(p)}
                          disabled={deletingId === p.id}
                          className="px-3 py-1.5 text-xs font-bold text-red-400 bg-red-500/10 border border-red-500/20 rounded-lg hover:bg-red-500/20 transition-colors inline-flex items-center gap-1.5 disabled:opacity-50"
                          aria-label={t('admin.placements.actions.delete')}
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                          {t('admin.placements.actions.delete')}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Mobile stacked cards */}
          <ul className="lg:hidden divide-y divide-zinc-800/50">
            {placements.map((p) => (
              <li key={p.id} className="p-4 space-y-2">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <p className="text-[10px] font-bold uppercase tracking-widest text-zinc-500">
                      {t(`admin.placements.slot.${p.slot}`)}
                    </p>
                    <p className="text-sm font-black uppercase tracking-tight text-white mt-0.5">
                      {p.sponsorName}
                    </p>
                  </div>
                  <span className="text-xs text-zinc-500 tabular-nums">
                    {t('admin.placements.clicks')}: {p.clickCount}
                  </span>
                </div>
                <div className="grid grid-cols-2 gap-2 text-[11px] text-zinc-500">
                  <div>
                    <span className="block uppercase tracking-widest">{t('admin.placements.active_from')}</span>
                    <span className="text-zinc-300">{formatDateTime(p.activeFrom)}</span>
                  </div>
                  <div>
                    <span className="block uppercase tracking-widest">{t('admin.placements.active_to')}</span>
                    <span className="text-zinc-300">{formatDateTime(p.activeTo)}</span>
                  </div>
                </div>
                <div className="flex items-center gap-2 pt-1">
                  <button
                    type="button"
                    onClick={() => openEdit(p)}
                    className="px-3 py-1.5 text-xs font-bold text-zinc-300 bg-zinc-800/60 border border-zinc-800 rounded-lg hover:bg-zinc-800 transition-colors inline-flex items-center gap-1.5"
                  >
                    <Pencil className="w-3.5 h-3.5" />
                    {t('admin.placements.actions.edit')}
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleDelete(p)}
                    disabled={deletingId === p.id}
                    className="px-3 py-1.5 text-xs font-bold text-red-400 bg-red-500/10 border border-red-500/20 rounded-lg hover:bg-red-500/20 transition-colors inline-flex items-center gap-1.5 disabled:opacity-50"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    {t('admin.placements.actions.delete')}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        </div>
      )}

      <SponsorPlacementFormModal
        open={modalOpen}
        eventId={selectedEventId}
        placement={editingPlacement}
        sponsors={sponsors}
        onClose={closeModal}
        onSaved={handleSaved}
      />
    </div>
  );
}
