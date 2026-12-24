import { isPresent } from '../../lib/utils';
import { useEffect, useState } from 'react';
import { api } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';

interface TeamHistoryEntry { year?: string; team?: string; role?: string; note?: string }
interface AwardEntry { year?: string; title?: string; issuer?: string }

interface ScoutingProfile {
  playerId: number;
  firstName: string;
  lastName: string;
  photoUrl?: string;
  position?: string;
  height?: string;
  weight?: string;
  city?: string;
  province?: string;
  jerseyNumber?: number;
  bio?: string;
  videoUrl?: string;
  preferredDivision?: string;
  schoolClub?: string;
  teamName?: string;
  graduationYear?: number;
  teamHistory?: string;
  awards?: string;
  scoutingSlug?: string;
}

/**
 * Public scouting share page (D.1-adjacent, F.7). Fetches
 * {@code /api/public/scouting/:slug} and renders a recruiter-facing view.
 * Parses the JSONB team_history / awards columns client-side — the API
 * returns them as serialised strings.
 *
 * References issue #773.
 */
export default function PublicScoutingPage({ slug }: { slug: string }) {
  const { t } = useLanguage();
  const [profile, setProfile] = useState<ScoutingProfile | null>(null);
  const [state, setState] = useState<'loading' | 'ready' | 'error' | 'not_found'>('loading');

  useEffect(() => {
    let cancelled = false;
    setState('loading');
    api.scouting.getBySlug(slug)
      .then((data: ScoutingProfile) => {
        if (cancelled) return;
        setProfile(data);
        setState('ready');
      })
      .catch((err: { status?: number; message?: string }) => {
        if (cancelled) return;
        setState(err?.status === 404 ? 'not_found' : 'error');
      });
    return () => { cancelled = true; };
  }, [slug]);

  if (state === 'loading') return null;
  if (state === 'not_found') return <div className="p-8 text-zinc-400">{t('public.error.not_found_scouting')}</div>;
  if (state === 'error' || !profile) return <div className="p-8 text-zinc-400">{t('public.error.load_failed_scouting')}</div>;

  const teamHistory = parseJson<TeamHistoryEntry[]>(profile.teamHistory);
  const awards = parseJson<AwardEntry[]>(profile.awards);

  return (
    <section className="max-w-3xl mx-auto p-6 space-y-6">
      <header className="flex items-center gap-4">
        {profile.photoUrl && (
          <img src={profile.photoUrl} alt="" className="w-20 h-20 rounded-full object-cover border border-zinc-800/50" />
        )}
        <div>
          <h1 className="font-black uppercase italic tracking-tighter text-white text-3xl">
            {profile.firstName} {profile.lastName}
          </h1>
          <p className="text-sm text-zinc-400">
            {t('public.scouting.title')}
            {profile.position && ` · ${profile.position}`}
            {profile.preferredDivision && ` · ${profile.preferredDivision}`}
          </p>
        </div>
      </header>

      <div className="grid gap-4 md:grid-cols-2">
        {isPresent(profile.graduationYear) && (
          <MetaRow label={t('public.scouting.graduation_year')} value={String(profile.graduationYear)} />
        )}
        {profile.schoolClub && (
          <MetaRow label={t('public.scouting.school_club')} value={profile.schoolClub} />
        )}
        {profile.height && <MetaRow label="Height" value={profile.height} />}
        {profile.weight && <MetaRow label="Weight" value={profile.weight} />}
        {profile.teamName && <MetaRow label="Team" value={profile.teamName} />}
        {profile.city && <MetaRow label="Location" value={[profile.city, profile.province].filter(Boolean).join(', ')} />}
      </div>

      {profile.bio && (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg p-4 text-zinc-200 text-sm whitespace-pre-line">
          {profile.bio}
        </div>
      )}

      {teamHistory && teamHistory.length > 0 && (
        <section>
          <h2 className="font-black uppercase italic tracking-tighter text-white text-xl mb-3">
            {t('public.scouting.team_history')}
          </h2>
          <ul className="space-y-2">
            {teamHistory.map((e, i) => (
              <li key={i} className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg p-3 text-sm">
                <span className="text-zinc-500">{e.year}</span>
                <span className="text-zinc-100 ml-2">{e.team}</span>
                {e.role && <span className="text-zinc-400 ml-2">· {e.role}</span>}
                {e.note && <div className="text-zinc-500 mt-1">{e.note}</div>}
              </li>
            ))}
          </ul>
        </section>
      )}

      {awards && awards.length > 0 && (
        <section>
          <h2 className="font-black uppercase italic tracking-tighter text-white text-xl mb-3">
            {t('public.scouting.awards')}
          </h2>
          <ul className="space-y-2">
            {awards.map((a, i) => (
              <li key={i} className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg p-3 text-sm">
                <span className="text-zinc-500">{a.year}</span>
                <span className="text-zinc-100 ml-2 font-semibold">{a.title}</span>
                {a.issuer && <span className="text-zinc-400 ml-2">· {a.issuer}</span>}
              </li>
            ))}
          </ul>
        </section>
      )}

      {profile.videoUrl && (
        <a
          href={profile.videoUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="inline-block text-amber-400 hover:text-amber-300 underline text-sm"
        >
          {t('public.scouting.highlight_video')} →
        </a>
      )}
    </section>
  );
}

function MetaRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg p-3">
      <div className="text-xs text-zinc-500 uppercase tracking-wide">{label}</div>
      <div className="text-sm text-zinc-100">{value}</div>
    </div>
  );
}

function parseJson<T>(raw: string | undefined): T | null {
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as T) : null;
  } catch {
    return null;
  }
}
