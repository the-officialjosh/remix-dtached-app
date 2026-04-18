/**
 * useSharePrerender — pre-warms the share-video export so Share is instant.
 *
 * Mounts the hidden ExportCanvas, drives the share animation, and encodes the
 * MP4 blob ahead of any user interaction. When the user clicks Share later,
 * the cached blob is published in the same user-gesture tick (critical for
 * iOS `navigator.share({files})`).
 *
 * Callers render `<ExportCanvas ref={exportRef} enabled={exportMounted} ... />`
 * and wire a Share button to `consume()` — the hook owns the state machine
 * and lifecycle for both the ExportCanvas and the encoding pipeline.
 */

import { useCallback, useEffect, useRef, useState } from 'react';
import type { Player } from '../../../types/player';
import type { CardTier } from './tierConfig';
import { playShareAnimation, SHARE_TIMELINE_DURATION_S } from './useShareAnimation';
import {
  publishShareBlob,
  recordShareAnimationV2,
  type ShareExportResult,
} from './exportShareVideo';
import { EXPORT_WIDTH, EXPORT_HEIGHT, type ExportCanvasHandle } from './ExportCanvas';

export type SharePrerenderStatus =
  | 'idle'
  | 'preparing'
  | 'ready'
  | 'sharing'
  | 'done'
  | 'error';

interface UseSharePrerenderOptions {
  player: Player;
  tier?: CardTier;
  /** Total clip duration in ms. Defaults to the share-animation timeline. */
  durationMs?: number;
  /** Delay after mount before auto-starting the pre-warm. */
  autoStartDelayMs?: number;
  /** Disable auto-start; caller must invoke `prepare()` manually. */
  disabled?: boolean;
}

interface UseSharePrerenderReturn {
  /** Flip to `true` when the ExportCanvas should be mounted. */
  exportMounted: boolean;
  /** Imperative handle ref to wire into ExportCanvas. */
  exportRef: React.RefObject<ExportCanvasHandle | null>;
  status: SharePrerenderStatus;
  /** 0..1 encoding progress. Live during `preparing` + `sharing` (pre-ready). */
  progress: number;
  /** Manually kick off the pre-warm (idempotent). */
  prepare: () => void;
  /**
   * Publish the cached blob. If still rendering, waits for it to finish first.
   * If never started, kicks off the render then publishes.
   */
  consume: (baseFilename?: string) => Promise<void>;
}

const DEFAULT_AUTO_START_MS = 2000;
const HANDLE_WAIT_DEADLINE_MS = 8000;

