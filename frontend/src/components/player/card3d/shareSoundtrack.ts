/**
 * Share-video soundtrack — loads the bundled MP3 and decodes it once.
 *
 * The file lives at `frontend/public/share-soundtrack.mp3` so Vite serves it
 * verbatim at `/share-soundtrack.mp3` without fingerprinting (no churn on every
 * audio swap). Both export paths (MediaRecorder primary, WebCodecs fallback)
 * pull the same `AudioBuffer` and trim it to the timeline duration.
 */

const SOUNDTRACK_URL = '/share-soundtrack.mp3';

let cachedBufferPromise: Promise<AudioBuffer> | null = null;

function getOfflineAudioContext(durationSec: number, sampleRate = 44100): OfflineAudioContext {
  type OACtor = typeof OfflineAudioContext;
  const Ctor: OACtor =
    window.OfflineAudioContext ||
    (window as unknown as { webkitOfflineAudioContext: OACtor }).webkitOfflineAudioContext;
  return new Ctor(2, Math.ceil(durationSec * sampleRate), sampleRate);
}

async function decodeSoundtrack(): Promise<AudioBuffer> {
  const res = await fetch(SOUNDTRACK_URL, { cache: 'force-cache' });
  if (!res.ok) {
    throw new Error(`share-soundtrack fetch failed: HTTP ${res.status}`);
  }
  const bytes = await res.arrayBuffer();

  // Decoding requires an AudioContext. We use a short OfflineAudioContext so we
  // don't have to manage a live ctx lifecycle just for decoding — `decodeAudioData`
  // works on either context type.
  const ctx = getOfflineAudioContext(1);
  return ctx.decodeAudioData(bytes);
}

export function loadShareSoundtrack(): Promise<AudioBuffer> {
  if (!cachedBufferPromise) {
    cachedBufferPromise = decodeSoundtrack().catch((err) => {
      cachedBufferPromise = null;
      throw err;
    });
  }
  return cachedBufferPromise;
}

/**
 * Returns the soundtrack as an `AudioBuffer` clipped to `durationSec`.
 *
 * Callers expect a buffer the exact length of the share-video timeline so the
 * encoder can stamp it onto the captured stream without truncation seams.
 */
export async function getShareAudioBuffer(durationSec: number): Promise<AudioBuffer> {
  const source = await loadShareSoundtrack();
  const targetFrames = Math.ceil(durationSec * source.sampleRate);
  if (source.length === targetFrames) return source;

  const ctx = getOfflineAudioContext(durationSec, source.sampleRate);
  const out = ctx.createBuffer(source.numberOfChannels, targetFrames, source.sampleRate);
  const copyFrames = Math.min(source.length, targetFrames);
  for (let ch = 0; ch < source.numberOfChannels; ch++) {
    const dest = out.getChannelData(ch);
    const src = source.getChannelData(ch);
    dest.set(src.subarray(0, copyFrames));
    // Remaining frames stay zero — silent tail rather than a hard cut artifact.
  }
  return out;
}
