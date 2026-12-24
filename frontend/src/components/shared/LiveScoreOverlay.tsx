import { isPresent } from '../../lib/utils';
import type { PublicGame } from '../../types/game';
import { useLanguage } from '../../lib/LanguageContext';

interface LiveScoreOverlayProps {
  game: PublicGame;
  /** If true renders on top of the stream (absolute, top-right). Default: false. */
  floating?: boolean;
  className?: string;
}

/**
 * Live scoreboard chip that sits beside or on top of {@link LivestreamEmbed}.
 * Only renders scores + clock when the game is actually in play — otherwise
 * shows a concise status label (SCHEDULED, FINAL, etc.).
 */
export function LiveScoreOverlay({ game, floating = false, className = '' }: LiveScoreOverlayProps) {
  const { t } = useLanguage();
  const isLive = game.status === 'LIVE' || game.status === 'HALFTIME';

  const base = floating
    ? 'absolute right-2 top-2 z-10 rounded-md bg-black/80 backdrop-blur-sm px-3 py-2 text-white shadow-lg'
    : 'rounded-lg border border-zinc-800/50 bg-zinc-900/70 backdrop-blur-sm px-4 py-3 text-zinc-100';

  return (
    <div className={`${base} ${className}`} role="status" aria-live="polite">
      <div className="flex items-center gap-3 text-sm font-semibold">
        <ScoreSide label={game.homeTeam} score={game.homeScore} />
        <span className="text-zinc-500">·</span>
        <ScoreSide label={game.awayTeam} score={game.awayScore} />
      </div>
      <div className="mt-1 flex items-center gap-2 text-xs uppercase tracking-tight">
        {isLive ? (
          <>
            <span className="inline-flex items-center gap-1 text-red-400">
              <span className="inline-block h-1.5 w-1.5 animate-pulse rounded-full bg-red-400" />
              {game.status === 'HALFTIME' ? t('public.game.halftime') : t('public.livestream.liveNow')}
            </span>
            {isPresent(game.period) && (
              <span className="text-zinc-400">
                {t('public.game.period')} {game.period}
              </span>
            )}
            {isPresent(game.clockSeconds) && (
              <span className="text-zinc-400 tabular-nums">{formatClock(game.clockSeconds)}</span>
            )}
          </>
        ) : (
          <span className="text-zinc-400">{game.status ?? ''}</span>
        )}
      </div>
    </div>
  );
}

function ScoreSide({ label, score }: { label: string | null; score: number | null }) {
  return (
    <span className="flex items-baseline gap-2">
      <span className="max-w-[9ch] truncate text-zinc-300">{label ?? '—'}</span>
      <span className="text-xl font-black tabular-nums">{score ?? 0}</span>
    </span>
  );
}

export function formatClock(totalSeconds: number): string {
  const s = Math.max(0, Math.floor(totalSeconds));
  const mm = Math.floor(s / 60);
  const ss = s % 60;
  return `${mm}:${ss.toString().padStart(2, '0')}`;
}
