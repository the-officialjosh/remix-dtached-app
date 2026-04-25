import React, { useCallback, useMemo, useState } from 'react';
import { GripVertical, Calendar, Clock } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import { useAsyncData } from '../../hooks/useAsyncData';
import { useToast } from '../../hooks/useToast';
import { PageErrorState, PageListSkeleton } from '../shared/PageStateBanner';
import type {
  PublicScheduleGame,
  PublicScheduleResponse,
} from '../../lib/api/schedule';
import type { ApiError } from '../../lib/api/client';

/**
 * Admin game-management page for A.9 / #731.
 *
 * <p>Fetches the public schedule for an event and renders it as a grid
 * grouped by date → field lane. Each card supports:
 * <ul>
 *   <li>Drag-and-drop between field/time slots — on drop we PATCH the
 *       backend with the new {@code fieldId} + {@code startTime}, apply an
 *       optimistic update, and roll back on failure.</li>
 *   <li>A "Reschedule" button that opens a minimal modal with date/time +
 *       field inputs — the mobile-friendly fallback since HTML5 DnD does
 *       not support touch.</li>
 *   <li>Inline notes editor that autosaves on blur.</li>
 * </ul>
 *
 * <p>We reuse the public schedule endpoint instead of introducing a new
 * admin list — the admin just needs visibility, and the public projection
 * carries round/game#/notes plus field ids which is everything we need.
 */
interface AdminGameSchedulePageProps {
  eventId: number;
}

interface FieldOption {
  id: number;
  name: string;
}

interface RescheduleModalState {
  game: PublicScheduleGame;
  startTime: string;
  fieldId: number | null;
}

/**
 * Format a LocalDateTime-ish ISO string to {@code datetime-local} input value
 * (no timezone suffix). The backend emits {@code "2026-06-27T11:00:00"}
 * already; this trims seconds for nicer input display.
 */
function toInputDateTime(iso: string): string {
  // Strip seconds + tz: "2026-06-27T11:00:00" -> "2026-06-27T11:00"
  return iso.length >= 16 ? iso.slice(0, 16) : iso;
}

function formatTime(iso: string, locale: string): string {
  try {
    return new Date(iso).toLocaleTimeString(locale, {
      hour: 'numeric',
      minute: '2-digit',
    });
  } catch {
    return iso;
  }
}

function formatDay(iso: string, locale: string): string {
  try {
    const [y, m, d] = iso.split('-').map(Number);
    const dt = new Date(y, (m ?? 1) - 1, d ?? 1);
    return dt.toLocaleDateString(locale, {
      weekday: 'long',
      month: 'short',
      day: 'numeric',
    });
  } catch {
    return iso;
  }
}

