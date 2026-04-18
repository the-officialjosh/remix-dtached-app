import { useCallback, useState } from 'react';
import { Share2, Sparkles } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import type { PlayerCard3DHandle } from './PlayerCard3D';
import { playShareAnimation } from './useShareAnimation';
import { publishShareBlob, recordShareAnimation } from './exportShareVideo';

interface ShareButtonProps {
  cardRef: React.RefObject<PlayerCard3DHandle | null>;
  /** Approximate animation duration — must match useShareAnimation.ts timeline */
  durationMs?: number;
}

export default function ShareButton({ cardRef, durationMs = 5800 }: ShareButtonProps) {
  const { t } = useLanguage();
  const [state, setState] = useState<'idle' | 'playing' | 'exporting' | 'done'>('idle');

  const handleShare = useCallback(async () => {
    if (state !== 'idle') return;
    const handle = cardRef.current;
    if (!handle?.mesh || !handle.canvas) {
      console.warn('[share] PlayerCard3D not ready');
      return;
    }

    setState('playing');

    // Start recording in parallel with the animation
    const recording = recordShareAnimation({
      canvas: handle.canvas,
      durationMs,
    });

    await playShareAnimation(handle.mesh);

    setState('exporting');
    const result = await recording;
    if (result.ok) {
      await publishShareBlob(result);
    } else {
      console.warn(
        `[share] Phase 2 video export not available (${result.reason}). ` +
        'The share animation has played. Real video export will ship in Phase 2.',
      );
    }
    setState('done');
    setTimeout(() => setState('idle'), 1500);
  }, [cardRef, durationMs, state]);

  const busy = state === 'playing' || state === 'exporting';

  return (
    <button
      type="button"
      onClick={handleShare}
      disabled={busy}
      className={`group relative mx-auto flex items-center gap-2 overflow-hidden rounded-full border border-yellow-500/40 bg-gradient-to-r from-yellow-500/20 via-yellow-400/10 to-yellow-500/20 px-6 py-3 font-black uppercase tracking-[0.2em] text-yellow-400 shadow-lg shadow-yellow-500/10 transition-all hover:border-yellow-400/70 hover:text-yellow-300 hover:shadow-yellow-500/30 disabled:opacity-70 ${
        busy ? 'cursor-wait' : 'cursor-pointer'
      }`}
      aria-label={t('player.card.share')}
    >
      <span className="pointer-events-none absolute inset-0 -translate-x-full bg-gradient-to-r from-transparent via-white/20 to-transparent transition-transform duration-700 group-hover:translate-x-full" />
      {state === 'idle' && <Share2 className="h-4 w-4" />}
      {busy && <Sparkles className="h-4 w-4 animate-pulse" />}
      {state === 'done' && <Sparkles className="h-4 w-4" />}
      <span className="text-xs">
        {state === 'playing' && t('player.card.sharing')}
        {state === 'exporting' && t('player.card.exporting')}
        {state === 'done' && t('player.card.shared')}
        {state === 'idle' && t('player.card.share')}
      </span>
    </button>
  );
}
