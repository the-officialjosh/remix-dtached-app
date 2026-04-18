/**
 * Share-video export — v2.
 *
 * Primary path is MediaRecorder with the Tone.js soundtrack pre-rendered to an
 * AudioBuffer and piped through a live AudioContext → MediaStreamAudioDestination
 * combined with `canvas.captureStream()`. This produces MP4/H.264+AAC on modern
 * Chrome and iOS Safari with audible audio.
 *
 * WebCodecs was the original primary path but emitted silent audio in practice
 * (on both Chrome and Safari). It's kept as a last-resort fallback only when
 * MediaRecorder isn't usable.
 */

import { encodeCanvasToMp4, isWebCodecsSupported, UnsupportedError } from './videoEncoder';
import { renderShareSoundtrackOffline } from './shareSoundtrack';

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
 * Tiered export: MediaRecorder (with audio) → WebCodecs.
 * Returns `{ ok: false, reason }` only when every path has failed.
 */
export async function recordShareAnimationV2(
  opts: ShareExportV2Options,
): Promise<ShareExportResult> {
  const { canvas, width, height, durationMs, onProgress, drive } = opts;

  // ── Tier 1: MediaRecorder with wired Tone audio ─────────────────────
  // Pre-render the soundtrack offline, then play it through a live
  // AudioContext → MediaStreamAudioDestination combined with the canvas
  // captureStream. This is the path that actually produces audible audio
  // on modern Chrome + iOS Safari.
  let audioBuffer: AudioBuffer | undefined;
  try {
    audioBuffer = await renderShareSoundtrackOffline(durationMs / 1000);
  } catch (err) {
    console.warn('[share-export] offline audio render failed:', err);
  }

  const mediaResult = await recordCanvasWithMediaRecorder({
    canvas,
    durationMs,
    onProgress,
    audioBuffer,
    drive,
  });
  if (mediaResult.ok) {
    onProgress?.(1);
    return mediaResult;
  }
  console.warn('[share-export] mediarecorder path failed, trying webcodecs:', mediaResult.reason);

  // ── Tier 2: WebCodecs (silent in practice; last resort only) ────────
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
        console.warn('[share-export] webcodecs path failed:', err);
      }
    }
  }

  return mediaResult;
}

// ─── MediaRecorder helper (shared by v2 primary + legacy entry point) ───────

interface MediaRecorderOptions {
  canvas: HTMLCanvasElement;
  durationMs: number;
  fps?: number;
  onProgress?: (p: number) => void;
  /**
   * If provided, played through a live AudioContext → MediaStreamAudioDestination
   * and combined with the canvas video track so the MP4/WebM has baked audio.
   */
  audioBuffer?: AudioBuffer;
  /**
   * Optional animation driver. Called once right after `recorder.start()` so
   * the recorded clip begins at animation t=0, synchronised with the audio.
   * If omitted, the caller is responsible for driving the canvas externally.
   */
  drive?: () => Promise<void>;
}

