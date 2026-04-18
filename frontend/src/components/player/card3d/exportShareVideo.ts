/**
 * Share-video export — v2.
 *
 * Primary path is `recordShareAnimationV2`, which produces a 1080×1522 MP4 with
 * baked AAC audio via WebCodecs. If the browser doesn't support WebCodecs, it
 * falls through to MediaRecorder MP4, then MediaRecorder WebM. The fallback
 * paths are silent (the Tone.js soundtrack is only baked in on the WebCodecs
 * path; wiring it into MediaRecorder would require a MediaStreamAudioDestination
 * and live realtime playback, which is out of scope for v2).
 *
 * The legacy `recordShareAnimation` entry point is kept for the existing
 * `ShareButton` codepath until that migrates to v2.
 */

import { encodeCanvasToMp4, isWebCodecsSupported, UnsupportedError } from './videoEncoder';

// ─── v2 entry point ──────────────────────────────────────────────────────────

export interface ShareExportV2Options {
  /** 1080×1522 sibling canvas provided by ExportCanvas. */
  canvas: HTMLCanvasElement;
  width: number;
  height: number;
  /** Total clip duration in milliseconds. Must match the share animation. */
  durationMs: number;
  /** Optional progress callback, 0..1. */
  onProgress?: (p: number) => void;
  /**
   * Runs the visual animation. The encoder captures frames off `canvas` at
   * 30 fps for the full `durationMs`, whether or not `drive` has resolved.
   * Supplied by ShareButton as `() => playShareAnimation(mesh, {...})`.
   */
  drive: () => Promise<void>;
}

export interface ShareExportResult {
  ok: boolean;
  reason?: string;
  blob?: Blob;
  mimeType?: 'video/mp4' | 'video/webm';
  /** Which path produced the blob — useful for telemetry + extension choice. */
  via?: 'webcodecs-mp4' | 'mediarecorder-mp4' | 'mediarecorder-webm';
}

/**
 * Tiered export: WebCodecs MP4 → MediaRecorder MP4 → MediaRecorder WebM.
 * Returns `{ ok: false, reason }` only when every path has failed.
 */
export async function recordShareAnimationV2(
  opts: ShareExportV2Options,
): Promise<ShareExportResult> {
  const { canvas, width, height, durationMs, onProgress, drive } = opts;

  // ── Tier 1: WebCodecs + mp4-muxer (full quality, baked soundtrack) ──
  if (isWebCodecsSupported()) {
    try {
      const { blob, mimeType } = await encodeCanvasToMp4({
        canvas,
        width,
        height,
        durationMs,
        onProgress,
        drive,
      });
      return { ok: true, blob, mimeType, via: 'webcodecs-mp4' };
    } catch (err) {
      if (!(err instanceof UnsupportedError)) {
        // Hard failure — bubble up so the UI can surface it.
        console.warn('[share-export] webcodecs path failed, falling back:', err);
      }
      // Otherwise fall through to MediaRecorder.
    }
  }

  // ── Tier 2 / 3: MediaRecorder (silent) ──
  // These paths don't know about the Tone.js soundtrack; they just record
  // whatever is rasterized on the canvas for the duration of `drive()`.
  const drivePromise = drive();
  const mediaResult = await recordCanvasWithMediaRecorder({
    canvas,
    durationMs,
    onProgress,
  });
  await drivePromise.catch(() => {});

  onProgress?.(1);
  return mediaResult;
}

// ─── MediaRecorder helper (shared by v2 fallback + legacy entry point) ──────

interface MediaRecorderOptions {
  canvas: HTMLCanvasElement;
  durationMs: number;
  fps?: number;
  onProgress?: (p: number) => void;
}

