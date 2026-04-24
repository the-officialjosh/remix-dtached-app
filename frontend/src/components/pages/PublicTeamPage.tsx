import { useEffect, useState } from 'react';
import { api } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';
import { LoadingSpinner } from '../shared/LoadingSpinner';
import { ErrorBanner } from '../shared/ErrorBanner';
import ShareButton from '../shared/ShareButton';

interface PublicRosterEntry {
  scoutingSlug: string | null;
  firstName: string | null;
  lastName: string | null;
  position: string | null;
  number: number | null;
  photoUrl: string | null;
}

interface PublicTeamGame {
  id: number;
  opponentName: string | null;
  status: string | null;
  kickoffAt: string | null;
  ownScore: number | null;
  opponentScore: number | null;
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

function EmptyBox({ message }: { message: string }) {
  return (
    <div className="py-10 text-center text-sm text-zinc-500">{message}</div>
  );
}

function RosterRow({
  entry,
  privacyLabel,
}: {
  entry: PublicRosterEntry;
  privacyLabel: string;
}) {
  const name =
    [entry.firstName, entry.lastName].filter(Boolean).join(' ') || privacyLabel;
  const numberLabel = entry.number != null ? ` #${entry.number}` : '';
  const label = `${name}${numberLabel}`;

  const inner = (
    <div className="flex items-center justify-between gap-3 py-3">
      <div className="flex items-center gap-3 min-w-0">
        {entry.photoUrl ? (
          <img
            src={entry.photoUrl}
            alt=""
            className="w-10 h-10 rounded-full object-cover border border-zinc-800"
          />
        ) : (
          <div className="w-10 h-10 rounded-full bg-zinc-800" />
        )}
        <div className="min-w-0">
          <div className="text-white font-bold truncate">{label}</div>
          {entry.position && (
            <div className="text-zinc-500 text-xs uppercase tracking-wider">
              {entry.position}
            </div>
          )}
        </div>
      </div>
    </div>
  );

  if (entry.scoutingSlug) {
    return (
      <a
        href={`/players/${entry.scoutingSlug}`}
        className="block hover:bg-zinc-800/40 px-3 -mx-3 rounded-lg transition"
      >
        {inner}
      </a>
    );
  }
  return <div className="px-3 -mx-3">{inner}</div>;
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
        {g.ownScore != null && g.opponentScore != null && (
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
  const [loading, setLoading] = useState(true);
  const [tab, setTab] = useState<Tab>('roster');

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    (api.public.team(slug) as Promise<PublicTeamResponse>)
      .then((res) => {
        if (!cancelled) {
          setData(res);
          setError(null);
        }
      })
      .catch((e: Error) => {
        if (!cancelled) setError(e?.message || t('public.error.load_failed'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [slug, t]);

  if (loading) {
    return (
      <div className="py-32 flex justify-center">
        <LoadingSpinner size="xl" />
      </div>
    );
  }
  if (error || !data) {
    return (
      <div className="max-w-6xl mx-auto px-4 py-8">
        <ErrorBanner message={error ?? t('public.error.not_found')} />
      </div>
    );
  }

  const locationLine = [data.city, data.provinceState].filter(Boolean).join(', ');
  const privacyLabel = t('public.player.privacy.hidden');
  const vsLabel = t('public.team.games.vs');

  return (
    <div className="max-w-6xl mx-auto px-4 py-8 space-y-6">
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

      <nav className="flex gap-2 overflow-x-auto" role="tablist">
        {(['roster', 'record', 'upcoming', 'past', 'media'] as Tab[]).map(
          (k) => (
            <button
              key={k}
              type="button"
              role="tab"
              aria-selected={tab === k}
              onClick={() => setTab(k)}
              className={`px-4 py-2 rounded-full text-sm font-bold uppercase tracking-wider transition ${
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
        {tab === 'roster' &&
          (data.roster.length === 0 ? (
            <EmptyBox message={t('public.team.roster.empty')} />
          ) : (
            <ul className="divide-y divide-zinc-800">
              {data.roster.map((r, i) => (
                <li key={r.scoutingSlug ?? `${r.firstName}-${r.lastName}-${i}`}>
                  <RosterRow entry={r} privacyLabel={privacyLabel} />
                </li>
              ))}
            </ul>
          ))}
        {tab === 'record' && (
          <table className="w-full text-sm text-zinc-200">
            <thead className="text-zinc-500 uppercase text-xs">
              <tr>
                <th className="text-center py-2">{t('public.team.record.gp')}</th>
                <th className="text-center">{t('public.team.record.wins')}</th>
                <th className="text-center">{t('public.team.record.losses')}</th>
                <th className="text-center">{t('public.team.record.ties')}</th>
                <th className="text-center">{t('public.team.record.pts')}</th>
                <th className="text-center">{t('public.team.record.pf')}</th>
                <th className="text-center">{t('public.team.record.pa')}</th>
                <th className="text-center">{t('public.team.record.pd')}</th>
              </tr>
            </thead>
            <tbody>
              <tr className="border-t border-zinc-800">
                <td className="text-center py-2">{data.gp}</td>
                <td className="text-center">{data.wins}</td>
                <td className="text-center">{data.losses}</td>
                <td className="text-center">{data.ties}</td>
                <td className="text-center font-bold">{data.pts}</td>
                <td className="text-center">{data.pf}</td>
                <td className="text-center">{data.pa}</td>
                <td className="text-center">{data.pd}</td>
              </tr>
            </tbody>
          </table>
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
        {tab === 'media' &&
          (data.media.length === 0 ? (
            <EmptyBox message={t('public.team.media.empty')} />
          ) : (
            <ul className="grid grid-cols-2 lg:grid-cols-4 gap-3">
              {data.media.map((m) => (
                <li
                  key={m.id}
                  className="bg-zinc-900/40 border border-zinc-800/50 rounded-xl overflow-hidden"
                >
                  <img
                    src={m.url}
                    alt={m.caption ?? ''}
                    className="w-full h-32 object-cover"
                  />
                  {m.caption && (
                    <div className="p-2 text-xs text-zinc-400 truncate">
                      {m.caption}
                    </div>
                  )}
                </li>
              ))}
            </ul>
          ))}
      </section>
    </div>
  );
}
