import { useEffect, useMemo, useState, useCallback } from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import {
  adminProfileReviewApi,
  type ProfileReviewItem,
  type ProfileReviewStatus,
} from '../../../lib/api/profileReview';

/**
 * Admin moderation queue for scouting profiles (issue #790, F.10).
 *
 * <p>Status filter + table; clicking a row opens an inline detail panel with
 * approve / reject / request-changes actions. Reject and request-changes
 * require a non-empty reason — the action button is disabled until the
 * textarea is populated.
 */

type StatusFilter = ProfileReviewStatus | 'ALL';

const STATUSES: StatusFilter[] = [
  'PENDING',
  'APPROVED',
  'REJECTED',
  'CHANGES_REQUESTED',
  'ALL',
];

const STATUS_TONE: Record<ProfileReviewStatus, string> = {
  PENDING: 'bg-yellow-500/15 text-yellow-300 border-yellow-500/30',
  APPROVED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  REJECTED: 'bg-red-500/15 text-red-300 border-red-500/30',
  CHANGES_REQUESTED: 'bg-orange-500/15 text-orange-300 border-orange-500/30',
};

function statusLabelKey(status: StatusFilter): string {
  switch (status) {
    case 'PENDING':
      return 'admin.profile_review.filter.pending';
    case 'APPROVED':
      return 'admin.profile_review.filter.approved';
    case 'REJECTED':
      return 'admin.profile_review.filter.rejected';
    case 'CHANGES_REQUESTED':
      return 'admin.profile_review.filter.changes_requested';
    case 'ALL':
    default:
      return 'admin.profile_review.filter.all';
  }
}

