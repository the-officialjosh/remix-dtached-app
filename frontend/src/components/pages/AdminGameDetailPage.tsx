import React, { useEffect, useState } from 'react';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import { useAsyncData } from '../../hooks/useAsyncData';
import { useToast } from '../../hooks/useToast';
import { PageErrorState, PageListSkeleton } from '../shared/PageStateBanner';
import type { AdminGameDetail } from '../../lib/api/game';
import type { ApiError } from '../../lib/api/client';
import {
  GameDetailHeader,
  GameDetailMetadata,
  StatusTimelineCard,
} from './GameDetailPage';

interface AdminGameDetailPageProps {
  gameId: number;
}

/**
 * Admin-only game detail page. Adds admin-only surfaces on top of the public
 * layout:
 *   • status timeline with acting-user fallback
 *   • inline notes editor (autosaves on blur) — A.9 / #731
 *   • "Reschedule" modal that PATCHes {@code startTime} + {@code fieldId} —
 *     A.9 / #731
 *
 * The override-score drawer is still a TODO (A.7-followup).
 */
export default function AdminGameDetailPage({ gameId }: AdminGameDetailPageProps) {
  const { t, language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';

  const { data, loading, error, refetch } = useAsyncData<AdminGameDetail>(
    api.adminGames.getDetail,
    gameId,
  );

  // Local patched view of the game so notes/schedule edits surface immediately
  // without a full refetch. Initialised from the fetched payload.
  const [patched, setPatched] = useState<AdminGameDetail | null>(null);
  useEffect(() => {
    if (data) setPatched(data);
  }, [data]);

  if (loading && !data) {
    return (
      <div className="space-y-6" aria-busy="true" aria-live="polite">
        <p className="sr-only">{t('game.detail.loading')}</p>
        <PageListSkeleton rows={4} />
      </div>
    );
  }

  if (error) {
    return <PageErrorState message={error} onRetry={refetch} />;
  }

  const view = patched?.id === gameId ? patched : data;
  if (!view) {
    return (
      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center text-zinc-400">
        {t('game.detail.not_found')}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <GameDetailHeader data={view} locale={locale} />
      <GameDetailMetadata data={view} locale={locale} />

      <AdminNotesCard
        gameId={gameId}
        initialNotes={view.notes ?? ''}
        onPatched={(next) =>
          setPatched((prev) => (prev ? { ...prev, notes: next.notes } : prev))
        }
      />

      {view.isForfeit && (
        <div
          role="status"
          className="bg-red-500/10 border border-red-500/20 rounded-2xl p-4 text-sm text-red-200 font-semibold uppercase tracking-widest"
        >
          {t('game.detail.forfeit')}
        </div>
      )}

      <StatusTimelineCard
        entries={view.statusHistory ?? []}
        locale={locale}
        variant="admin"
      />

      <AdminControls
        game={view}
        onPatched={(next) =>
          setPatched((prev) =>
            prev ? { ...prev, ...next } : prev,
          )
        }
      />
    </div>
  );
}

/* ──────────────────────────────────────────────────────────────────────── */
/* Admin notes — inline textarea that PATCHes on blur (A.9 / #731).         */
/* ──────────────────────────────────────────────────────────────────────── */

interface AdminNotesCardProps {
  gameId: number;
  initialNotes: string;
  onPatched: (next: { notes: string }) => void;
}

function AdminNotesCard({ gameId, initialNotes, onPatched }: AdminNotesCardProps) {
  const { t } = useLanguage();
  const { showToast, ToastOverlay } = useToast();
  const [value, setValue] = useState(initialNotes);
  const [saving, setSaving] = useState(false);

  // Re-sync when the parent refetches / upstream notes change.
  useEffect(() => {
    setValue(initialNotes);
  }, [initialNotes]);

  const handleBlur = async () => {
    if (value === initialNotes) return;
    setSaving(true);
    try {
      await api.adminGames.patch(gameId, { notes: value });
      onPatched({ notes: value });
      showToast(t('admin.games.reschedule.notes_saved'));
    } catch (err) {
      const apiErr = err as ApiError;
      showToast(
        apiErr.message || t('admin.games.reschedule.save_failed'),
        'error',
      );
      setValue(initialNotes);
    } finally {
      setSaving(false);
    }
  };

  return (
    <section
      aria-labelledby="admin-notes-heading"
      className="bg-amber-500/5 backdrop-blur-sm border border-amber-500/20 rounded-2xl p-5 space-y-3"
    >
      {ToastOverlay}
      <h2
        id="admin-notes-heading"
        className="text-sm font-black text-amber-200 uppercase tracking-widest"
      >
        {t('game.detail.admin_notes')}
      </h2>
      <label className="block">
        <span className="sr-only">{t('admin.games.reschedule.notes_placeholder')}</span>
        <textarea
          value={value}
          onChange={(e) => setValue(e.target.value)}
          onBlur={handleBlur}
          placeholder={t('admin.games.reschedule.notes_placeholder')}
          rows={3}
          disabled={saving}
          className="w-full bg-zinc-950/40 border border-amber-500/20 rounded-xl p-3 text-sm text-amber-100 focus:border-amber-400/60 focus:outline-none resize-none disabled:opacity-60"
          data-testid="admin-game-notes"
        />
      </label>
    </section>
  );
}

/* ──────────────────────────────────────────────────────────────────────── */
/* Admin controls row — Reschedule opens a modal, Override + Delete are     */
/* still stubs (A.7-followup).                                              */
/* ──────────────────────────────────────────────────────────────────────── */

interface AdminControlsProps {
  game: AdminGameDetail;
  onPatched: (next: Partial<AdminGameDetail>) => void;
}

function AdminControls({ game, onPatched }: AdminControlsProps) {
  const { t } = useLanguage();
  const [rescheduleOpen, setRescheduleOpen] = useState(false);
  const comingSoon = t('game.detail.admin_coming_soon');

  return (
    <section
      aria-labelledby="admin-controls-heading"
      className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 space-y-4"
    >
      <h2
        id="admin-controls-heading"
        className="text-sm font-black text-white uppercase tracking-widest"
      >
        {t('game.detail.admin_controls')}
      </h2>
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        {/* TODO(A.7-followup): wire to override-score drawer */}
        <button
          type="button"
          disabled
          className="px-4 py-3 rounded-xl bg-zinc-800/50 border border-zinc-700/40 text-zinc-400 text-sm font-bold uppercase tracking-widest cursor-not-allowed"
          aria-label={`${t('game.detail.admin_override_score')} — ${comingSoon}`}
          title={comingSoon}
        >
          {t('game.detail.admin_override_score')}
        </button>
        <button
          type="button"
          onClick={() => setRescheduleOpen(true)}
          className="px-4 py-3 rounded-xl bg-yellow-500/10 border border-yellow-500/30 text-yellow-300 text-sm font-bold uppercase tracking-widest hover:bg-yellow-500/15 transition-colors"
          data-testid="admin-game-reschedule-btn"
        >
          {t('game.detail.admin_reschedule')}
        </button>
        {/* TODO(A.7-followup): wire to delete confirmation */}
        <button
          type="button"
          disabled
          className="px-4 py-3 rounded-xl bg-zinc-800/50 border border-zinc-700/40 text-zinc-400 text-sm font-bold uppercase tracking-widest cursor-not-allowed"
          aria-label={`${t('game.detail.admin_delete')} — ${comingSoon}`}
          title={comingSoon}
        >
          {t('game.detail.admin_delete')}
        </button>
      </div>

      {rescheduleOpen && (
        <RescheduleModal
          game={game}
          onClose={() => setRescheduleOpen(false)}
          onPatched={(next) => {
            onPatched(next);
            setRescheduleOpen(false);
          }}
        />
      )}
    </section>
  );
}

/* ──────────────────────────────────────────────────────────────────────── */
/* Reschedule modal — minimal datetime + field inputs, PATCH on submit.     */
/* ──────────────────────────────────────────────────────────────────────── */

interface RescheduleModalProps {
  game: AdminGameDetail;
  onClose: () => void;
  onPatched: (next: Partial<AdminGameDetail>) => void;
}

/**
 * Trim an ISO-ish string to the {@code datetime-local} input value shape
 * ({@code YYYY-MM-DDTHH:MM}).
 */
function toInputDateTime(iso: string | undefined): string {
  if (!iso) return '';
  return iso.length >= 16 ? iso.slice(0, 16) : iso;
}

function RescheduleModal({ game, onClose, onPatched }: RescheduleModalProps) {
  const { t } = useLanguage();
  const { showToast, ToastOverlay } = useToast();
  const [startTime, setStartTime] = useState<string>(toInputDateTime(game.startTime));
  // Free-form field label — the detail payload only carries the display name,
  // not the id. We keep it as a text input so admins can retype the name if
  // they just want to relabel; the PATCH endpoint only rebinds the foreign
  // key when a {@code fieldId} is supplied, which this modal does not know.
  // The drag-to-reschedule page (AdminGameSchedulePage) is where
  // field-id-aware moves happen; this modal is the quick time-only fallback
  // from the detail view.
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const body = {
        startTime: startTime.length === 16 ? `${startTime}:00` : startTime,
      };
      await api.adminGames.patch(game.id, body);
      onPatched({ startTime: body.startTime });
      showToast(t('admin.games.reschedule.saved'));
    } catch (err) {
      const apiErr = err as ApiError;
      const msg =
        apiErr.status === 409
          ? t('admin.games.reschedule.conflict')
          : apiErr.message || t('admin.games.reschedule.save_failed');
      showToast(msg, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="reschedule-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm"
    >
      {ToastOverlay}
      <form
        onSubmit={handleSubmit}
        className="w-full max-w-md bg-zinc-900 border border-zinc-800 rounded-2xl p-5 space-y-4"
        data-testid="admin-game-reschedule-modal"
      >
        <h3
          id="reschedule-modal-title"
          className="text-lg font-black text-white uppercase tracking-tight italic"
        >
          {t('admin.games.reschedule.modal_title')}
        </h3>

        <label className="block space-y-1">
          <span className="text-3xs font-bold uppercase tracking-widest text-zinc-400">
            {t('admin.games.reschedule.start_time_label')}
          </span>
          <input
            type="datetime-local"
            value={startTime}
            onChange={(e) => setStartTime(e.target.value)}
            className="w-full bg-zinc-950 border border-zinc-800 rounded-xl p-3 text-sm text-white focus:border-yellow-500 focus:outline-none"
            required
          />
        </label>

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 text-xs font-bold uppercase tracking-widest text-zinc-400 hover:text-zinc-200 rounded-xl"
            disabled={submitting}
          >
            {t('admin.games.reschedule.cancel')}
          </button>
          <button
            type="submit"
            className="px-4 py-2 text-xs font-bold uppercase tracking-widest bg-yellow-500 text-black rounded-xl hover:bg-yellow-400 disabled:opacity-60"
            disabled={submitting}
          >
            {t('admin.games.reschedule.save')}
          </button>
        </div>
      </form>
    </div>
  );
}