async function recordCanvasWithMediaRecorder(
  opts: MediaRecorderOptions,
): Promise<ShareExportResult> {
  const { canvas, durationMs, fps = 30, onProgress, audioBuffer, drive } = opts;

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
  // versions; Chrome ≥130 also supports it); fall through to WebM.
  const candidates: Array<{ mime: string; via: ShareExportResult['via'] }> = [
    { mime: 'video/mp4;codecs=avc1.42E028,mp4a.40.2', via: 'mediarecorder-mp4' },
    { mime: 'video/mp4;codecs=avc1', via: 'mediarecorder-mp4' },
    { mime: 'video/mp4', via: 'mediarecorder-mp4' },
    { mime: 'video/webm;codecs=vp9,opus', via: 'mediarecorder-webm' },
    { mime: 'video/webm;codecs=vp9', via: 'mediarecorder-webm' },
    { mime: 'video/webm;codecs=vp8,opus', via: 'mediarecorder-webm' },
    { mime: 'video/webm;codecs=vp8', via: 'mediarecorder-webm' },
    { mime: 'video/webm', via: 'mediarecorder-webm' },
  ];
  const picked = candidates.find((c) => MediaRecorder.isTypeSupported(c.mime));
  if (!picked) return { ok: false, reason: 'no-supported-mime' };

  // ── Wire canvas video + (optional) audio into a combined MediaStream ──
  const videoStream = cs.call(canvas, fps);
  let combinedStream: MediaStream = videoStream;
  let audioCtx: AudioContext | null = null;
  let audioSource: AudioBufferSourceNode | null = null;

  if (audioBuffer) {
    try {
      const AC =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext: typeof AudioContext })
          .webkitAudioContext;
      audioCtx = new AC();
      if (audioCtx.state === 'suspended') {
        await audioCtx.resume();
      }
      audioSource = audioCtx.createBufferSource();
      audioSource.buffer = audioBuffer;
      const audioDest = audioCtx.createMediaStreamDestination();
      audioSource.connect(audioDest);
      combinedStream = new MediaStream([
        ...videoStream.getVideoTracks(),
        ...audioDest.stream.getAudioTracks(),
      ]);
    } catch (err) {
      console.warn('[share-export] audio wiring failed, recording silent:', err);
      try {
        audioSource?.disconnect();
      } catch {
        /* ignore */
      }
      try {
        await audioCtx?.close();
      } catch {
        /* ignore */
      }
      audioSource = null;
      audioCtx = null;
      combinedStream = videoStream;
    }
  }

  try {
    const chunks: Blob[] = [];
    const recorder = new MediaRecorder(combinedStream, {
      mimeType: picked.mime,
      videoBitsPerSecond: 8_000_000,
      audioBitsPerSecond: 128_000,
    });

    const startWall = performance.now();
    const progressInterval = window.setInterval(() => {
      const p = Math.min(1, (performance.now() - startWall) / durationMs);
      onProgress?.(p);
    }, 100);

    const cleanup = () => {
      window.clearInterval(progressInterval);
      videoStream.getTracks().forEach((t) => t.stop());
      combinedStream.getTracks().forEach((t) => t.stop());
      try {
        audioSource?.stop();
      } catch {
        /* already stopped */
      }
      try {
        audioSource?.disconnect();
      } catch {
        /* ignore */
      }
      if (audioCtx) void audioCtx.close();
    };

    return await new Promise<ShareExportResult>((resolve) => {
      recorder.ondataavailable = (e) => {
        if (e.data.size > 0) chunks.push(e.data);
      };
      recorder.onstop = () => {
        cleanup();
        const outMime: 'video/mp4' | 'video/webm' = picked.mime.startsWith(
          'video/mp4',
        )
          ? 'video/mp4'
          : 'video/webm';
        const blob = new Blob(chunks, { type: outMime });
        resolve({ ok: true, blob, mimeType: outMime, via: picked.via });
      };
      recorder.onerror = (ev) => {
        cleanup();
        resolve({
          ok: false,
          reason: `recorder-error: ${String(
            (ev as ErrorEvent).message || ev.type,
          )}`,
        });
      };

      recorder.start();
      if (audioSource && audioCtx) {
        try {
          audioSource.start(audioCtx.currentTime);
        } catch (err) {
          console.warn('[share-export] audio start failed:', err);
        }
      }
      // Drive the animation now so the recorded frames align with t=0.
      const drivePromise = drive?.().catch(() => {});

      window.setTimeout(() => {
        if (recorder.state !== 'inactive') recorder.stop();
      }, durationMs + 200);

      // Swallow drive errors once it settles (recorder is already timed).
      void drivePromise;
    });
  } catch (err) {
    try {
      audioSource?.disconnect();
    } catch {
      /* ignore */
    }
    if (audioCtx) void audioCtx.close();
    videoStream.getTracks().forEach((t) => t.stop());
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
