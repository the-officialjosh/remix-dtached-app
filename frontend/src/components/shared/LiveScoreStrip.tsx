import { useEffect, useState } from 'react';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import type { PublicScheduleResponse, PublicScheduleGame } from '../../lib/api/schedule';

/**
 * Plan C.8 / #772 — horizontal strip of LIVE/HALFTIME games shown above
 * the schedule and event pages. Visitors land on a busy schedule and the
 * strip surfaces what's actually happening right now without making them
 * scan for green badges.
 *
 * <p>Re-fetches the public schedule on a 30-second tick. Score-tick
 * resolution comes from the per-game polling on the detail page (C.13);
 * here we just want fresh "which games are live + their current score"
 * cheap enough to leave running on the schedule index. Hidden entirely
 * when no games are live.
 */
const POLL_INTERVAL_MS = 30_000;

interface LiveScoreStripProps {
  eventId: number;
  /** Click handler when a viewer taps a card — typically navigate to /games/:id. */
  onSelectGame?: (gameId: number) => void;
}

export default function LiveScoreStrip({ eventId, onSelectGame }: LiveScoreStripProps) {
  const { t } = useLanguage();
  const [liveGames, setLiveGames] = useState<PublicScheduleGame[]>([]);

  useEffect(() => {
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | null = null;

    const tick = async () => {
      try {
        const data: PublicScheduleResponse = await api.schedule.getSchedule(eventId);
        if (cancelled) return;
        const next: PublicScheduleGame[] = [];
        for (const day of data.days) {
          for (const game of day.games) {
            const status = (game.status ?? '').toUpperCase();
            if (status === 'LIVE' || status === 'HALFTIME') next.push(game);
          }
        }
        setLiveGames(next);
      } catch {
        // Swallow — strip is purely additive; the underlying page handles
        // hard error surfaces.
      }
      if (!cancelled) timer = setTimeout(tick, POLL_INTERVAL_MS);
    };

    void tick();

    return () => {
      cancelled = true;
      if (timer) clearTimeout(timer);
    };
  }, [eventId]);

  if (liveGames.length === 0) return null;

  return (
    <section
      aria-labelledby="live-score-strip-heading"
      className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 space-y-3"
    >
      <div className="flex items-center gap-2">
        <span
          aria-hidden="true"
          className="w-2 h-2 rounded-full bg-green-400 animate-pulse"
        />
        <h3
          id="live-score-strip-heading"
          className="text-sm font-black text-white uppercase tracking-tighter italic"
        >
          {t('schedule.live_strip.title')}
        </h3>
        <span className="text-[10px] font-bold uppercase tracking-widest text-zinc-500 ml-auto">
          {liveGames.length}
        </span>
      </div>
      <div className="flex gap-3 overflow-x-auto pb-1 -mx-1 px-1 snap-x snap-mandatory">
        {liveGames.map((game) => (
          <LiveCard key={game.id} game={game} onSelect={onSelectGame} />
        ))}
      </div>
    </section>
  );
}

function LiveCard({
  game,
  onSelect,
}: {
  game: PublicScheduleGame;
  onSelect?: (gameId: number) => void;
}) {
  const home = game.homeTeam?.name ?? '—';
  const away = game.awayTeam?.name ?? '—';
  const homeScore = game.homeScore ?? 0;
  const awayScore = game.awayScore ?? 0;
  const status = (game.status ?? '').toUpperCase();

  const Tag = onSelect ? 'button' : 'div';
  const props = onSelect
    ? { onClick: () => onSelect(game.id), type: 'button' as const }
    : {};

  return (
    <Tag
      {...props}
      className="snap-start shrink-0 w-56 text-left bg-zinc-950/60 border border-zinc-800/60 rounded-xl p-3 space-y-2 hover:border-green-500/40 transition-colors"
    >
      <div className="flex items-center justify-between text-[10px] font-bold uppercase tracking-widest">
        <span className="text-green-300">{status}</span>
        {game.field?.name && <span className="text-zinc-500">{game.field.name}</span>}
      </div>
      <div className="flex items-center justify-between gap-2">
        <span className="text-sm font-bold text-white truncate">{home}</span>
        <span className="text-lg font-black text-white font-mono tabular-nums">{homeScore}</span>
      </div>
      <div className="flex items-center justify-between gap-2">
        <span className="text-sm font-bold text-white truncate">{away}</span>
        <span className="text-lg font-black text-white font-mono tabular-nums">{awayScore}</span>
      </div>
    </Tag>
  );
}