export default function AdminGameSchedulePage({ eventId }: AdminGameSchedulePageProps) {
  const { t, language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';
  const { showToast, ToastOverlay } = useToast();

  const { data, loading, error, refetch } = useAsyncData<PublicScheduleResponse>(
    () => api.schedule.getSchedule(eventId),
    [eventId],
  );

  // Local override map so we can apply optimistic moves without mutating
  // the cached response. Keyed by game id → patched fields.
  const [overrides, setOverrides] = useState<Record<number, Partial<PublicScheduleGame>>>({});
  const [savingNotesFor, setSavingNotesFor] = useState<number | null>(null);
  const [modalState, setModalState] = useState<RescheduleModalState | null>(null);
  const [dragGameId, setDragGameId] = useState<number | null>(null);

  // Derive the flat game list with overrides applied so render reads the
  // authoritative state without mutating the underlying useAsyncData cache.
  const daysWithOverrides = useMemo(() => {
    if (!data) return [];
    return data.days.map((day) => ({
      date: day.date,
      games: day.games.map((g) => ({ ...g, ...overrides[g.id] })),
    }));
  }, [data, overrides]);

  // Collect the unique field list from the games we rendered so the
  // reschedule modal can list the event's actual fields without a second
  // fetch. This is best-effort — some games may have no field assigned.
  const fieldOptions = useMemo<FieldOption[]>(() => {
    const seen = new Map<number, string>();
    daysWithOverrides.forEach((day) =>
      day.games.forEach((g) => {
        if (g.field?.id !== undefined && g.field?.name) {
          seen.set(g.field.id, g.field.name);
        }
      }),
    );
    return Array.from(seen.entries()).map(([id, name]) => ({ id, name }));
  }, [daysWithOverrides]);

  const handleDropOnSlot = useCallback(
    async (gameId: number, targetFieldId: number, targetStartTime: string) => {
      const original = daysWithOverrides
        .flatMap((d) => d.games)
        .find((g) => g.id === gameId);
      if (!original) return;

      const noChange =
        original.field?.id === targetFieldId && original.startTime === targetStartTime;
      if (noChange) return;

      const targetFieldName =
        fieldOptions.find((f) => f.id === targetFieldId)?.name ?? original.field?.name;

      // Optimistic update
      setOverrides((prev) => ({
        ...prev,
        [gameId]: {
          ...prev[gameId],
          startTime: targetStartTime,
          field: {
            id: targetFieldId,
            name: targetFieldName ?? original.field?.name ?? '',
          },
        },
      }));

      try {
        await api.adminGames.patch(gameId, {
          fieldId: targetFieldId,
          startTime: targetStartTime,
        });
        showToast(t('admin.games.reschedule.saved'));
      } catch (err) {
        // Rollback
        setOverrides((prev) => {
          const next = { ...prev };
          delete next[gameId];
          return next;
        });
        const apiErr = err as ApiError;
        const msg =
          apiErr.status === 409
            ? t('admin.games.reschedule.conflict')
            : apiErr.message || t('admin.games.reschedule.save_failed');
        showToast(msg, 'error');
      }
    },
    [daysWithOverrides, fieldOptions, showToast, t],
  );

  const handleNotesBlur = useCallback(
    async (gameId: number, nextNotes: string, previousNotes: string | undefined) => {
      if (nextNotes === (previousNotes ?? '')) return;
      setSavingNotesFor(gameId);
      try {
        await api.adminGames.patch(gameId, { notes: nextNotes });
        setOverrides((prev) => ({
          ...prev,
          [gameId]: { ...prev[gameId], notes: nextNotes },
        }));
        showToast(t('admin.games.reschedule.notes_saved'));
      } catch (err) {
        const apiErr = err as ApiError;
        showToast(
          apiErr.message || t('admin.games.reschedule.save_failed'),
          'error',
        );
      } finally {
        setSavingNotesFor(null);
      }
    },
    [showToast, t],
  );

  const handleModalSubmit = useCallback(
    async (state: RescheduleModalState) => {
      if (!state.fieldId) return;
      try {
        await api.adminGames.patch(state.game.id, {
          fieldId: state.fieldId,
          // Re-append seconds so the backend LocalDateTime parser accepts it.
          startTime: state.startTime.length === 16
            ? `${state.startTime}:00`
            : state.startTime,
        });
        setOverrides((prev) => ({
          ...prev,
          [state.game.id]: {
            ...prev[state.game.id],
            startTime: state.startTime.length === 16
              ? `${state.startTime}:00`
              : state.startTime,
            field: {
              id: state.fieldId,
              name:
                fieldOptions.find((f) => f.id === state.fieldId)?.name ??
                state.game.field?.name ??
                '',
            },
          },
        }));
        showToast(t('admin.games.reschedule.saved'));
        setModalState(null);
      } catch (err) {
        const apiErr = err as ApiError;
        const msg =
          apiErr.status === 409
            ? t('admin.games.reschedule.conflict')
            : apiErr.message || t('admin.games.reschedule.save_failed');
        showToast(msg, 'error');
      }
    },
    [fieldOptions, showToast, t],
  );

  if (loading && !data) {
    return (
      <div className="space-y-6" aria-busy="true" aria-live="polite">
        <p className="sr-only">{t('admin.games.reschedule.loading_event')}</p>
        <PageListSkeleton rows={6} />
      </div>
    );
  }
  if (error) {
    return <PageErrorState message={error} onRetry={refetch} />;
  }
  if (!data || daysWithOverrides.length === 0) {
    return (
      <div className="space-y-6">
        {ToastOverlay}
        <Header />
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center text-zinc-400">
          {t('admin.games.reschedule.empty')}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {ToastOverlay}
      <Header />

      <div className="space-y-8">
        {daysWithOverrides.map((day) => (
          <section key={day.date} className="space-y-4">
            <div className="flex items-center gap-3 px-1">
              <Calendar className="w-4 h-4 text-yellow-400" aria-hidden="true" />
              <h3 className="text-lg font-black text-white uppercase tracking-tighter italic">
                {formatDay(day.date, locale)}
              </h3>
            </div>

            <ul className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
              {day.games.map((game) => (
                <li key={game.id}>
                  <AdminGameCard
                    game={game}
                    locale={locale}
                    onDragStart={() => setDragGameId(game.id)}
                    onDragEnd={() => setDragGameId(null)}
                    onDropTarget={(gameId) =>
                      game.field?.id !== undefined &&
                      handleDropOnSlot(gameId, game.field.id, game.startTime)
                    }
                    dragActive={dragGameId === game.id}
                    onOpenModal={() =>
                      setModalState({
                        game,
                        startTime: toInputDateTime(game.startTime),
                        fieldId: game.field?.id ?? null,
                      })
                    }
                    onNotesBlur={(next) =>
                      handleNotesBlur(game.id, next, game.notes)
                    }
                    notesSaving={savingNotesFor === game.id}
                  />
                </li>
              ))}
            </ul>
          </section>
        ))}
      </div>

      {modalState && (
        <RescheduleModal
          state={modalState}
          fieldOptions={fieldOptions}
          onChange={setModalState}
          onClose={() => setModalState(null)}
          onSubmit={handleModalSubmit}
        />
      )}
    </div>
  );

  function Header() {
    return (
      <div>
        <h2 className="text-3xl md:text-5xl font-black text-white tracking-tighter italic uppercase mb-2">
          {t('admin.games.reschedule.title')}
        </h2>
        <p className="text-sm text-zinc-400">
          {t('admin.games.reschedule.subtitle')}
        </p>
      </div>
    );
  }
}

interface AdminGameCardProps {
  game: PublicScheduleGame;
  locale: string;
  onDragStart: () => void;
  onDragEnd: () => void;
  onDropTarget: (gameId: number) => void;
  dragActive: boolean;
  onOpenModal: () => void;
  onNotesBlur: (value: string) => void;
  notesSaving: boolean;
}

function AdminGameCard({
  game,
  locale,
  onDragStart,
  onDragEnd,
  onDropTarget,
  dragActive,
  onOpenModal,
  onNotesBlur,
  notesSaving,
}: AdminGameCardProps) {
  const { t } = useLanguage();
  const [localNotes, setLocalNotes] = useState<string>(game.notes ?? '');

  // Keep the textarea in sync if an external PATCH (drag-drop etc.) mutates
  // notes via the overrides map.
  React.useEffect(() => {
    setLocalNotes(game.notes ?? '');
  }, [game.notes]);

  const handleDragStart = (e: React.DragEvent<HTMLDivElement>) => {
    e.dataTransfer.effectAllowed = 'move';
    e.dataTransfer.setData('text/plain', String(game.id));
    onDragStart();
  };

  const handleDragOver = (e: React.DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    e.dataTransfer.dropEffect = 'move';
  };

  const handleDrop = (e: React.DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    const sourceId = Number(e.dataTransfer.getData('text/plain'));
    if (!Number.isNaN(sourceId) && sourceId !== game.id) {
      onDropTarget(sourceId);
    }
    onDragEnd();
  };

  return (
    <div
      draggable
      onDragStart={handleDragStart}
      onDragEnd={onDragEnd}
      onDragOver={handleDragOver}
      onDrop={handleDrop}
      data-testid={`admin-game-card-${game.id}`}
      className={`bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 space-y-3 transition-all ${
        dragActive ? 'ring-2 ring-yellow-500/40 opacity-60' : ''
      }`}
    >
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-2 text-xs text-zinc-400">
          <GripVertical
            className="w-3.5 h-3.5 text-zinc-500 cursor-grab"
            aria-hidden="true"
          />
          <Clock className="w-3.5 h-3.5 text-zinc-500" aria-hidden="true" />
          <span className="font-mono font-semibold text-zinc-200">
            {formatTime(game.startTime, locale)}
          </span>
          {game.roundLabel && (
            <span className="text-[10px] uppercase tracking-widest text-zinc-500">
              {game.roundLabel}
            </span>
          )}
          {game.gameNumber !== undefined && game.gameNumber !== null && (
            <span className="text-[10px] uppercase tracking-widest text-zinc-500">
              {t('schedule.game_number')}
              {game.gameNumber}
            </span>
          )}
        </div>
        <button
          type="button"
          onClick={onOpenModal}
          className="text-[10px] font-bold uppercase tracking-widest px-2 py-1 rounded-md border border-zinc-700/60 text-zinc-300 hover:text-yellow-300 hover:border-yellow-500/40 transition-colors"
        >
          {t('admin.games.reschedule.open_modal')}
        </button>
      </div>

      <div className="flex items-center justify-between gap-3">
        <span className="text-sm font-bold text-white truncate">
          {game.homeTeam?.name ?? '—'}
        </span>
        <span className="text-[10px] font-black text-zinc-600 uppercase tracking-widest">
          {t('schedule.vs')}
        </span>
        <span className="text-sm font-bold text-white truncate text-right">
          {game.awayTeam?.name ?? '—'}
        </span>
      </div>

      <div className="text-[11px] text-zinc-500">
        {game.field?.name ?? t('schedule.tbd_field')}
      </div>

      <label className="block">
        <span className="sr-only">{t('admin.games.reschedule.notes_placeholder')}</span>
        <textarea
          value={localNotes}
          onChange={(e) => setLocalNotes(e.target.value)}
          onBlur={() => onNotesBlur(localNotes)}
          placeholder={t('admin.games.reschedule.notes_placeholder')}
          rows={2}
          disabled={notesSaving}
          className="w-full bg-zinc-950/40 border border-zinc-800/60 rounded-xl p-2 text-xs text-zinc-200 focus:border-yellow-500/40 focus:outline-none resize-none disabled:opacity-60"
        />
      </label>

      <p className="text-[10px] text-zinc-600 uppercase tracking-widest">
        {t('admin.games.reschedule.drag_hint')}
      </p>
    </div>
  );
}

interface RescheduleModalProps {
  state: RescheduleModalState;
  fieldOptions: FieldOption[];
  onChange: (next: RescheduleModalState) => void;
  onClose: () => void;
  onSubmit: (state: RescheduleModalState) => void;
}

function RescheduleModal({
  state,
  fieldOptions,
  onChange,
  onClose,
  onSubmit,
}: RescheduleModalProps) {
  const { t } = useLanguage();
  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="reschedule-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm"
    >
      <form
        onSubmit={(e) => {
          e.preventDefault();
          onSubmit(state);
        }}
        className="w-full max-w-md bg-zinc-900 border border-zinc-800 rounded-2xl p-5 space-y-4"
      >
        <h3
          id="reschedule-modal-title"
          className="text-lg font-black text-white uppercase tracking-tight italic"
        >
          {t('admin.games.reschedule.modal_title')}
        </h3>

        <label className="block space-y-1">
          <span className="text-[10px] font-bold uppercase tracking-widest text-zinc-400">
            {t('admin.games.reschedule.start_time_label')}
          </span>
          <input
            type="datetime-local"
            value={state.startTime}
            onChange={(e) =>
              onChange({ ...state, startTime: e.target.value })
            }
            className="w-full bg-zinc-950 border border-zinc-800 rounded-xl p-3 text-sm text-white focus:border-yellow-500 focus:outline-none"
            required
          />
        </label>

        <label className="block space-y-1">
          <span className="text-[10px] font-bold uppercase tracking-widest text-zinc-400">
            {t('admin.games.reschedule.field_label')}
          </span>
          <select
            value={state.fieldId ?? ''}
            onChange={(e) =>
              onChange({
                ...state,
                fieldId: e.target.value ? Number(e.target.value) : null,
              })
            }
            className="w-full bg-zinc-950 border border-zinc-800 rounded-xl p-3 text-sm text-white focus:border-yellow-500 focus:outline-none"
            required
          >
            <option value="">—</option>
            {fieldOptions.map((f) => (
              <option key={f.id} value={f.id}>
                {f.name}
              </option>
            ))}
          </select>
        </label>

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 text-xs font-bold uppercase tracking-widest text-zinc-400 hover:text-zinc-200 rounded-xl"
          >
            {t('admin.games.reschedule.cancel')}
          </button>
          <button
            type="submit"
            className="px-4 py-2 text-xs font-bold uppercase tracking-widest bg-yellow-500 text-black rounded-xl hover:bg-yellow-400"
          >
            {t('admin.games.reschedule.save')}
          </button>
        </div>
      </form>
    </div>
  );
}
