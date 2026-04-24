import { useLanguage } from '../../lib/LanguageContext';

export interface PlayerStatEntry {
  label: string | null;
  value: string | null;
}

interface PlayerStatsProps {
  /** Career-stats array returned by the public player endpoint. */
  stats: PlayerStatEntry[];
}

/**
 * Public player profile — stats section (D.10 / #785).
 *
 * Renders a glass-morphism card containing a responsive stat grid.
 * Desktop: up to 3 columns. Mobile: single-column list.
 * Athletic typography for labels; large bold for values.
 * Empty state shows a "no stats yet" message.
 *
 * No pills/chips — values are plain text inside glass-background cells.
 * Privacy note: per spec §D.10, stats are public regardless of player age.
 */
export function PlayerStats({ stats }: PlayerStatsProps) {
  const { t } = useLanguage();

  return (
    <section
      className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 lg:p-6"
      aria-label={t('public.player.stats.heading')}
    >
      <h2 className="font-black uppercase italic tracking-tighter text-xl text-white mb-4">
        {t('public.player.stats.heading')}
      </h2>

      {stats.length === 0 ? (
        <p className="py-8 text-center text-sm text-zinc-500">
          {t('public.player.stats.empty')}
        </p>
      ) : (
        <ul className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
          {stats.map((stat, idx) => {
            // The first entry from the backend is always "GP" (games played).
            // We map the raw "GP" label to a translated label for display.
            const displayLabel =
              stat.label === 'GP'
                ? t('public.player.stats.gamesPlayed')
                : (stat.label ?? '');

            return (
              <li
                key={`${stat.label ?? 'stat'}-${idx}`}
                className="bg-zinc-800/40 border border-zinc-700/40 rounded-xl p-4 flex flex-col gap-1"
              >
                <span className="font-black uppercase italic tracking-tighter text-xs text-zinc-400">
                  {displayLabel}
                </span>
                <span className="text-white text-2xl font-bold leading-none">
                  {stat.value ?? '—'}
                </span>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
