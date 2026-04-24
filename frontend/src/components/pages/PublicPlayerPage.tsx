import { useEffect, useState } from 'react';
import { api } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';
import { LoadingSpinner } from '../shared/LoadingSpinner';
import PublicMediaGallery from './public/PublicMediaGallery';
import { ErrorBanner } from '../shared/ErrorBanner';
import ShareButton from '../shared/ShareButton';

interface PublicPlayerTeam {
  id: number;
  slug: string | null;
  name: string | null;
  logoUrl: string | null;
}

interface PublicPlayerStat {
  label: string | null;
  value: string | null;
}

interface PublicPlayerHighlight {
  id: number;
  url: string | null;
  caption: string | null;
}

interface PublicPlayerResponse {
  id: number;
  scoutingSlug: string | null;
  firstName: string | null;
  lastName: string | null;
  position: string | null;
  teamPosition: string | null;
  number: number | null;
  photoUrl: string | null;
  videoUrl: string | null;
  bio: string | null;
  preferredDivision: string | null;
  schoolClub: string | null;
  openToOffers: boolean | null;
  dob: string | null;
  city: string | null;
  provinceState: string | null;
  height: string | null;
  weight: string | null;
  team: PublicPlayerTeam | null;
  careerStats: PublicPlayerStat[];
  highlights: PublicPlayerHighlight[];
}

function EmptyBox({ message }: { message: string }) {
  return (
    <div className="py-10 text-center text-sm text-zinc-500">{message}</div>
  );
}

function MetaRow({
  label,
  value,
  privacyLabel,
}: {
  label: string;
  value: string | null;
  privacyLabel: string;
}) {
  return (
    <div className="flex items-baseline justify-between gap-4 py-2 border-b border-zinc-800/60 last:border-0">
      <span className="text-zinc-500 text-xs uppercase tracking-wider">
        {label}
      </span>
      {value ? (
        <span className="text-zinc-100 text-sm font-semibold">{value}</span>
      ) : (
        <span className="text-zinc-600 text-xs italic">{privacyLabel}</span>
      )}
    </div>
  );
}