async function recordCanvasWithMediaRecorder(
  opts: MediaRecorderOptions,
): Promise<ShareExportResult> {
  const { canvas, durationMs, fps = 30, onProgress } = opts;

  type CanvasWithStream = HTMLCanvasElement & {
    captureStream?: (fps: number) => MediaStream;
  };
  const cs = (canvas as CanvasWithStream).captureStream;
  if (typeof cs !== 'function') {
    return { ok: false, reason: 'captureStream-unsupported' };
  }
  if (typeof MediaRecorder === 'undefined') {
    return { ok: false, reason: 'MediaRecorder-unsupported' };
  }

  // Try MP4 first (Safari emits H.264 MP4 out of MediaRecorder on newer
  // versions); fall through to WebM everywhere else.
  const candidates: Array<{ mime: string; via: ShareExportResult['via'] }> = [
    { mime: 'video/mp4;codecs=avc1', via: 'mediarecorder-mp4' },
    { mime: 'video/mp4', via: 'mediarecorder-mp4' },
    { mime: 'video/webm;codecs=vp9', via: 'mediarecorder-webm' },
    { mime: 'video/webm;codecs=vp8', via: 'mediarecorder-webm' },
    { mime: 'video/webm', via: 'mediarecorder-webm' },
  ];
  const picked = candidates.find((c) => MediaRecorder.isTypeSupported(c.mime));
  if (!picked) return { ok: false, reason: 'no-supported-mime' };

  try {
    const stream = cs.call(canvas, fps);
    const chunks: Blob[] = [];
    const recorder = new MediaRecorder(stream, { mimeType: picked.mime });

    // Progress ticker — MediaRecorder doesn't expose its own.
    const startWall = performance.now();
    const progressInterval = window.setInterval(() => {
      const p = Math.min(1, (performance.now() - startWall) / durationMs);
      onProgress?.(p);
    }, 100);

    return await new Promise<ShareExportResult>((resolve) => {
      recorder.ondataavailable = (e) => {
        if (e.data.size > 0) chunks.push(e.data);
      };
      recorder.onstop = () => {
        window.clearInterval(progressInterval);
        const outMime: 'video/mp4' | 'video/webm' = picked.mime.startsWith(
          'video/mp4',
        )
          ? 'video/mp4'
          : 'video/webm';
        const blob = new Blob(chunks, { type: outMime });
        stream.getTracks().forEach((t) => t.stop());
        resolve({ ok: true, blob, mimeType: outMime, via: picked.via });
      };
      recorder.onerror = (ev) => {
        window.clearInterval(progressInterval);
        stream.getTracks().forEach((t) => t.stop());
        resolve({
          ok: false,
          reason: `recorder-error: ${String(
            (ev as ErrorEvent).message || ev.type,
          )}`,
        });
      };
      recorder.start();
      window.setTimeout(() => {
        if (recorder.state !== 'inactive') recorder.stop();
      }, durationMs + 200);
    });
  } catch (err) {
    return { ok: false, reason: `exception: ${(err as Error).message}` };
  }
}

// ─── Publish helper (download / native share) ───────────────────────────────

export async function publishShareBlob(
  result: ShareExportResult,
  baseFilename = 'dtached-card',
) {
  if (!result.ok || !result.blob) {
    console.warn('[share-export] No blob to publish.', result.reason);
    return { ok: false, reason: result.reason };
  }

  const ext = result.mimeType === 'video/mp4' ? 'mp4' : 'webm';
  const filename = `${baseFilename}.${ext}`;
  const file = new File([result.blob], filename, {
    type: result.mimeType || 'video/mp4',
  });

  type ShareNav = Navigator & { canShare?: (data: ShareData) => boolean };
  const n = navigator as ShareNav;
  if (n.share && n.canShare?.({ files: [file] })) {
    try {
      await n.share({ files: [file], title: 'My Dtached card' });
      return { ok: true };
    } catch (err) {
      // User-cancelled or permission denied — fall through to download.
      console.warn('[share-export] navigator.share rejected.', err);
    }
  }

  const url = URL.createObjectURL(result.blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 2000);
  return { ok: true, downloaded: true };
}

// ─── Legacy v1 entry point (kept for the current ShareButton) ───────────────

export interface ShareExportOptions {
  durationMs: number;
  canvas: HTMLCanvasElement | null;
  fps?: number;
}

/**
 * @deprecated Use `recordShareAnimationV2` with an ExportCanvas-backed sibling
 * canvas. This legacy path records the live interactive canvas and produces a
 * WebM (or MP4 on Safari) with no audio. Remove once ShareButton fully migrates.
 */
export async function recordShareAnimation(
  opts: ShareExportOptions,
): Promise<ShareExportResult> {
  const { canvas, durationMs, fps } = opts;
  if (!canvas) return { ok: false, reason: 'no-canvas' };
  return recordCanvasWithMediaRecorder({ canvas, durationMs, fps });
}
