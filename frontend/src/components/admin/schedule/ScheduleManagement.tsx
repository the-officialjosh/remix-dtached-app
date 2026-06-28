import { useCallback, useEffect, useMemo, useState } from 'react';
import { CalendarDays, Plus, Trash2, AlertTriangle, ClipboardList } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { ScheduleConflictDTO, ScheduleSlotInput, ScheduleSlotResult } from '../../../lib/api/admin';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';
import AgendaEditor from './AgendaEditor';
import GameScoresEditor from './GameScoresEditor';

interface EventOption {
  id: number;
  name: string;
}

interface RowState {
  key: string;
  fieldId: string;
  startTime: string;
  homeTeamId: string;
  awayTeamId: string;
  durationMinutes: string;
}

const emptyRow = (): RowState => ({
  key: `row-${Math.random().toString(36).slice(2, 10)}`,
  fieldId: '',
  startTime: '',
  homeTeamId: '',
  awayTeamId: '',
  durationMinutes: '60',
});

/**
 * Admin-only bulk schedule management. Event selector at top; a repeatable
 * row form below; conflict results render inline with red-border highlighting
 * on any row whose persisted id appears in the conflicts payload.
 */
export default function ScheduleManagement() {
  const { t } = useLanguage();

  const [events, setEvents] = useState<EventOption[]>([]);
  const [eventsError, setEventsError] = useState<string | null>(null);
  const [loadingEvents, setLoadingEvents] = useState(false);
  const [selectedEventId, setSelectedEventId] = useState<number | null>(null);

  const [rows, setRows] = useState<RowState[]>([emptyRow()]);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [conflicts, setConflicts] = useState<ScheduleConflictDTO[]>([]);
  const [slotResults, setSlotResults] = useState<ScheduleSlotResult[]>([]);

  // Load events for the selector
  useEffect(() => {
    let cancelled = false;
    setLoadingEvents(true);
    setEventsError(null);
    (async () => {
      try {
        const res = await api.admin.getEvents();
        if (cancelled) return;
        const list = Array.isArray(res) ? res : [];
        const normalized: EventOption[] = list
          .map((e: Record<string, unknown>) => ({
            id: Number(e.id),
            name: String(e.name ?? `Event #${e.id}`),
          }))
          .filter((e: EventOption) => Number.isFinite(e.id));
        setEvents(normalized);
      } catch (err) {
        if (!cancelled) {
          setEventsError((err as Error).message || t('admin.schedule.error_load_events'));
        }
      } finally {
        if (!cancelled) setLoadingEvents(false);
      }
    })();
    return () => { cancelled = true; };
  }, []);

  const addRow = useCallback(() => {
    setRows((prev) => [...prev, emptyRow()]);
  }, []);

  const removeRow = useCallback((key: string) => {
    setRows((prev) => (prev.length <= 1 ? prev : prev.filter((r) => r.key !== key)));
  }, []);

  const updateRow = useCallback((key: string, patch: Partial<RowState>) => {
    setRows((prev) => prev.map((r) => (r.key === key ? { ...r, ...patch } : r)));
  }, []);

  const rowIsValid = (r: RowState) =>
    r.fieldId.trim() !== '' && r.startTime.trim() !== '' &&
    r.homeTeamId.trim() !== '' && r.awayTeamId.trim() !== '';

  const canSubmit = selectedEventId !== null && rows.every(rowIsValid) && !submitting;

  const conflictedIdSet = useMemo(() => {
    const s = new Set<number>();
    conflicts.forEach((c) => {
      if (typeof c.gameAId === 'number' && c.gameAId > 0) s.add(c.gameAId);
      if (typeof c.gameBId === 'number' && c.gameBId > 0) s.add(c.gameBId);
    });
    return s;
  }, [conflicts]);

  async function handleSubmit() {
    if (selectedEventId === null) return;
    setSubmitting(true);
    setSubmitError(null);
    try {
      const payload: { eventId: number; defaultDurationMinutes?: number; games: ScheduleSlotInput[] } = {
        eventId: selectedEventId,
        defaultDurationMinutes: 60,
        games: rows.map((r) => ({
          fieldId: Number(r.fieldId),
          startTime: r.startTime,
          homeTeamId: Number(r.homeTeamId),
          awayTeamId: Number(r.awayTeamId),
          durationMinutes: r.durationMinutes ? Number(r.durationMinutes) : undefined,
        })),
      };
      const response = await api.admin.bulkSchedule(payload);
      setConflicts(response.conflicts ?? []);
      setSlotResults(response.results ?? []);
    } catch (err) {
      setSubmitError((err as Error).message || t('admin.schedule.error_bulk_submit'));
    } finally {
      setSubmitting(false);
    }
  }

  // Header
  return (
    <div className="space-y-6">
      <div>
        <div className="flex items-center gap-2 mb-1">
          <ClipboardList className="w-5 h-5 text-yellow-500" />
          <h2 className="text-xl font-black uppercase italic tracking-tighter text-white">
            {t('admin.schedule.title')}
          </h2>
        </div>
        <p className="text-xs text-zinc-500">{t('admin.schedule.subtitle')}</p>
      </div>

      {/* Event selector */}
      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4">
        <label className="block text-[10px] uppercase font-bold tracking-widest text-zinc-500 mb-1.5">
          {t('admin.schedule.select_event')}
        </label>
        {loadingEvents ? (
          <LoadingSpinner size="sm" />
        ) : eventsError ? (
          <ErrorBanner message={eventsError} />
        ) : (
          <select
            aria-label={t('admin.schedule.select_event')}
            value={selectedEventId ?? ''}
            onChange={(e) => {
              const v = e.target.value;
              setSelectedEventId(v === '' ? null : Number(v));
              setConflicts([]);
              setSlotResults([]);
            }}
            className="w-full bg-zinc-950 border border-zinc-800 rounded-xl px-3 py-2 text-sm text-white"
          >
            <option value="">—</option>
            {events.map((ev) => (
              <option key={ev.id} value={ev.id}>{ev.name}</option>
            ))}
          </select>
        )}
      </div>

      {selectedEventId === null ? (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center">
          <CalendarDays className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-sm text-zinc-500">{t('admin.schedule.no_event_selected')}</p>
        </div>
      ) : (
        <>
          {/* Bulk-create form */}
          <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 space-y-3">
            <h3 className="text-sm font-black uppercase tracking-tighter text-white">
              {t('admin.schedule.bulk_create')}
            </h3>

            {rows.map((row) => {
              // After submit, the backend returns a `results[]` list ordered
              // identically to the request's `games[]`, so `results[rowIdx]`
              // is the canonical gameId for this row regardless of whether
              // it was a create or an update.
              const rowIdx = rows.findIndex((r) => r.key === row.key);
              const assignedId = slotResults[rowIdx]?.gameId;
              const isConflicted = typeof assignedId === 'number' && conflictedIdSet.has(assignedId);
              return (
                <div
                  key={row.key}
                  className={`grid grid-cols-1 lg:grid-cols-6 gap-2 p-3 rounded-xl bg-zinc-950/60 border ${
                    isConflicted ? 'border-red-500/50' : 'border-zinc-800/50'
                  }`}
                  data-testid="schedule-row"
                >
                  <input
                    type="number"
                    min={1}
                    aria-label={t('admin.schedule.field')}
                    placeholder={t('admin.schedule.field_placeholder')}
                    value={row.fieldId}
                    onChange={(e) => updateRow(row.key, { fieldId: e.target.value })}
                    className="bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
                  />
                  <input
                    type="datetime-local"
                    aria-label={t('admin.schedule.start_time')}
                    value={row.startTime}
                    onChange={(e) => updateRow(row.key, { startTime: e.target.value })}
                    className="bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
                  />
                  <input
                    type="number"
                    min={1}
                    aria-label={t('admin.schedule.home')}
                    placeholder={t('admin.schedule.home_placeholder')}
                    value={row.homeTeamId}
                    onChange={(e) => updateRow(row.key, { homeTeamId: e.target.value })}
                    className="bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
                  />
                  <input
                    type="number"
                    min={1}
                    aria-label={t('admin.schedule.away')}
                    placeholder={t('admin.schedule.away_placeholder')}
                    value={row.awayTeamId}
                    onChange={(e) => updateRow(row.key, { awayTeamId: e.target.value })}
                    className="bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
                  />
                  <input
                    type="number"
                    min={15}
                    step={15}
                    aria-label={t('admin.schedule.duration')}
                    value={row.durationMinutes}
                    onChange={(e) => updateRow(row.key, { durationMinutes: e.target.value })}
                    className="bg-zinc-900 border border-zinc-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
                  />
                  <div className="flex items-center justify-end gap-2">
                    {isConflicted && (
                      <span
                        title={t('admin.schedule.conflict_with').replace('{otherGame}', String(assignedId ?? ''))}
                        className="text-[10px] font-bold text-red-400 flex items-center gap-1"
                      >
                        <AlertTriangle className="w-3 h-3" />
                        {t('admin.schedule.conflict_with').replace('{otherGame}', String(assignedId ?? ''))}
                      </span>
                    )}
                    <button
                      type="button"
                      onClick={() => removeRow(row.key)}
                      disabled={rows.length <= 1}
                      aria-label={t('admin.schedule.remove_row')}
                      className="p-1.5 rounded-lg text-zinc-500 hover:text-red-400 disabled:opacity-30"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              );
            })}

            <div className="flex flex-col lg:flex-row gap-2 pt-1">
              <button
                type="button"
                onClick={addRow}
                className="flex items-center gap-1.5 px-3 py-2 rounded-lg bg-zinc-800 hover:bg-zinc-700 text-xs font-bold text-white"
              >
                <Plus className="w-3.5 h-3.5" />
                {t('admin.schedule.add_row')}
              </button>
              <button
                type="button"
                onClick={handleSubmit}
                disabled={!canSubmit}
                className="flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg bg-yellow-500 hover:bg-yellow-400 text-xs font-black uppercase text-zinc-950 disabled:opacity-40 disabled:cursor-not-allowed lg:ml-auto"
              >
                {submitting ? t('admin.schedule.submitting') : t('admin.schedule.submit')}
              </button>
            </div>

            {submitError && <ErrorBanner message={submitError} />}
          </div>

          {/* Conflicts summary panel */}
          <div
            data-testid="schedule-conflicts-panel"
            className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4"
          >
            <h3 className="text-sm font-black uppercase tracking-tighter text-white mb-2">
              {t('admin.schedule.conflicts_found')}
            </h3>
            {conflicts.length === 0 ? (
              <p className="text-xs text-zinc-500">{t('admin.schedule.no_conflicts')}</p>
            ) : (
              <ul className="space-y-2">
                {conflicts.map((c, i) => (
                  <li
                    key={`${c.gameAId}-${c.gameBId}-${i}`}
                    className="text-xs text-red-300 border border-red-500/50 rounded-lg px-3 py-2 flex items-center gap-2"
                  >
                    <AlertTriangle className="w-3.5 h-3.5 text-red-400 shrink-0" />
                    <span>
                      #{c.gameAId} ↔ #{c.gameBId} — {t('admin.schedule.field')} #{c.fieldId} ({c.overlapStart} → {c.overlapEnd})
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </div>

          {/* Non-match agenda editor for this event (#968) */}
          <AgendaEditor eventId={selectedEventId} />

          {/* Enter game scores (#974) — marking FINAL recomputes standings */}
          <GameScoresEditor eventId={selectedEventId} />
        </>
      )}
    </div>
  );
}
