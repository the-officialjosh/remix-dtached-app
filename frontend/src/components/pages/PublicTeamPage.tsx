import { isPresent } from '../../lib/utils';
import { useCallback, useEffect, useState } from 'react';
import { api } from '../../lib/api';
import type { ApiError } from '../../lib/api/client';
import { useLanguage } from '../../lib/LanguageContext';
import { LoadingSpinner } from '../shared/LoadingSpinner';
import { OfflineBanner, PageErrorState } from '../shared/PageStateBanner';
import ShareButton from '../shared/ShareButton';
import PublicMediaGallery from './public/PublicMediaGallery';
import { UnpublishedState } from '../shared/UnpublishedState';
import { NotFoundState } from '../shared/NotFoundState';
import { RosterDisplay } from '../shared/RosterDisplay';
import type { RosterEntry } from '../shared/RosterDisplay';

interface PublicRosterEntry {
  scoutingSlug: string | null;
  firstName: string | null;
  lastName: string | null;
  position: string | null;
  number: number | null;
  photoUrl: string | null;
  verified: boolean;
}

interface PublicTeamGame {
  id: number;
  opponentName: string | null;
  opponentSlug: string | null;
  status: string | null;
  kickoffAt: string | null;
  ownScore: number | null;
  opponentScore: number | null;
  location: string | null;
}

interface PublicTeamMedia {
  id: number;
  url: string;
  caption: string | null;
}

interface PublicTeamResponse {
  id: number;
  slug: string;
  name: string;
  city: string | null;
  provinceState: string | null;
  logoUrl: string | null;
  bannerUrl: string | null;
  primaryColor: string | null;
  secondaryColor: string | null;
  bio: string | null;
  gp: number;
  wins: number;
  losses: number;
  ties: number;
  pts: number;
  pf: number;
  pa: number;
  pd: number;
  roster: PublicRosterEntry[];
  upcomingGames: PublicTeamGame[];
  pastGames: PublicTeamGame[];
  media: PublicTeamMedia[];
}

type Tab = 'roster' | 'record' | 'upcoming' | 'past' | 'media';
type ErrorKind = 'unpublished' | 'not_found' | 'generic';

function EmptyBox({ message }: { message: string }) {
  return (
    <div className="py-10 text-center text-sm text-zinc-500">{message}</div>
  );
}

function GameRow({
  g,
  vsLabel,
  statusLabel,
}: {
  g: PublicTeamGame;
  vsLabel: string;
  statusLabel: string | null;
}) {
  return (
    <li className="py-3 flex items-center justify-between text-zinc-200">
      <span className="truncate">
        {vsLabel} {g.opponentName ?? '—'}
      </span>
      <span className="text-zinc-400 text-sm flex items-center gap-3">
        {isPresent(g.ownScore) && isPresent(g.opponentScore) && (
          <span className="font-bold text-white">
            {g.ownScore} – {g.opponentScore}
          </span>
        )}
        {statusLabel ? <span>{statusLabel}</span> : null}
        <span>{g.kickoffAt ?? ''}</span>
      </span>
    </li>
  );
}

const KNOWN_STATUS_KEYS = new Set([
  'scheduled',
  'live',
  'halftime',
  'final',
  'forfeit',
]);