export function useSharePrerender({
  player,
  durationMs = Math.round(SHARE_TIMELINE_DURATION_S * 1000),
  autoStartDelayMs = DEFAULT_AUTO_START_MS,
  disabled = false,
}: UseSharePrerenderOptions): UseSharePrerenderReturn {
  const [status, setStatus] = useState<SharePrerenderStatus>('idle');
  const [progress, setProgress] = useState(0);
  const [exportMounted, setExportMounted] = useState(false);

  const exportRef = useRef<ExportCanvasHandle | null>(null);
  const renderPromiseRef = useRef<Promise<ShareExportResult | null> | null>(null);
  const resultRef = useRef<ShareExportResult | null>(null);
  const startedRef = useRef(false);

  const run = useCallback(async (): Promise<ShareExportResult | null> => {
    if (renderPromiseRef.current) return renderPromiseRef.current;
    if (resultRef.current) return resultRef.current;
    startedRef.current = true;

    const promise = (async (): Promise<ShareExportResult | null> => {
      setStatus((s) => (s === 'sharing' ? 'sharing' : 'preparing'));
      setExportMounted(true);

      // Wait for ExportCanvas to create its WebGL context + mesh handle.
      const handle = await new Promise<ExportCanvasHandle | null>((resolve) => {
        const deadline = performance.now() + HANDLE_WAIT_DEADLINE_MS;
        const tick = () => {
          const h = exportRef.current;
          if (h?.canvas && h.mesh) return resolve(h);
          if (performance.now() > deadline) return resolve(null);
          requestAnimationFrame(tick);
        };
        requestAnimationFrame(tick);
      });

      if (!handle) {
        console.warn('[share-prerender] ExportCanvas did not initialise in time');
        setExportMounted(false);
        setStatus('error');
        startedRef.current = false;
        return null;
      }

      const drive = () =>
        playShareAnimation(handle.mesh, {
          onProgress: (p) => handle.setFireworksProgress(p),
        });

      const result = await recordShareAnimationV2({
        canvas: handle.canvas!,
        width: EXPORT_WIDTH,
        height: EXPORT_HEIGHT,
        durationMs,
        onProgress: (p) => setProgress(p),
        drive,
      });

      resultRef.current = result;
      setExportMounted(false);
      setStatus((s) => {
        if (!result.ok) return 'error';
        // Don't clobber 'sharing' — the click path owns that transition.
        return s === 'sharing' ? 'sharing' : 'ready';
      });
      return result;
    })();

    renderPromiseRef.current = promise;
    return promise;
  }, [durationMs]);

  const prepare = useCallback(() => {
    if (disabled) return;
    void run();
  }, [disabled, run]);

  // Auto-start on first user interaction, guarded by visibility + Data-Saver.
  //
  // We used to fire this on a mount timeout, but that runs outside any user
  // gesture — which means AudioContext never actually resumes on iOS Safari
  // (resume() promise resolves, state stays 'suspended') and gets suspended by
  // the autoplay policy on desktop Chrome. The encode ran but the audio track
  // was silent. Gating on first interaction lets us synchronously unlock audio
  // inside the gesture, and the encode's internal AudioContext then runs.
  useEffect(() => {
    if (disabled) return;
    if (typeof document === 'undefined') return;
    type ConnWithSaveData = { saveData?: boolean };
    const conn = (navigator as Navigator & { connection?: ConnWithSaveData })
      .connection;
    if (conn?.saveData) return;

    let fired = false;
    const handler = () => {
      if (fired) return;
      fired = true;
      // Synchronously unlock audio inside the user gesture.
      try {
        const AC =
          window.AudioContext ||
          (window as unknown as { webkitAudioContext: typeof AudioContext })
            .webkitAudioContext;
        const ctx = new AC();
        void ctx.resume();
        const buf = ctx.createBuffer(1, 1, 22050);
        const src = ctx.createBufferSource();
        src.buffer = buf;
        src.connect(ctx.destination);
        src.start(0);
        window.setTimeout(() => void ctx.close(), 500);
      } catch {
        // best-effort — if unlock fails we still try the encode
      }
      // Give the page a beat to settle before pinning the GPU + encoder.
      window.setTimeout(() => {
        if (startedRef.current) return;
        if (document.visibilityState && document.visibilityState !== 'visible') return;
        void run();
      }, autoStartDelayMs);

      document.removeEventListener('pointerdown', handler);
      document.removeEventListener('touchstart', handler);
      document.removeEventListener('keydown', handler);
    };

    document.addEventListener('pointerdown', handler, { passive: true });
    document.addEventListener('touchstart', handler, { passive: true });
    document.addEventListener('keydown', handler);

    return () => {
      document.removeEventListener('pointerdown', handler);
      document.removeEventListener('touchstart', handler);
      document.removeEventListener('keydown', handler);
    };
  }, [autoStartDelayMs, disabled, run]);

  const consume = useCallback(
    async (baseFilename?: string) => {
      setStatus('sharing');
      const name = baseFilename ?? `dtached-${player.firstName ?? 'card'}`;

      let result = resultRef.current;
      if (!result) {
        result = await run();
      }

      if (!result?.ok) {
        setStatus('error');
        return;
      }

      await publishShareBlob(result, name);
      setStatus('done');
      window.setTimeout(() => {
        setStatus('ready');
      }, 1500);
    },
    [player.firstName, run],
  );

  return { exportMounted, exportRef, status, progress, prepare, consume };
}