export default function PublicPlayerPage({ slug }: { slug: string }) {
  const { t } = useLanguage();
  const [data, setData] = useState<PublicPlayerResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    (api.public.player(slug) as Promise<PublicPlayerResponse>)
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

  const privacyLabel = t('public.player.privacy.hidden');
  const fullName =
    [data.firstName, data.lastName].filter(Boolean).join(' ') || privacyLabel;
  const numberLabel = data.number != null ? `#${data.number}` : null;

  return (
    <div className="max-w-6xl mx-auto px-4 py-8 space-y-6">
      {/* Hero / player card */}
      <header className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 lg:p-8 flex flex-col lg:flex-row items-start lg:items-center gap-4 lg:gap-6">
        {data.photoUrl ? (
          <img
            src={data.photoUrl}
            alt=""
            className="w-24 h-24 lg:w-32 lg:h-32 rounded-2xl object-cover border border-zinc-800"
          />
        ) : (
          <div className="w-24 h-24 lg:w-32 lg:h-32 rounded-2xl bg-zinc-800" />
        )}
        <div className="min-w-0 flex-1">
          <div className="flex items-start justify-between gap-3">
            <h1 className="font-black uppercase italic tracking-tighter text-3xl lg:text-5xl text-white leading-none">
              {fullName}
            </h1>
            <ShareButton title={fullName} />
          </div>
          <div className="mt-3 flex flex-wrap items-center gap-3 text-sm">
            {numberLabel && (
              <span className="text-yellow-500 font-black text-lg">
                {numberLabel}
              </span>
            )}
            {data.position && (
              <span className="text-zinc-300 font-bold uppercase tracking-wider">
                {data.position}
              </span>
            )}
            {data.teamPosition && data.teamPosition !== data.position && (
              <span className="text-zinc-500 uppercase tracking-wider text-xs">
                {data.teamPosition}
              </span>
            )}
            {data.preferredDivision && (
              <span className="text-zinc-400 text-xs uppercase tracking-wider">
                {t('public.player.meta.division')}: {data.preferredDivision}
              </span>
            )}
            {data.openToOffers ? (
              <span className="text-green-400 text-xs uppercase tracking-wider font-bold">
                {t('public.player.openToOffers')}
              </span>
            ) : null}
          </div>
        </div>
      </header>

      {/* Team link */}
      {data.team ? (
        <a
          href={data.team.slug ? `/teams/${data.team.slug}` : undefined}
          className={`block bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 lg:p-5 transition ${
            data.team.slug ? 'hover:bg-zinc-800/40' : ''
          }`}
        >
          <div className="flex items-center gap-4">
            {data.team.logoUrl ? (
              <img
                src={data.team.logoUrl}
                alt=""
                className="w-12 h-12 rounded-xl object-cover border border-zinc-800"
              />
            ) : (
              <div className="w-12 h-12 rounded-xl bg-zinc-800" />
            )}
            <div>
              <div className="text-zinc-500 text-xs uppercase tracking-wider">
                {t('public.player.section.team')}
              </div>
              <div className="text-white font-bold">
                {data.team.name ?? '—'}
              </div>
            </div>
          </div>
        </a>
      ) : (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 lg:p-5">
          <div className="text-zinc-500 text-xs uppercase tracking-wider">
            {t('public.player.section.team')}
          </div>
          <div className="text-zinc-400 text-sm mt-1">
            {t('public.player.no_team')}
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Meta grid */}
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 lg:p-6">
          <h2 className="font-black uppercase italic tracking-tighter text-xl text-white mb-3">
            {t('public.player.section.meta')}
          </h2>
          <div>
            <MetaRow
              label={t('public.player.meta.dob')}
              value={data.dob}
              privacyLabel={privacyLabel}
            />
            <MetaRow
              label={t('public.player.meta.city')}
              value={data.city}
              privacyLabel={privacyLabel}
            />
            <MetaRow
              label={t('public.player.meta.province')}
              value={data.provinceState}
              privacyLabel={privacyLabel}
            />
            <MetaRow
              label={t('public.player.meta.height')}
              value={data.height}
              privacyLabel={privacyLabel}
            />
            <MetaRow
              label={t('public.player.meta.weight')}
              value={data.weight}
              privacyLabel={privacyLabel}
            />
            {data.schoolClub && (
              <MetaRow
                label={t('public.player.meta.school')}
                value={data.schoolClub}
                privacyLabel={privacyLabel}
              />
            )}
          </div>
        </section>

        {/* Stats */}
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 lg:p-6">
          <h2 className="font-black uppercase italic tracking-tighter text-xl text-white mb-3">
            {t('public.player.section.stats')}
          </h2>
          {data.careerStats.length === 0 ? (
            <EmptyBox message={t('public.player.stats.empty')} />
          ) : (
            <ul className="divide-y divide-zinc-800">
              {data.careerStats.map((s, i) => (
                <li
                  key={`${s.label}-${i}`}
                  className="py-2 flex items-baseline justify-between"
                >
                  <span className="text-zinc-400 text-xs uppercase tracking-wider">
                    {s.label ?? ''}
                  </span>
                  <span className="text-white font-bold">{s.value ?? ''}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      {/* Bio */}
      {data.bio && (
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 lg:p-6">
          <h2 className="font-black uppercase italic tracking-tighter text-xl text-white mb-3">
            {t('public.player.section.bio')}
          </h2>
          <p className="text-zinc-300 whitespace-pre-line text-sm leading-relaxed">
            {data.bio}
          </p>
        </section>
      )}

      {/* Highlights */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 lg:p-6">
        <h2 className="font-black uppercase italic tracking-tighter text-xl text-white mb-3">
          {t('public.player.section.highlights')}
        </h2>
        {data.highlights.length === 0 ? (
          <EmptyBox message={t('public.player.highlights.empty')} />
        ) : (
          <ul className="grid grid-cols-1 lg:grid-cols-2 gap-3">
            {data.highlights.map((h) => (
              <li
                key={h.id}
                className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl overflow-hidden"
              >
                {h.url ? (
                  <a
                    href={h.url}
                    target="_blank"
                    rel="noreferrer"
                    className="block p-3 hover:bg-zinc-800/40 transition"
                  >
                    <div className="text-white font-bold truncate">
                      {h.caption ?? h.url}
                    </div>
                  </a>
                ) : (
                  <div className="p-3 text-zinc-400 text-sm">
                    {h.caption ?? ''}
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>

      {/* Gallery */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 lg:p-6">
        <h2 className="font-black uppercase italic tracking-tighter text-xl text-white mb-3">
          {t('public.player.section.gallery')}
        </h2>
        <PublicMediaGallery entityType="player" slug={slug} />
      </section>
    </div>
  );
}
