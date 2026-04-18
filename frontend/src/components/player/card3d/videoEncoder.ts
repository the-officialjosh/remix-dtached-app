/**
 * WebCodecs + mp4-muxer encoder for the share video v2 export.
 *
 * Produces a 1080×1522 H.264 MP4 with baked AAC audio, deterministically
 * reading frames from a source canvas at a fixed 30 fps cadence and running
 * the Tone.js soundtrack through an OfflineAudioContext in parallel.
 *
 * The caller is responsible for driving the card animation on the source
 * canvas — this module just captures whatever's on screen at each wallclock
 * tick. If the canvas is updated via `useFrame` with `frameloop="always"`,
 * the capture timestamps line up with the visible animation.
 *
 * Unsupported browsers throw `UnsupportedError` so the fallback chain in
 * `exportShareVideo.ts` can pick up the slack.
 */

import { Muxer, ArrayBufferTarget } from 'mp4-muxer';
import { renderShareSoundtrackOffline } from './shareSoundtrack';

// ─── Public API ──────────────────────────────────────────────────────────────

export class UnsupportedError extends Error {
  constructor(public reason: string) {
    super(reason);
    this.name = 'UnsupportedError';
  }
}

export interface EncodeOptions {
  canvas: HTMLCanvasElement;
  /** Output dimensions (usually 1080 × 1522). */
  width: number;
  height: number;
  /** Clip duration in ms. */
  durationMs: number;
  /** Frames per second (default 30). */
  fps?: number;
  /** Optional progress callback, 0..1. */
  onProgress?: (p: number) => void;
  /**
   * Async function that actually plays the card animation. Called once at
   * t=0; the encoder captures frames for `durationMs` regardless of when
   * this resolves.
   */
  drive: () => Promise<void>;
}

export interface EncodeResult {
  blob: Blob;
  mimeType: 'video/mp4';
}

// ─── Availability check ──────────────────────────────────────────────────────

export function isWebCodecsSupported(): boolean {
  return (
    typeof VideoEncoder !== 'undefined' &&
    typeof AudioEncoder !== 'undefined' &&
    typeof VideoFrame !== 'undefined' &&
    typeof AudioData !== 'undefined'
  );
}

// ─── Main encoder ────────────────────────────────────────────────────────────

