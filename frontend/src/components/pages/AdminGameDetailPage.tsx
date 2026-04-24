import React from 'react';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import { useAsyncData } from '../../hooks/useAsyncData';
import { PageErrorState, PageListSkeleton } from '../shared/PageStateBanner';
import type { AdminGameDetail } from '../../lib/api/game';
import {
  GameDetailHeader,
  GameDetailMetadata,
  StatusTimelineCard,
} from './GameDetailPage';

interface AdminGameDetailPageProps {
  gameId: number;
}

/**
 * Admin-only game detail page (A.7 / #729). Mirrors the public layout with
 * the addition of:
 *   • status timeline that shows the acting user's id fallback
 *   • admin notes card
 *   • stub admin controls (override, reschedule, delete)
 *
 * TODO(A.7-followup): wire the admin controls to the existing override /
 * reschedule / delete endpoints and the follow-up flows (countdown timer,
 * roster tabs, share buttons, play-by-play).
 */
export default function AdminGameDetailPage({ gameId }: AdminGameDetailPageProps) {
  const { t, language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';

  const { data, loading, error, refetch } = useAsyncData<AdminGameDetail>(
    () => api.adminGames.getDetail(gameId),
    [gameId],
  );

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

  if (!data) {
    return (
      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center text-zinc-400">
        {t('game.detail.not_found')}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <GameDetailHeader data={data} locale={locale} />
      <GameDetailMetadata data={data} locale={locale} />

      {data.notes && (
        <section
          aria-labelledby="admin-notes-heading"
          className="bg-amber-500/5 backdrop-blur-sm border border-amber-500/20 rounded-2xl p-5 space-y-2"
        >
          <h2
            id="admin-notes-heading"
            className="text-sm font-black text-amber-200 uppercase tracking-widest"
          >
            {t('game.detail.admin_notes')}
          </h2>
          <p className="text-sm text-amber-100 whitespace-pre-wrap">{data.notes}</p>
        </section>
      )}

      {data.isForfeit && (
        <div
          role="status"
          className="bg-red-500/10 border border-red-500/20 rounded-2xl p-4 text-sm text-red-200 font-semibold uppercase tracking-widest"
        >
          {t('game.detail.forfeit')}
        </div>
      )}

      <StatusTimelineCard
        entries={data.statusHistory ?? []}
        locale={locale}
        variant="admin"
      />

      <AdminControls />
    </div>
  );
}

/**
 * Placeholder admin control row. All buttons are {@code disabled} pending
 * A.7-followup wiring — the override endpoint exists (POST
 * /api/admin/games/{id}/score) and reschedule/delete ride on the existing
 * admin games CRUD, but the drawer/modal UX for invoking them belongs to a
 * separate slice.
 */
function AdminControls() {
  const { t } = useLanguage();
  const label = t('game.detail.admin_coming_soon');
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
          aria-label={`${t('game.detail.admin_override_score')} — ${label}`}
          title={label}
        >
          {t('game.detail.admin_override_score')}
        </button>
        {/* TODO(A.7-followup): wire to reschedule flow */}
        <button
          type="button"
          disabled
          className="px-4 py-3 rounded-xl bg-zinc-800/50 border border-zinc-700/40 text-zinc-400 text-sm font-bold uppercase tracking-widest cursor-not-allowed"
          aria-label={`${t('game.detail.admin_reschedule')} — ${label}`}
          title={label}
        >
          {t('game.detail.admin_reschedule')}
        </button>
        {/* TODO(A.7-followup): wire to delete confirmation */}
        <button
          type="button"
          disabled
          className="px-4 py-3 rounded-xl bg-zinc-800/50 border border-zinc-700/40 text-zinc-400 text-sm font-bold uppercase tracking-widest cursor-not-allowed"
          aria-label={`${t('game.detail.admin_delete')} — ${label}`}
          title={label}
        >
          {t('game.detail.admin_delete')}
        </button>
      </div>
    </section>
  );
}
