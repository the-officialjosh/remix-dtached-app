import { Share2, Sparkles } from 'lucide-react';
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
  const { exportMounted, exportRef, status, consume } = useSharePrerender({
    player,
    tier,
    durationMs,
  });

  const busy = status === 'preparing' || status === 'sharing';

  const handleClick = () => {
    if (busy || status === 'done') return;
    void consume(`dtached-${player.firstName ?? 'card'}`);
  };

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        disabled={busy}
        className={`group relative mx-auto flex items-center gap-2 overflow-hidden rounded-full border border-yellow-500/40 bg-gradient-to-r from-yellow-500/20 via-yellow-400/10 to-yellow-500/20 px-6 py-3 font-black uppercase tracking-[0.2em] text-yellow-400 shadow-lg shadow-yellow-500/10 transition-all hover:border-yellow-400/70 hover:text-yellow-300 hover:shadow-yellow-500/30 disabled:opacity-70 ${
          busy ? 'cursor-wait' : 'cursor-pointer'
        }`}
        aria-label={t('player.card.share')}
      >
        <span className="pointer-events-none absolute inset-0 -translate-x-full bg-gradient-to-r from-transparent via-white/20 to-transparent transition-transform duration-700 group-hover:translate-x-full" />
        {(status === 'idle' || status === 'ready') && <Share2 className="h-4 w-4" />}
        {busy && <Sparkles className="h-4 w-4 animate-pulse" />}
        {status === 'done' && <Sparkles className="h-4 w-4" />}
        <span className="text-xs">
          {status === 'preparing' && t('player.card.sharing')}
          {status === 'sharing' && t('player.card.exporting')}
          {status === 'done' && t('player.card.shared')}
          {(status === 'idle' || status === 'ready' || status === 'error') &&
            t('player.card.share')}
        </span>
      </button>

      <ExportCanvas ref={exportRef} player={player} tier={tier} enabled={exportMounted} />
    </>
  );
}
