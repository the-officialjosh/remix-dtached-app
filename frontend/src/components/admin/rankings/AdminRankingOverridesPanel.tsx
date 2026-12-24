import { isPresent } from '../../../lib/utils';
import { useCallback, useEffect, useState } from 'react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { LoadingSpinner } from '../../shared/LoadingSpinner';

/**
 * Admin panel for issuing and revoking manual rank overrides. Plan F.6 (#767).
 *
 * Lives inside an event-scoped admin view — the caller passes the event id
 * as {@code scopeRef}. Overrides beat the algorithmic rank at read time
 * without mutating the underlying snapshot.
 */

interface RankingOverrideDTO {
  id: number;
  scopeType: 'EVENT' | 'SEASON' | 'DIVISION' | 'SPORT_FORMAT' | 'SPORT_FORMAT_DIVISION';
  scopeRef: string;
  season: number | null;
  subjectType: 'TEAM' | 'PLAYER';
  subjectId: number;
  overrideRank: number;
  reason: string;
  createdBy: number;
  createdAt: string;
}

interface Props {
  scopeRef: string;
  scopeType?: RankingOverrideDTO['scopeType'];
  season?: number | null;
}

export default function AdminRankingOverridesPanel({
  scopeRef,
  scopeType = 'EVENT',
  season = null,
}: Props) {
  const { t } = useLanguage();
  const [overrides, setOverrides] = useState<RankingOverrideDTO[] | null>(null);
  const [loading, setLoading] = useState(false);
  const [subjectType, setSubjectType] = useState<'TEAM' | 'PLAYER'>('TEAM');
  const [subjectId, setSubjectId] = useState('');
  const [overrideRank, setOverrideRank] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = (await api.admin.listRankingOverrides({
        scopeType,
        scopeRef,
        ...(isPresent(season) ? { season } : {}),
      })) as RankingOverrideDTO[];
      setOverrides(res);
    } catch {
      setOverrides([]);
    } finally {
      setLoading(false);
    }
  }, [scopeType, scopeRef, season]);

  useEffect(() => {
    load();
  }, [load]);

  const submit = async () => {
    setError(null);
    const sid = Number(subjectId);
    const rank = Number(overrideRank);
    if (!sid || !rank || rank < 1 || !reason.trim()) {
      setError(t('admin.rankings.override.error.incomplete'));
      return;
    }
    setSubmitting(true);
    try {
      await api.admin.createRankingOverride({
        scopeType,
        scopeRef,
        ...(isPresent(season) ? { season } : {}),
        subjectType,
        subjectId: sid,
        overrideRank: rank,
        reason: reason.trim(),
      });
      setSubjectId('');
      setOverrideRank('');
      setReason('');
      await load();
    } catch (e) {
      setError((e as Error)?.message ?? t('admin.rankings.override.error.generic'));
    } finally {
      setSubmitting(false);
    }
  };

  const remove = async (id: number) => {
    if (!confirm(t('admin.rankings.override.confirm.remove'))) return;
    await api.admin.deleteRankingOverride(id);
    await load();
  };

  return (
    <div className="space-y-4 bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 lg:p-6">
      <h3 className="font-black uppercase italic tracking-tighter text-xl text-white">
        {t('admin.rankings.override.title')}
      </h3>

      <div className="grid grid-cols-1 lg:grid-cols-5 gap-2">
        <select
          value={subjectType}
          onChange={(e) => setSubjectType(e.target.value as 'TEAM' | 'PLAYER')}
          className="bg-zinc-950/60 border border-zinc-800 rounded px-2 py-2 text-sm text-zinc-200"
          aria-label={t('admin.rankings.override.subject_type')}
        >
          <option value="TEAM">{t('admin.rankings.override.subject.team')}</option>
          <option value="PLAYER">{t('admin.rankings.override.subject.player')}</option>
        </select>
        <input
          type="number"
          inputMode="numeric"
          placeholder={t('admin.rankings.override.subject_id')}
          value={subjectId}
          onChange={(e) => setSubjectId(e.target.value)}
          className="bg-zinc-950/60 border border-zinc-800 rounded px-2 py-2 text-sm text-zinc-200"
        />
        <input
          type="number"
          inputMode="numeric"
          min={1}
          placeholder={t('admin.rankings.override.new_rank')}
          value={overrideRank}
          onChange={(e) => setOverrideRank(e.target.value)}
          className="bg-zinc-950/60 border border-zinc-800 rounded px-2 py-2 text-sm text-zinc-200"
        />
        <input
          type="text"
          placeholder={t('admin.rankings.override.reason')}
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          className="lg:col-span-2 bg-zinc-950/60 border border-zinc-800 rounded px-2 py-2 text-sm text-zinc-200"
        />
      </div>
      <div className="flex items-center justify-between">
        {error ? (
          <span className="text-rose-400 text-xs">{error}</span>
        ) : (
          <span className="text-zinc-500 text-xs">
            {t('admin.rankings.override.hint')}
          </span>
        )}
        <button
          type="button"
          onClick={submit}
          disabled={submitting}
          className="px-4 py-2 rounded-full text-sm font-bold uppercase tracking-wider bg-yellow-500 text-on-accent disabled:opacity-50"
        >
          {t('admin.rankings.override.submit')}
        </button>
      </div>

      <div className="border-t border-zinc-800 pt-3">
        {loading || !overrides ? (
          <div className="py-6 flex justify-center">
            <LoadingSpinner />
          </div>
        ) : overrides.length === 0 ? (
          <div className="py-6 text-center text-sm text-zinc-500">
            {t('admin.rankings.override.empty')}
          </div>
        ) : (
          <table className="w-full text-sm text-zinc-200">
            <thead className="text-zinc-500 uppercase text-xs">
              <tr>
                <th className="text-left py-1">
                  {t('admin.rankings.override.col.subject')}
                </th>
                <th>{t('admin.rankings.override.col.rank')}</th>
                <th className="text-left">
                  {t('admin.rankings.override.col.reason')}
                </th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {overrides.map((o) => (
                <tr key={o.id} className="border-t border-zinc-800">
                  <td className="py-2">
                    {o.subjectType} #{o.subjectId}
                  </td>
                  <td className="text-center font-bold">#{o.overrideRank}</td>
                  <td className="py-2 text-zinc-400">{o.reason}</td>
                  <td className="text-right">
                    <button
                      type="button"
                      onClick={() => remove(o.id)}
                      className="text-rose-400 hover:text-rose-300 text-xs font-bold uppercase"
                    >
                      {t('admin.rankings.override.remove')}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
