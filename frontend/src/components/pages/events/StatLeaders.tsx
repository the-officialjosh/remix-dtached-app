import { useEffect, useState } from 'react';
import { Trophy } from 'lucide-react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';

interface StatLeaderEntry {
  rank: number;
  playerId: number;
  playerName: string;
  playerSlug?: string;
  photoUrl?: string;
  teamId?: number;
  teamName?: string;
  total: number;
}

interface StatLeaders {
  statDefinitionId: number;
  statCode: string;
  statLabel: string;
  side?: string;
  sportFormat?: string;
  leaders: StatLeaderEntry[];
}

interface Props {
  eventId: number;
}

/**
 * Stat leaders module rendered on public event pages (D.1).
 * Fetches top-N per stat from `/api/public/events/{id}/stat-leaders`
 * and renders a compact leaderboard per stat. Silently renders nothing
 * when no stats have been recorded yet — published events with a schedule
 * but no completed games should not show an empty leaderboard.
 *
 * References issue #781 — Tournament v2 E.8.
 */
export function StatLeaders({ eventId }: Props) {
  const { t } = useLanguage();
  const [groups, setGroups] = useState<StatLeaders[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    api.events.getStatLeaders(eventId)
      .then((data: StatLeaders[]) => { if (!cancelled) setGroups(data); })
      .catch((err: Error) => { console.warn('Failed to load stat leaders:', err.message); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [eventId]);

  if (loading || groups.length === 0) return null;

  return (
    <section className="mt-8" aria-labelledby="stat-leaders-heading">
      <div className="flex items-center gap-2 mb-4">
        <Trophy className="w-5 h-5 text-amber-400" />
        <h3
          id="stat-leaders-heading"
          className="font-black uppercase italic tracking-tighter text-white text-xl"
        >
          {t('events.statLeaders.title')}
        </h3>
      </div>
      <div className="grid gap-4 md:grid-cols-2">
        {groups.map(group => (
          <div
            key={group.statDefinitionId}
            className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg p-4"
          >
            <div className="flex items-baseline justify-between mb-3">
              <h4 className="text-sm font-bold uppercase tracking-wide text-zinc-200">
                {group.statLabel}
              </h4>
              {group.side && (
                <span className="text-xs text-zinc-500">{group.side}</span>
              )}
            </div>
            <ol className="space-y-1.5">
              {group.leaders.map(entry => (
                <li
                  key={entry.playerId}
                  className="flex items-center justify-between text-sm"
                >
                  <span className="flex items-center gap-2 min-w-0">
                    <span className="w-5 text-zinc-500 text-xs font-mono">
                      {entry.rank}
                    </span>
                    <span className="truncate text-zinc-100">
                      {entry.playerName}
                    </span>
                    {entry.teamName && (
                      <span className="truncate text-xs text-zinc-500">
                        · {entry.teamName}
                      </span>
                    )}
                  </span>
                  <span className="font-bold text-white tabular-nums">
                    {entry.total}
                  </span>
                </li>
              ))}
            </ol>
          </div>
        ))}
      </div>
    </section>
  );
}
