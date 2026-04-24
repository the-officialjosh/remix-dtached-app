import { Fragment, useCallback, useEffect, useState } from 'react';
import { api } from '../../lib/api';
import type { ApiError } from '../../lib/api/client';
import { useLanguage } from '../../lib/LanguageContext';
import { LoadingSpinner } from '../shared/LoadingSpinner';
import { OfflineBanner, PageErrorState } from '../shared/PageStateBanner';
import ShareButton from '../shared/ShareButton';
import PublicMediaGallery from './public/PublicMediaGallery';
import LiveScoreStrip from '../shared/LiveScoreStrip';
import { UnpublishedState } from '../shared/UnpublishedState';
import { NotFoundState } from '../shared/NotFoundState';

interface PublicGame {
  id: number;
  homeTeamName: string | null;
  awayTeamName: string | null;
  homeScore: number | null;
  awayScore: number | null;
  status: string | null;
  kickoffAt: string | null;
  fieldName: string | null;
}

interface PublicStanding {
  teamName: string | null;
  teamSlug: string | null;
  gp: number;
  wins: number;
  losses: number;
  ties: number;
  pts: number;
  pf: number;
  pa: number;
  pd: number;
}

interface PublicTeamSummary {
  id: number;
  slug: string;
  name: string;
  logoUrl: string | null;
  city: string | null;
}

interface PublicMedia {
  id: number;
  url: string;
  caption: string | null;
  mediaType: string | null;
}

interface RankingExplanationFactor {
  name: string;
  label: string | null;
  value: number;
  weight: number;
  contribution: number;
}

interface RankingExplanation {
  summary: string | null;
  factors: RankingExplanationFactor[];
}

interface TeamRankingEntry {
  entryId: number;
  rank: number;
  score: number;
  teamId: number;
  teamName: string | null;
  teamSlug: string | null;
  teamLogoUrl: string | null;
  city: string | null;
  provinceState: string | null;
  explanation: RankingExplanation | null;
}

interface PlayerRankingEntry {
  entryId: number;
  rank: number;
  score: number;
  playerId: number;
  firstName: string | null;
  lastName: string | null;
  scoutingSlug: string | null;
  position: string | null;
  jerseyNumber: number | null;
  photoUrl: string | null;
  teamId: number | null;
  teamName: string | null;
  teamSlug: string | null;
  explanation: RankingExplanation | null;
}

interface PublicEventResponse {
  id: number;
  slug: string;
  name: string;
  nameFr: string | null;
  description: string | null;
  location: string | null;
  city: string | null;
  provinceState: string | null;
  startDate: string | null;
  endDate: string | null;
  format: string | null;
  status: string | null;
  eventType: string | null;
  bannerUrl: string | null;
  schedule: PublicGame[];
  standings: PublicStanding[];
  teams: PublicTeamSummary[];
  media: PublicMedia[];
}

type Tab = 'schedule' | 'standings' | 'rankings' | 'teams' | 'media';

function EmptyBox({ message }: { message: string }) {
  return (
    <div className="py-10 text-center text-sm text-zinc-500">{message}</div>
  );
}