export default function ProfileReviewQueue() {
  const { t } = useLanguage();
  const [status, setStatus] = useState<StatusFilter>('PENDING');
  const [items, setItems] = useState<ProfileReviewItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selected, setSelected] = useState<ProfileReviewItem | null>(null);
  const [reason, setReason] = useState('');
  const [actionMode, setActionMode] = useState<'reject' | 'request-changes' | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionBusy, setActionBusy] = useState(false);

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const page = await adminProfileReviewApi.list(status, 0, 50);
      setItems(page.content);
    } catch {
      setError(t('admin.profile_review.load_error'));
    } finally {
      setLoading(false);
    }
  }, [status, t]);

  useEffect(() => {
    void reload();
  }, [reload]);

  const reasonRequired = actionMode === 'reject' || actionMode === 'request-changes';
  const reasonValid = reason.trim().length > 0;

  const closeDetail = () => {
    setSelected(null);
    setReason('');
    setActionMode(null);
    setActionError(null);
  };

  const runAction = async (
    mode: 'approve' | 'reject' | 'request-changes',
  ): Promise<void> => {
    if (!selected) return;
    if (mode !== 'approve' && !reasonValid) {
      setActionError(t('admin.profile_review.reason.required'));
      return;
    }
    setActionBusy(true);
    setActionError(null);
    try {
      if (mode === 'approve') {
        await adminProfileReviewApi.approve(selected.playerId);
      } else if (mode === 'reject') {
        await adminProfileReviewApi.reject(selected.playerId, reason.trim());
      } else {
        await adminProfileReviewApi.requestChanges(selected.playerId, reason.trim());
      }
      closeDetail();
      await reload();
    } catch {
      setActionError(t('admin.profile_review.action_error'));
    } finally {
      setActionBusy(false);
    }
  };

  const formattedRows = useMemo(
    () =>
      items.map((item) => ({
        ...item,
        submittedAtLabel: new Date(item.submittedAt).toLocaleString(),
      })),
    [items],
  );

  return (
    <section className="space-y-4">
      <header className="space-y-1">
        <h2 className="font-black uppercase italic tracking-tighter text-2xl text-white">
          {t('admin.profile_review.title')}
        </h2>
        <p className="text-xs text-zinc-400">
          {t('admin.profile_review.subtitle')}
        </p>
      </header>

      <div className="flex flex-wrap gap-2" role="tablist">
        {STATUSES.map((s) => {
          const active = s === status;
          return (
            <button
              key={s}
              role="tab"
              aria-selected={active}
              onClick={() => setStatus(s)}
              className={`px-3 py-1.5 text-xs font-bold uppercase tracking-wider rounded-md border transition-colors ${
                active
                  ? 'bg-yellow-500 text-black border-yellow-500'
                  : 'bg-zinc-900/40 backdrop-blur-sm border-zinc-800/50 text-zinc-300 hover:text-white'
              }`}
            >
              {t(statusLabelKey(s))}
            </button>
          );
        })}
      </div>

      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg overflow-hidden">
        {loading && (
          <p className="p-6 text-sm text-zinc-400">{t('admin.profile_review.loading')}</p>
        )}
        {error && !loading && (
          <p className="p-6 text-sm text-red-300">{error}</p>
        )}
        {!loading && !error && formattedRows.length === 0 && (
          <p className="p-6 text-sm text-zinc-400 text-center">
            {t('admin.profile_review.empty')}
          </p>
        )}
        {!loading && !error && formattedRows.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-sm" aria-label={t('admin.profile_review.title')}>
              <thead>
                <tr className="text-left text-[10px] uppercase tracking-wider text-zinc-500 border-b border-zinc-800/50">
                  <th className="px-3 py-2">{t('admin.profile_review.col.player')}</th>
                  <th className="px-3 py-2">{t('admin.profile_review.col.position')}</th>
                  <th className="px-3 py-2">{t('admin.profile_review.col.school')}</th>
                  <th className="px-3 py-2">{t('admin.profile_review.col.submitted')}</th>
                  <th className="px-3 py-2">{t('admin.profile_review.col.status')}</th>
                </tr>
              </thead>
              <tbody>
                {formattedRows.map((row) => (
                  <tr
                    key={row.id}
                    onClick={() => {
                      setSelected(row);
                      setReason('');
                      setActionMode(null);
                      setActionError(null);
                    }}
                    className="border-b border-zinc-800/30 hover:bg-zinc-800/40 cursor-pointer"
                  >
                    <td className="px-3 py-3 text-white">{row.playerName}</td>
                    <td className="px-3 py-3 text-zinc-300">{row.position ?? '—'}</td>
                    <td className="px-3 py-3 text-zinc-300">{row.schoolClub ?? '—'}</td>
                    <td className="px-3 py-3 text-zinc-400">{row.submittedAtLabel}</td>
                    <td className="px-3 py-3">
                      <span
                        className={`px-2 py-0.5 text-[10px] font-bold uppercase border rounded-md ${STATUS_TONE[row.status]}`}
                      >
                        {t(statusLabelKey(row.status))}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selected && (
        <aside
          role="dialog"
          aria-label={t('admin.profile_review.detail.title')}
          className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg p-4 space-y-3"
        >
          <div className="flex items-start gap-3">
            {selected.photoUrl && (
              <img
                src={selected.photoUrl}
                alt=""
                className="w-12 h-12 rounded-full object-cover border border-zinc-700"
              />
            )}
            <div className="flex-1">
              <h3 className="font-black uppercase tracking-tight text-white text-lg">
                {selected.playerName}
              </h3>
              <p className="text-xs text-zinc-400">
                {selected.position ?? '—'} · {selected.teamName ?? selected.schoolClub ?? '—'}
              </p>
            </div>
            <button
              onClick={closeDetail}
              className="text-xs text-zinc-400 hover:text-white"
              aria-label={t('admin.profile_review.action.cancel')}
            >
              ×
            </button>
          </div>

          {selected.reason && (
            <p className="text-xs text-zinc-300">
              <span className="font-bold uppercase tracking-wider text-zinc-500 mr-1">
                {t('admin.profile_review.detail.reason')}:
              </span>
              {selected.reason}
            </p>
          )}

          {reasonRequired && (
            <label className="block space-y-1">
              <span className="text-[10px] uppercase tracking-wider font-bold text-zinc-500">
                {t('admin.profile_review.reason.label')}
              </span>
              <textarea
                value={reason}
                onChange={(e) => setReason(e.target.value.slice(0, 500))}
                placeholder={t('admin.profile_review.reason.placeholder')}
                rows={3}
                className="w-full bg-zinc-950 border border-zinc-800 rounded-md text-sm text-white p-2 focus:outline-none focus:border-yellow-500"
              />
            </label>
          )}

          {actionError && <p className="text-xs text-red-300">{actionError}</p>}

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              disabled={actionBusy}
              onClick={() => void runAction('approve')}
              className="px-3 py-1.5 text-xs font-bold uppercase tracking-wider rounded-md bg-emerald-500 text-on-accent hover:bg-emerald-400 disabled:opacity-50"
            >
              {t('admin.profile_review.action.approve')}
            </button>
            <button
              type="button"
              disabled={actionBusy || (actionMode === 'reject' && !reasonValid)}
              onClick={() => {
                if (actionMode !== 'reject') {
                  setActionMode('reject');
                  setActionError(null);
                  return;
                }
                void runAction('reject');
              }}
              className="px-3 py-1.5 text-xs font-bold uppercase tracking-wider rounded-md bg-red-500 text-white hover:bg-red-400 disabled:opacity-50"
            >
              {t('admin.profile_review.action.reject')}
            </button>
            <button
              type="button"
              disabled={actionBusy || (actionMode === 'request-changes' && !reasonValid)}
              onClick={() => {
                if (actionMode !== 'request-changes') {
                  setActionMode('request-changes');
                  setActionError(null);
                  return;
                }
                void runAction('request-changes');
              }}
              className="px-3 py-1.5 text-xs font-bold uppercase tracking-wider rounded-md bg-orange-500 text-on-accent hover:bg-orange-400 disabled:opacity-50"
            >
              {t('admin.profile_review.action.request_changes')}
            </button>
          </div>
        </aside>
      )}
    </section>
  );
}
