import { Check, Share2, Sparkles } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import type { Player } from '../../../types/player';
import type { CardTier } from './tierConfig';
import { SHARE_TIMELINE_DURATION_S } from './useShareAnimation';
import { ExportCanvas } from './ExportCanvas';
import { useSharePrerender } from './useSharePrerender';

interface ShareButtonProps {
  player: Player;
  tier?: CardTier;
  /**
   * Override the total clip duration. Defaults to the timeline duration from
   * `useShareAnimation` so the encoder, animation, and soundtrack stay in sync.
   */
  durationMs?: number;
}

const DEFAULT_DURATION_MS = Math.round(SHARE_TIMELINE_DURATION_S * 1000);

export default function ShareButton({
  player,
  tier = 1,
  durationMs = DEFAULT_DURATION_MS,
}: ShareButtonProps) {
  const { t } = useLanguage();
  const { exportMounted, exportRef, status, progress, consume } = useSharePrerender({
    player,
    tier,
    durationMs,
  });

  const busy = status === 'preparing' || status === 'sharing';

  const handleClick = () => {
    if (status === 'sharing' || status === 'done') return;
    void consume(`dtached-${player.firstName ?? 'card'}`);
  };

  // Pick label + icon purely from the hook's status.
  let label: string;
  let Icon = Share2;
  if (status === 'preparing') {
    label = t('player.card.preparing');
    Icon = Sparkles;
  } else if (status === 'sharing') {
    // If the blob is cached the 'sharing' state is a near-instant flash, so
    // show "Downloading…" to tell the user the file is being handed off.
    label = progress >= 1 ? t('player.card.downloading') : t('player.card.preparing');
    Icon = Sparkles;
  } else if (status === 'done') {
    label = t('player.card.shared');
    Icon = Check;
  } else {
    label = t('player.card.share');
    Icon = Share2;
  }

  // Always-on progress fill: during preparing we show encoder progress; once
  // ready/done we peg at 100% so the bar reads as a completion indicator.
  const fillPct = (() => {
    if (status === 'preparing') return progress * 100;
    if (status === 'sharing') return progress >= 1 ? 100 : progress * 100;
    if (status === 'ready' || status === 'done') return 100;
    return 0;
  })();

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        disabled={status === 'sharing'}
        className={`group relative mx-auto flex items-center gap-2 overflow-hidden rounded-full border border-yellow-500/40 bg-gradient-to-r from-yellow-500/20 via-yellow-400/10 to-yellow-500/20 px-6 py-3 font-black uppercase tracking-[0.2em] text-yellow-400 shadow-lg shadow-yellow-500/10 transition-all hover:border-yellow-400/70 hover:text-yellow-300 hover:shadow-yellow-500/30 disabled:cursor-wait ${
          busy ? 'cursor-wait' : 'cursor-pointer'
        }`}
        aria-label={t('player.card.share')}
      >
        {/* Progress fill — sits behind the label, width driven by encoder progress. */}
        <span
          aria-hidden
          className="pointer-events-none absolute inset-y-0 left-0 bg-yellow-400/25 transition-[width] duration-150 ease-out"
          style={{ width: `${fillPct}%` }}
        />
        <span className="pointer-events-none absolute inset-0 -translate-x-full bg-gradient-to-r from-transparent via-white/20 to-transparent transition-transform duration-700 group-hover:translate-x-full" />
        <Icon
          className={`relative h-4 w-4 ${status === 'preparing' ? 'animate-pulse' : ''}`}
        />
        <span className="relative text-xs">{label}</span>
        {status === 'ready' && (
          <span
            className="relative ml-1 flex items-center gap-1 text-[0.6rem] font-semibold tracking-widest text-green-400"
            aria-label={t('player.card.ready')}
          >
            <span className="h-1.5 w-1.5 rounded-full bg-green-400 shadow-[0_0_6px_rgba(74,222,128,0.8)]" />
            {t('player.card.ready')}
          </span>
        )}
      </button>

      <ExportCanvas ref={exportRef} player={player} tier={tier} enabled={exportMounted} />
    </>
  );
}