function FactorBreakdown({
  factors,
  labels,
}: {
  factors: RankingExplanationFactor[];
  labels: {
    factor: string;
    weight: string;
    value: string;
    contribution: string;
  };
}) {
  if (!factors || factors.length === 0) return null;
  return (
    <div className="rounded-lg bg-zinc-950/60 border border-zinc-800/60 p-3">
      <table className="w-full text-xs text-zinc-300">
        <thead className="text-zinc-500 uppercase">
          <tr>
            <th className="text-left py-1 pr-2">{labels.factor}</th>
            <th className="text-right px-2">{labels.weight}</th>
            <th className="text-right px-2">{labels.value}</th>
            <th className="text-right pl-2">{labels.contribution}</th>
          </tr>
        </thead>
        <tbody>
          {factors.map((f, i) => (
            <tr key={`${f.name}-${i}`} className="border-t border-zinc-800/60">
              <td className="py-1 pr-2">{f.label || f.name}</td>
              <td className="text-right px-2 font-mono text-zinc-400">
                {Number(f.weight).toFixed(2)}
              </td>
              <td className="text-right px-2 font-mono text-zinc-400">
                {Number(f.value).toFixed(2)}
              </td>
              <td className="text-right pl-2 font-mono text-yellow-400">
                {Number(f.contribution).toFixed(2)}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

type ErrorKind = 'unpublished' | 'not_found' | 'generic';

export default function PublicEventPage({ slug }: { slug: string }) {
  const { t } = useLanguage();
  const [data, setData] = useState<PublicEventResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [errorKind, setErrorKind] = useState<ErrorKind | null>(null);
  const [loading, setLoading] = useState(true);
  const [tab, setTab] = useState<Tab>('schedule');
  const [rankings, setRankings] = useState<TeamRankingEntry[] | null>(null);
  const [rankingsLoading, setRankingsLoading] = useState(false);
  const [playerRankings, setPlayerRankings] = useState<PlayerRankingEntry[] | null>(null);
  const [playerRankingsLoading, setPlayerRankingsLoading] = useState(false);
  const [rankingsKind, setRankingsKind] = useState<'teams' | 'players'>('teams');
  const [playerFilterTeamId, setPlayerFilterTeamId] = useState<number | null>(null);
  const [playerFilterPosition, setPlayerFilterPosition] = useState<string>('');
  const [expandedEntries, setExpandedEntries] = useState<Set<number>>(new Set());

  const toggleExpanded = (entryId: number) => {
    setExpandedEntries((prev) => {
      const next = new Set(prev);
      if (next.has(entryId)) next.delete(entryId);
      else next.add(entryId);
      return next;
    });
  };

  const load = useCallback(() => {
    let cancelled = false;
    setLoading(true);
    (api.public.event(slug) as Promise<PublicEventResponse>)
      .then((res) => {
        if (!cancelled) {
          setData(res);
          setError(null);
          setErrorKind(null);
        }
      })
      .catch((e: ApiError) => {
        if (!cancelled) {
          if (e?.message === 'not_published') {
            setErrorKind('unpublished');
          } else if (e?.status === 404) {
            setErrorKind('not_found');
          } else {
            setErrorKind('generic');
            setError(e?.message || t('public.error.load_failed'));
          }
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [slug, t]);

  useEffect(() => {
    return load();
  }, [load]);

  useEffect(() => {
    if (tab !== 'rankings' || !data?.id) return;
    if (rankingsKind === 'teams' && rankings === null) {
      let cancelled = false;
      setRankingsLoading(true);
      (api.public.teamRankings({
        scopeType: 'EVENT',
        scopeRef: String(data.id),
      }) as Promise<TeamRankingEntry[]>)
        .then((res) => {
          if (!cancelled) setRankings(res);
        })
        .catch(() => {
          if (!cancelled) setRankings([]);
        })
        .finally(() => {
          if (!cancelled) setRankingsLoading(false);
        });
      return () => {
        cancelled = true;
      };
    }
    if (rankingsKind === 'players' && playerRankings === null) {
      let cancelled = false;
      setPlayerRankingsLoading(true);
      (api.public.playerRankings({
        scopeType: 'EVENT',
        scopeRef: String(data.id),
        ...(playerFilterTeamId ? { teamId: playerFilterTeamId } : {}),
        ...(playerFilterPosition ? { position: playerFilterPosition } : {}),
      }) as Promise<PlayerRankingEntry[]>)
        .then((res) => {
          if (!cancelled) setPlayerRankings(res);
        })
        .catch(() => {
          if (!cancelled) setPlayerRankings([]);
        })
        .finally(() => {
          if (!cancelled) setPlayerRankingsLoading(false);
        });
      return () => {
        cancelled = true;
      };
    }
  }, [
    tab,
    data?.id,
    rankings,
    playerRankings,
    rankingsKind,
    playerFilterTeamId,
    playerFilterPosition,
  ]);

  // Re-fetch players when filters change (clear cache first).
  useEffect(() => {
    setPlayerRankings(null);
  }, [playerFilterTeamId, playerFilterPosition]);

  if (loading) {
    return (
      <div className="py-32 flex justify-center">
        <LoadingSpinner size="xl" />
      </div>
    );
  }
  if (errorKind === 'unpublished') {
    return (
      <div className="max-w-6xl mx-auto px-4 py-8">
        <UnpublishedState />
      </div>
    );
  }
  if (errorKind === 'not_found') {
    return (
      <div className="max-w-6xl mx-auto px-4 py-8">
        <NotFoundState />
      </div>
    );
  }
  if (error || !data) {
    return (
      <div className="max-w-6xl mx-auto px-4 py-8 space-y-4">
        <OfflineBanner />
        <PageErrorState
          message={error ?? t('public.error.not_found')}
          onRetry={() => load()}
        />
      </div>
    );
  }

  return (
    <div className="max-w-6xl mx-auto px-4 py-8 space-y-6">
      <OfflineBanner />
      <header className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 lg:p-8">
        <div className="flex items-start justify-between gap-4">
          <h1 className="font-black uppercase italic tracking-tighter text-3xl lg:text-5xl text-white">
            {data.name}
          </h1>
          <ShareButton title={data.name} />
        </div>
        {data.location && (
          <p className="text-zinc-400 mt-2">
            {data.location}
            {data.city ? `, ${data.city}` : ''}
          </p>
        )}
        {(data.startDate || data.endDate) && (
          <p className="text-zinc-500 text-sm mt-1">
            {data.startDate} — {data.endDate}
          </p>
        )}
      </header>

      <nav className="flex gap-2 overflow-x-auto pb-0.5" role="tablist">
        {(['schedule', 'standings', 'rankings', 'teams', 'media'] as Tab[]).map((k) => (
          <button
            key={k}
            type="button"
            role="tab"
            aria-selected={tab === k}
            onClick={() => setTab(k)}
            className={`min-h-[44px] px-4 py-2 rounded-full text-sm font-bold uppercase tracking-wider transition shrink-0 ${
              tab === k
                ? 'bg-yellow-500 text-black'
                : 'bg-zinc-900/40 text-zinc-300 hover:bg-zinc-800/60'
            }`}
          >
            {t(`public.event.tab.${k}`)}
          </button>
        ))}
      </nav>

      <div className="mb-4">
        <LiveScoreStrip
          eventId={data.id}
          onSelectGame={(id) => {
            window.location.href = `/games/${id}`;
          }}
        />
      </div>

      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 lg:p-6">
        {tab === 'schedule' &&
          (data.schedule.length === 0 ? (
            <EmptyBox message={t('public.event.schedule.empty')} />
          ) : (
            <ul className="divide-y divide-zinc-800">
              {data.schedule.map((g) => (
                <li
                  key={g.id}
                  className="py-3 flex flex-wrap items-start justify-between gap-x-4 gap-y-1 text-zinc-200 min-h-[44px]"
                >
                  <span className="font-medium">
                    {g.homeTeamName ?? '—'} vs {g.awayTeamName ?? '—'}
                  </span>
                  <span className="text-zinc-400 text-sm shrink-0">
                    {g.status ?? ''} {g.kickoffAt ?? ''}
                  </span>
                </li>
              ))}
            </ul>
          ))}
        {tab === 'standings' &&
          (data.standings.length === 0 ? (
            <EmptyBox message={t('public.event.standings.empty')} />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm text-zinc-200">
                <thead className="text-zinc-500 uppercase text-xs">
                  <tr>
                    <th className="text-left py-2">
                      {t('public.event.standings.team')}
                    </th>
                    <th className="text-center px-2">GP</th>
                    <th className="text-center px-2">W</th>
                    <th className="text-center px-2">L</th>
                    <th className="text-center px-2">T</th>
                    <th className="text-center px-2">PTS</th>
                  </tr>
                </thead>
                <tbody>
                  {data.standings.map((s, i) => (
                    <tr key={i} className="border-t border-zinc-800">
                      <td className="py-2 text-left">{s.teamName ?? '—'}</td>
                      <td className="text-center px-2">{s.gp}</td>
                      <td className="text-center px-2">{s.wins}</td>
                      <td className="text-center px-2">{s.losses}</td>
                      <td className="text-center px-2">{s.ties}</td>
                      <td className="text-center px-2 font-bold">{s.pts}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ))}
        {tab === 'rankings' && (
          <div className="space-y-4">
            <div className="flex gap-2">
              {(['teams', 'players'] as const).map((k) => (
                <button
                  key={k}
                  type="button"
                  onClick={() => setRankingsKind(k)}
                  className={`px-3 py-1 rounded-full text-xs font-bold uppercase tracking-wider transition ${
                    rankingsKind === k
                      ? 'bg-yellow-500 text-black'
                      : 'bg-zinc-900/40 text-zinc-300 hover:bg-zinc-800/60'
                  }`}
                >
                  {t(`public.event.rankings.kind.${k}`)}
                </button>
              ))}
            </div>

            {rankingsKind === 'teams' &&
              (rankingsLoading ? (
                <div className="py-10 flex justify-center">
                  <LoadingSpinner />
                </div>
              ) : !rankings || rankings.length === 0 ? (
                <EmptyBox message={t('public.event.rankings.empty')} />
              ) : (
                <table className="w-full text-sm text-zinc-200">
                  <thead className="text-zinc-500 uppercase text-xs">
                    <tr>
                      <th className="text-left py-2">
                        {t('public.event.rankings.rank')}
                      </th>
                      <th className="text-left">
                        {t('public.event.standings.team')}
                      </th>
                      <th>{t('public.event.rankings.score')}</th>
                      <th className="text-left">
                        {t('public.event.rankings.why')}
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {rankings.map((r) => {
                      const hasFactors =
                        (r.explanation?.factors?.length ?? 0) > 0;
                      const isOpen = expandedEntries.has(r.entryId);
                      return (
                        <Fragment key={r.entryId}>
                          <tr className="border-t border-zinc-800">
                            <td className="py-2 font-bold">{r.rank}</td>
                            <td className="py-2">
                              {r.teamSlug ? (
                                <a
                                  href={`/teams/${r.teamSlug}`}
                                  className="hover:text-yellow-400"
                                >
                                  {r.teamName ?? '—'}
                                </a>
                              ) : (
                                (r.teamName ?? '—')
                              )}
                            </td>
                            <td className="text-center font-mono">
                              {Number(r.score).toFixed(2)}
                            </td>
                            <td className="py-2 text-zinc-400 text-xs">
                              <div className="flex items-center justify-between gap-2">
                                <span>{r.explanation?.summary ?? ''}</span>
                                {hasFactors && (
                                  <button
                                    type="button"
                                    onClick={() => toggleExpanded(r.entryId)}
                                    aria-expanded={isOpen}
                                    aria-label={
                                      isOpen
                                        ? t('public.event.rankings.collapse')
                                        : t('public.event.rankings.expand')
                                    }
                                    className="text-zinc-500 hover:text-yellow-400 px-1"
                                  >
                                    {isOpen ? '▾' : '▸'}
                                  </button>
                                )}
                              </div>
                            </td>
                          </tr>
                          {isOpen && hasFactors && (
                            <tr className="bg-zinc-950/30">
                              <td colSpan={4} className="py-2 px-2">
                                <FactorBreakdown
                                  factors={r.explanation!.factors}
                                  labels={{
                                    factor: t('public.event.rankings.factor'),
                                    weight: t('public.event.rankings.weight'),
                                    value: t('public.event.rankings.value'),
                                    contribution: t(
                                      'public.event.rankings.contribution',
                                    ),
                                  }}
                                />
                              </td>
                            </tr>
                          )}
                        </Fragment>
                      );
                    })}
                  </tbody>
                </table>
              ))}

            {rankingsKind === 'players' && (
              <div className="flex flex-wrap gap-2 items-center">
                <select
                  aria-label={t('public.event.rankings.filter.team')}
                  value={playerFilterTeamId ?? ''}
                  onChange={(e) =>
                    setPlayerFilterTeamId(
                      e.target.value ? Number(e.target.value) : null,
                    )
                  }
                  className="bg-zinc-900/60 border border-zinc-800 rounded px-2 py-1 text-sm text-zinc-200"
                >
                  <option value="">
                    {t('public.event.rankings.filter.team.any')}
                  </option>
                  {data.teams.map((tm) => (
                    <option key={tm.id} value={tm.id}>
                      {tm.name}
                    </option>
                  ))}
                </select>
                <input
                  type="text"
                  aria-label={t('public.event.rankings.filter.position')}
                  placeholder={t('public.event.rankings.filter.position')}
                  value={playerFilterPosition}
                  onChange={(e) => setPlayerFilterPosition(e.target.value)}
                  className="bg-zinc-900/60 border border-zinc-800 rounded px-2 py-1 text-sm text-zinc-200 w-28"
                />
              </div>
            )}

            {rankingsKind === 'players' &&
              (playerRankingsLoading ? (
                <div className="py-10 flex justify-center">
                  <LoadingSpinner />
                </div>
              ) : !playerRankings || playerRankings.length === 0 ? (
                <EmptyBox message={t('public.event.rankings.empty')} />
              ) : (
                <table className="w-full text-sm text-zinc-200">
                  <thead className="text-zinc-500 uppercase text-xs">
                    <tr>
                      <th className="text-left py-2">
                        {t('public.event.rankings.rank')}
                      </th>
                      <th className="text-left">
                        {t('public.event.rankings.player')}
                      </th>
                      <th className="text-left">
                        {t('public.event.standings.team')}
                      </th>
                      <th>{t('public.event.rankings.score')}</th>
                      <th className="text-left">
                        {t('public.event.rankings.why')}
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {playerRankings.map((p) => {
                      const fullName = [p.firstName, p.lastName]
                        .filter(Boolean)
                        .join(' ')
                        .trim();
                      const hasFactors =
                        (p.explanation?.factors?.length ?? 0) > 0;
                      const isOpen = expandedEntries.has(p.entryId);
                      return (
                        <Fragment key={p.entryId}>
                          <tr className="border-t border-zinc-800">
                            <td className="py-2 font-bold">{p.rank}</td>
                            <td className="py-2">
                              {p.scoutingSlug ? (
                                <a
                                  href={`/players/${p.scoutingSlug}`}
                                  className="hover:text-yellow-400"
                                >
                                  {fullName || '—'}
                                </a>
                              ) : (
                                fullName || '—'
                              )}
                              {p.position && (
                                <span className="ml-2 text-zinc-500 text-xs">
                                  {p.position}
                                </span>
                              )}
                            </td>
                            <td className="py-2 text-zinc-400">
                              {p.teamSlug ? (
                                <a
                                  href={`/teams/${p.teamSlug}`}
                                  className="hover:text-yellow-400"
                                >
                                  {p.teamName ?? '—'}
                                </a>
                              ) : (
                                (p.teamName ?? '—')
                              )}
                            </td>
                            <td className="text-center font-mono">
                              {Number(p.score).toFixed(0)}
                            </td>
                            <td className="py-2 text-zinc-400 text-xs">
                              <div className="flex items-center justify-between gap-2">
                                <span>{p.explanation?.summary ?? ''}</span>
                                {hasFactors && (
                                  <button
                                    type="button"
                                    onClick={() => toggleExpanded(p.entryId)}
                                    aria-expanded={isOpen}
                                    aria-label={
                                      isOpen
                                        ? t('public.event.rankings.collapse')
                                        : t('public.event.rankings.expand')
                                    }
                                    className="text-zinc-500 hover:text-yellow-400 px-1"
                                  >
                                    {isOpen ? '▾' : '▸'}
                                  </button>
                                )}
                              </div>
                            </td>
                          </tr>
                          {isOpen && hasFactors && (
                            <tr className="bg-zinc-950/30">
                              <td colSpan={5} className="py-2 px-2">
                                <FactorBreakdown
                                  factors={p.explanation!.factors}
                                  labels={{
                                    factor: t('public.event.rankings.factor'),
                                    weight: t('public.event.rankings.weight'),
                                    value: t('public.event.rankings.value'),
                                    contribution: t(
                                      'public.event.rankings.contribution',
                                    ),
                                  }}
                                />
                              </td>
                            </tr>
                          )}
                        </Fragment>
                      );
                    })}
                  </tbody>
                </table>
              ))}
          </div>
        )}
        {tab === 'teams' &&
          (data.teams.length === 0 ? (
            <EmptyBox message={t('public.event.teams.empty')} />
          ) : (
            <ul className="grid grid-cols-2 lg:grid-cols-4 gap-3">
              {data.teams.map((team) => (
                <li key={team.id}>
                  <a
                    href={`/teams/${team.slug}`}
                    className="block bg-zinc-900/40 border border-zinc-800/50 rounded-xl p-3 hover:border-yellow-500/50 transition"
                  >
                    <div className="font-bold text-white truncate">
                      {team.name}
                    </div>
                    {team.city && (
                      <div className="text-zinc-500 text-xs">{team.city}</div>
                    )}
                  </a>
                </li>
              ))}
            </ul>
          ))}
        {tab === 'media' && (
          <PublicMediaGallery entityType="event" slug={data.slug} />
        )}
      </section>
    </div>
  );
}
