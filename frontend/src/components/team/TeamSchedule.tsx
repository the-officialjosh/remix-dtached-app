import { isPresent } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';

export interface TeamGame {
  id: number;
  opponentName: string | null;
  opponentSlug: string | null;
  status: string | null;
  kickoffAt: string | null;
  ownScore: number | null;
  opponentScore: number | null;
  location: string | null;
}

interface TeamScheduleProps {
  games: TeamGame[];
  filter: 'upcoming' | 'past';
}

const STATUS_BADGE_CLASSES: Record<string, string> = {
  live: 'bg-red-500/20 text-red-300 border border-red-500/40',
  halftime: 'bg-orange-500/20 text-orange-300 border border-orange-500/40',
  scheduled: 'bg-zinc-700/60 text-zinc-300 border border-zinc-600/40',
  final: 'bg-zinc-800/60 text-zinc-400 border border-zinc-700/40',
  forfeit: 'bg-zinc-800/60 text-zinc-400 border border-zinc-700/40',
  cancelled: 'bg-zinc-800/60 text-zinc-500 border border-zinc-700/40',
};

const KNOWN_STATUSES = new Set(Object.keys(STATUS_BADGE_CLASSES));

function formatDate(iso: string): { date: string; time: string } {
  const d = new Date(iso);
  if (isNaN(d.getTime())) return { date: iso, time: '' };
  const date = d.toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  });
  const time = d.toLocaleTimeString(undefined, {
    hour: '2-digit',
    minute: '2-digit',
  });
  return { date, time };
}

interface StatusBadgeProps {
  status: string;
  label: string;
}

function StatusBadge({ status, label }: StatusBadgeProps) {
  const key = status.toLowerCase();
  const cls =
    STATUS_BADGE_CLASSES[key] ?? 'bg-zinc-700/60 text-zinc-300 border border-zinc-600/40';
  return (
    <span
      className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold uppercase tracking-wide ${cls}`}
    >
      {key === 'live' && (
        <span className="mr-1 w-1.5 h-1.5 rounded-full bg-red-400 animate-pulse" />
      )}
      {label}
    </span>
  );
}

function OpponentCell({
  name,
  slug,
  vsLabel,
}: {
  name: string | null;
  slug: string | null;
  vsLabel: string;
}) {
  const display = name ?? '—';
  if (slug) {
    return (
      <span>
        <span className="text-zinc-500 mr-1">{vsLabel}</span>
        <a
          href={`/teams/${slug}`}
          className="text-zinc-100 hover:text-yellow-400 transition-colors font-medium"
        >
          {display}
        </a>
      </span>
    );
  }
  return (
    <span>
      <span className="text-zinc-500 mr-1">{vsLabel}</span>
      <span className="text-zinc-200 font-medium">{display}</span>
    </span>
  );
}

/**
 * Reusable schedule/results table for public team pages.
 * Desktop: full table with Opponent / Date / Time / Location / Score / Status columns.
 * Mobile: stacked list cards.
 */
export function TeamSchedule({ games, filter }: TeamScheduleProps) {
  const { t } = useLanguage();
  const vsLabel = t('public.team.games.vs');

  if (games.length === 0) {
    const emptyKey =
      filter === 'upcoming'
        ? 'public.team.games.upcoming_empty'
        : 'public.team.games.past_empty';
    return (
      <div className="py-10 text-center text-sm text-zinc-500">{t(emptyKey)}</div>
    );
  }

  return (
    <>
      {/* Desktop table — hidden below lg */}
      <div className="hidden lg:block overflow-x-auto">
        <table className="w-full text-sm">
          <thead>
            <tr className="border-b border-zinc-800 text-zinc-500 uppercase text-xs tracking-wider">
              <th className="text-left pb-3 pr-4">{t('public.team.games.col.opponent')}</th>
              <th className="text-left pb-3 pr-4">{t('public.team.games.col.date')}</th>
              <th className="text-left pb-3 pr-4">{t('public.team.games.col.time')}</th>
              <th className="text-left pb-3 pr-4">{t('public.team.games.col.location')}</th>
              {filter === 'past' && (
                <th className="text-center pb-3 pr-4">{t('public.team.games.col.score')}</th>
              )}
              <th className="text-left pb-3">{t('public.team.games.col.status')}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-zinc-800/60">
            {games.map((g) => {
              const statusKey = g.status?.toLowerCase() ?? '';
              const statusLabel =
                KNOWN_STATUSES.has(statusKey)
                  ? t(`public.team.status.${statusKey}`)
                  : (g.status ?? '');
              const { date, time } = g.kickoffAt ? formatDate(g.kickoffAt) : { date: '—', time: '—' };
              return (
                <tr key={g.id} className="text-zinc-200 hover:bg-zinc-800/20 transition-colors">
                  <td className="py-3 pr-4">
                    <OpponentCell name={g.opponentName} slug={g.opponentSlug} vsLabel={vsLabel} />
                  </td>
                  <td className="py-3 pr-4 text-zinc-400">{date}</td>
                  <td className="py-3 pr-4 text-zinc-400">{time}</td>
                  <td className="py-3 pr-4 text-zinc-400 max-w-[140px] truncate">
                    {g.location ?? '—'}
                  </td>
                  {filter === 'past' && (
                    <td className="py-3 pr-4 text-center font-bold">
                      {isPresent(g.ownScore) && isPresent(g.opponentScore)
                        ? `${g.ownScore} – ${g.opponentScore}`
                        : '—'}
                    </td>
                  )}
                  <td className="py-3">
                    {g.status && <StatusBadge status={g.status} label={statusLabel} />}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      {/* Mobile list — visible below lg */}
      <ul className="lg:hidden divide-y divide-zinc-800/60">
        {games.map((g) => {
          const statusKey = g.status?.toLowerCase() ?? '';
          const statusLabel =
            KNOWN_STATUSES.has(statusKey)
              ? t(`public.team.status.${statusKey}`)
              : (g.status ?? '');
          const { date, time } = g.kickoffAt ? formatDate(g.kickoffAt) : { date: '—', time: '—' };
          return (
            <li key={g.id} className="py-3 space-y-1">
              <div className="flex items-start justify-between gap-2">
                <OpponentCell name={g.opponentName} slug={g.opponentSlug} vsLabel={vsLabel} />
                {g.status && <StatusBadge status={g.status} label={statusLabel} />}
              </div>
              <div className="text-xs text-zinc-500 flex flex-wrap gap-x-3 gap-y-0.5">
                <span>{date}</span>
                {time !== '—' && <span>{time}</span>}
                {g.location && <span>{g.location}</span>}
                {filter === 'past' && isPresent(g.ownScore) && isPresent(g.opponentScore) && (
                  <span className="font-bold text-zinc-200">
                    {g.ownScore} – {g.opponentScore}
                  </span>
                )}
              </div>
            </li>
          );
        })}
      </ul>
    </>
  );
}
