import { useCallback, useRef, useState } from 'react';
import { Share2, Sparkles } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import type { Player } from '../../../types/player';
import type { CardTier } from './tierConfig';
import { playShareAnimation, SHARE_TIMELINE_DURATION_S } from './useShareAnimation';
import { publishShareBlob, recordShareAnimationV2 } from './exportShareVideo';
import {
  ExportCanvas,
  EXPORT_WIDTH,
  EXPORT_HEIGHT,
  type ExportCanvasHandle,
} from './ExportCanvas';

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
  const [state, setState] = useState<'idle' | 'playing' | 'exporting' | 'done'>('idle');
  const [exportMounted, setExportMounted] = useState(false);
  const exportRef = useRef<ExportCanvasHandle>(null);

  const handleShare = useCallback(async () => {
    if (state !== 'idle') return;
    setState('playing');
    setExportMounted(true);

    // Wait a frame so ExportCanvas has a chance to create its WebGL context
    // and CardMesh has bound its materials. The encoder's `drive` callback
    // runs inside encodeCanvasToMp4 after the initial codec config checks,
    // but we still need `exportRef.current` populated before we hand it off.
    await new Promise<void>((r) => {
      requestAnimationFrame(() => requestAnimationFrame(() => r()));
    });

    const handle = exportRef.current;
    if (!handle?.canvas || !handle.mesh) {
      console.warn('[share] ExportCanvas did not initialise in time');
      setState('idle');
      setExportMounted(false);
      return;
    }

    const drive = async () => {
      await playShareAnimation(handle.mesh, {
        onProgress: (p) => handle.setFireworksProgress(p),
      });
    };

    const result = await recordShareAnimationV2({
      canvas: handle.canvas,
      width: EXPORT_WIDTH,
      height: EXPORT_HEIGHT,
      durationMs,
      drive,
    });

    setState('exporting');
    if (result.ok) {
      await publishShareBlob(result, `dtached-${player.firstName ?? 'card'}`);
    } else {
      console.warn('[share] export failed:', result.reason);
    }

    setState('done');
    setExportMounted(false);
    setTimeout(() => setState('idle'), 1500);
  }, [durationMs, player, state]);

  const busy = state === 'playing' || state === 'exporting';

  return (
    <>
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

      <ExportCanvas ref={exportRef} player={player} tier={tier} enabled={exportMounted} />
    </>
  );
}