export default function PublicTeamPage({ slug }: { slug: string }) {
  const { t } = useLanguage();
  const [data, setData] = useState<PublicTeamResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [errorKind, setErrorKind] = useState<ErrorKind | null>(null);
  const [loading, setLoading] = useState(true);
  const [tab, setTab] = useState<Tab>('roster');

  const load = useCallback(() => {
    let cancelled = false;
    setLoading(true);
    (api.public.team(slug) as Promise<PublicTeamResponse>)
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

  const locationLine = [data.city, data.provinceState].filter(Boolean).join(', ');
  const vsLabel = t('public.team.games.vs');

  return (
    <div className="max-w-6xl mx-auto px-4 py-8 space-y-6">
      <OfflineBanner />
      {data.bannerUrl && (
        <div className="rounded-2xl overflow-hidden border border-zinc-800/50">
          <img src={data.bannerUrl} alt="" className="w-full h-auto object-cover" />
        </div>
      )}
      <header className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 lg:p-8 flex flex-col lg:flex-row items-start lg:items-center gap-4 lg:gap-6">
        {data.logoUrl ? (
          <img
            src={data.logoUrl}
            alt=""
            className="w-20 h-20 lg:w-24 lg:h-24 rounded-xl object-cover border border-zinc-800"
          />
        ) : (
          <div className="w-20 h-20 lg:w-24 lg:h-24 rounded-xl bg-zinc-800" />
        )}
        <div className="min-w-0 flex-1">
          <div className="flex items-start justify-between gap-3">
            <h1 className="font-black uppercase italic tracking-tighter text-3xl lg:text-5xl text-white">
              {data.name}
            </h1>
            <ShareButton title={data.name} />
          </div>
          {locationLine && (
            <p className="text-zinc-400 mt-2">{locationLine}</p>
          )}
          {data.bio && (
            <p className="text-zinc-500 text-sm mt-2 max-w-2xl">{data.bio}</p>
          )}
        </div>
      </header>

      <nav className="flex gap-2 overflow-x-auto pb-0.5" role="tablist">
        {(['roster', 'record', 'upcoming', 'past', 'media'] as Tab[]).map(
          (k) => (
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
              {t(`public.team.tab.${k}`)}
            </button>
          ),
        )}
      </nav>

      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 lg:p-6">
        {tab === 'roster' && (
          <RosterDisplay
            roster={data.roster.map(
              (r): RosterEntry => ({
                scoutingSlug: r.scoutingSlug,
                firstName: r.firstName,
                lastName: r.lastName,
                position: r.position,
                number: r.number,
                photoUrl: r.photoUrl,
                verified: r.verified,
              }),
            )}
          />
        )}
        {tab === 'record' && (
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-zinc-200">
              <thead className="text-zinc-500 uppercase text-xs">
                <tr>
                  <th className="text-center py-2 px-2">{t('public.team.record.gp')}</th>
                  <th className="text-center px-2">{t('public.team.record.wins')}</th>
                  <th className="text-center px-2">{t('public.team.record.losses')}</th>
                  <th className="text-center px-2">{t('public.team.record.ties')}</th>
                  <th className="text-center px-2">{t('public.team.record.pts')}</th>
                  <th className="text-center px-2">{t('public.team.record.pf')}</th>
                  <th className="text-center px-2">{t('public.team.record.pa')}</th>
                  <th className="text-center px-2">{t('public.team.record.pd')}</th>
                </tr>
              </thead>
              <tbody>
                <tr className="border-t border-zinc-800">
                  <td className="text-center py-2 px-2">{data.gp}</td>
                  <td className="text-center px-2">{data.wins}</td>
                  <td className="text-center px-2">{data.losses}</td>
                  <td className="text-center px-2">{data.ties}</td>
                  <td className="text-center px-2 font-bold">{data.pts}</td>
                  <td className="text-center px-2">{data.pf}</td>
                  <td className="text-center px-2">{data.pa}</td>
                  <td className="text-center px-2">{data.pd}</td>
                </tr>
              </tbody>
            </table>
          </div>
        )}
        {tab === 'upcoming' &&
          (data.upcomingGames.length === 0 ? (
            <EmptyBox message={t('public.team.games.empty')} />
          ) : (
            <ul className="divide-y divide-zinc-800">
              {data.upcomingGames.map((g) => (
                <GameRow
                  key={g.id}
                  g={g}
                  vsLabel={vsLabel}
                  statusLabel={
                    g.status && KNOWN_STATUS_KEYS.has(g.status.toLowerCase())
                      ? t(`public.team.status.${g.status.toLowerCase()}`)
                      : null
                  }
                />
              ))}
            </ul>
          ))}
        {tab === 'past' &&
          (data.pastGames.length === 0 ? (
            <EmptyBox message={t('public.team.games.empty')} />
          ) : (
            <ul className="divide-y divide-zinc-800">
              {data.pastGames.map((g) => (
                <GameRow
                  key={g.id}
                  g={g}
                  vsLabel={vsLabel}
                  statusLabel={
                    g.status && KNOWN_STATUS_KEYS.has(g.status.toLowerCase())
                      ? t(`public.team.status.${g.status.toLowerCase()}`)
                      : null
                  }
                />
              ))}
            </ul>
          ))}
        {tab === 'media' && (
          <PublicMediaGallery entityType="team" slug={data.slug} />
        )}
      </section>
    </div>
  );
}