export async function encodeCanvasToMp4(opts: EncodeOptions): Promise<EncodeResult> {
  if (!isWebCodecsSupported()) {
    throw new UnsupportedError('webcodecs-unsupported');
  }

  const { canvas, width, height, durationMs, onProgress, drive } = opts;
  const fps = opts.fps ?? 30;
  const totalFrames = Math.round((durationMs / 1000) * fps);
  const frameDurationUs = Math.round(1_000_000 / fps);

  // ── Render the soundtrack to an AudioBuffer first (faster than realtime) ──
  const audioBuffer = await renderShareSoundtrackOffline(durationMs / 1000);
  const sampleRate = audioBuffer.sampleRate;
  const numberOfChannels = audioBuffer.numberOfChannels;

  // ── Confirm codec support ────────────────────────────────────────────────
  // H.264 High Profile, Level 4.0. Covers 1080p at 30fps with room to spare.
  const videoCodecCandidates = ['avc1.640028', 'avc1.4d0028', 'avc1.42E028'];
  let videoCodec: string | null = null;
  for (const c of videoCodecCandidates) {
    const support = await VideoEncoder.isConfigSupported({
      codec: c,
      width,
      height,
      bitrate: 8_000_000,
      framerate: fps,
    });
    if (support.supported) {
      videoCodec = c;
      break;
    }
  }
  if (!videoCodec) throw new UnsupportedError('avc-codec-unsupported');

  const audioSupport = await AudioEncoder.isConfigSupported({
    codec: 'mp4a.40.2', // AAC-LC
    numberOfChannels,
    sampleRate,
    bitrate: 128_000,
  });
  if (!audioSupport.supported) throw new UnsupportedError('aac-codec-unsupported');

  // ── Muxer ────────────────────────────────────────────────────────────────
  const muxer = new Muxer({
    target: new ArrayBufferTarget(),
    video: { codec: 'avc', width, height, frameRate: fps },
    audio: { codec: 'aac', numberOfChannels, sampleRate },
    fastStart: 'in-memory',
    firstTimestampBehavior: 'offset',
  });

  // ── Video encoder ────────────────────────────────────────────────────────
  let videoEncoderError: Error | null = null;
  const videoEncoder = new VideoEncoder({
    output: (chunk, meta) => muxer.addVideoChunk(chunk, meta),
    error: (e) => {
      videoEncoderError = e;
    },
  });
  videoEncoder.configure({
    codec: videoCodec,
    width,
    height,
    bitrate: 8_000_000,
    framerate: fps,
  });

  // ── Audio encoder ────────────────────────────────────────────────────────
  let audioEncoderError: Error | null = null;
  const audioEncoder = new AudioEncoder({
    output: (chunk, meta) => muxer.addAudioChunk(chunk, meta),
    error: (e) => {
      audioEncoderError = e;
    },
  });
  audioEncoder.configure({
    codec: 'mp4a.40.2',
    numberOfChannels,
    sampleRate,
    bitrate: 128_000,
  });

  // ── Pump audio synchronously up-front ────────────────────────────────────
  // AudioData frames of 1024 samples each, interleaved f32.
  const AUDIO_FRAME_SAMPLES = 1024;
  const totalSamples = audioBuffer.length;
  const channelData: Float32Array[] = [];
  for (let c = 0; c < numberOfChannels; c++) {
    channelData.push(audioBuffer.getChannelData(c));
  }
  for (let offset = 0; offset < totalSamples; offset += AUDIO_FRAME_SAMPLES) {
    const n = Math.min(AUDIO_FRAME_SAMPLES, totalSamples - offset);
    // Interleave into a single Float32Array.
    const interleaved = new Float32Array(n * numberOfChannels);
    for (let i = 0; i < n; i++) {
      for (let c = 0; c < numberOfChannels; c++) {
        interleaved[i * numberOfChannels + c] = channelData[c][offset + i];
      }
    }
    const ts = Math.round((offset / sampleRate) * 1_000_000);
    const audioData = new AudioData({
      format: 'f32',
      sampleRate,
      numberOfFrames: n,
      numberOfChannels,
      timestamp: ts,
      data: interleaved,
    });
    audioEncoder.encode(audioData);
    audioData.close();
  }

  // ── Drive the animation (non-blocking) ───────────────────────────────────
  const drivePromise = drive();

  // ── Capture video frames at fixed wallclock cadence ──────────────────────
  const startWall = performance.now();
  for (let i = 0; i < totalFrames; i++) {
    const targetMs = (i / fps) * 1000;
    const nowMs = performance.now() - startWall;
    if (nowMs < targetMs) {
      await sleep(targetMs - nowMs);
    }

    if (videoEncoderError) throw videoEncoderError;
    if (audioEncoderError) throw audioEncoderError;

    const frame = new VideoFrame(canvas, {
      timestamp: i * frameDurationUs,
      duration: frameDurationUs,
    });
    const isKeyframe = i % fps === 0; // keyframe every ~1 s
    videoEncoder.encode(frame, { keyFrame: isKeyframe });
    frame.close();

    onProgress?.(i / totalFrames);
  }

  // ── Flush + finalize ─────────────────────────────────────────────────────
  await videoEncoder.flush();
  await audioEncoder.flush();
  videoEncoder.close();
  audioEncoder.close();
  muxer.finalize();

  // Wait for the drive promise to settle (usually already done).
  await drivePromise.catch(() => {});

  onProgress?.(1);

  const buffer = (muxer.target as ArrayBufferTarget).buffer;
  return {
    blob: new Blob([buffer], { type: 'video/mp4' }),
    mimeType: 'video/mp4',
  };
}

// ─── Utils ───────────────────────────────────────────────────────────────────

function sleep(ms: number): Promise<void> {
  return new Promise((r) => setTimeout(r, ms));
}
