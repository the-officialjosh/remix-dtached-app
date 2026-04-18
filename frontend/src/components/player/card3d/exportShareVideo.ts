/**
 * Phase 2 stub for exporting the share animation as a portrait video.
 *
 * Real flow (Phase 2):
 *   - Resize or letterbox the WebGL canvas to portrait aspect (e.g. 1080×1920)
 *   - canvas.captureStream(fps) → MediaStream
 *   - MediaRecorder with mimeType video/webm;codecs=vp9 (fallback video/mp4)
 *   - Feed blob into navigator.share({ files: [File] }) when supported
 *   - Otherwise provide a download link
 *
 * This stub attempts a best-effort capture if the browser supports both
 * captureStream + MediaRecorder. If unsupported, it returns
 * { ok: false, reason } instead of faking success.
 */

export interface ShareExportResult {
  ok: boolean;
  reason?: string;
  blob?: Blob;
  mimeType?: string;
}

export interface ShareExportOptions {
  /** Duration of the share animation in ms — used to stop the recorder */
  durationMs: number;
  /** The WebGL canvas element to capture */
  canvas: HTMLCanvasElement | null;
  /** Optional FPS hint (default 30) */
  fps?: number;
}

export async function recordShareAnimation(
  opts: ShareExportOptions,
): Promise<ShareExportResult> {
  const { canvas, durationMs, fps = 30 } = opts;

  if (!canvas) {
    return { ok: false, reason: 'no-canvas' };
  }

  type CanvasWithStream = HTMLCanvasElement & { captureStream?: (fps: number) => MediaStream };
  const cs = (canvas as CanvasWithStream).captureStream;
  if (typeof cs !== 'function') {
    return { ok: false, reason: 'captureStream-unsupported' };
  }

  if (typeof MediaRecorder === 'undefined') {
    return { ok: false, reason: 'MediaRecorder-unsupported' };
  }

  const candidates = [
    'video/webm;codecs=vp9',
    'video/webm;codecs=vp8',
    'video/webm',
    'video/mp4',
  ];
  const mimeType = candidates.find((m) => MediaRecorder.isTypeSupported(m));
  if (!mimeType) {
    return { ok: false, reason: 'no-supported-mime' };
  }

  try {
    const stream = cs.call(canvas, fps);
    const chunks: Blob[] = [];
    const recorder = new MediaRecorder(stream, { mimeType });

    return await new Promise<ShareExportResult>((resolve) => {
      recorder.ondataavailable = (e) => {
        if (e.data.size > 0) chunks.push(e.data);
      };
      recorder.onstop = () => {
        const blob = new Blob(chunks, { type: mimeType });
        stream.getTracks().forEach((t) => t.stop());
        resolve({ ok: true, blob, mimeType });
      };
      recorder.onerror = (ev) => {
        stream.getTracks().forEach((t) => t.stop());
        resolve({ ok: false, reason: `recorder-error: ${String((ev as ErrorEvent).message || ev.type)}` });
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

/**
 * Phase 2 placeholder — tries native share with the blob, falls back to download.
 * Currently logs and resolves; no silent faking.
 */
export async function publishShareBlob(result: ShareExportResult, filename = 'dtached-card.webm') {
  if (!result.ok || !result.blob) {
    console.warn('[share-export] No blob to publish.', result.reason);
    return { ok: false, reason: result.reason };
  }

  const file = new File([result.blob], filename, { type: result.mimeType || 'video/webm' });

  type ShareNav = Navigator & { canShare?: (data: ShareData) => boolean };
  const n = navigator as ShareNav;
  if (n.share && n.canShare?.({ files: [file] })) {
    try {
      await n.share({ files: [file], title: 'My Dtached card' });
      return { ok: true };
    } catch (err) {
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
