/**
 * Share-video v2 soundtrack — Tone.js graph factory.
 *
 * The same graph is used for both export paths:
 *   - Offline (WebCodecs):   via `Tone.Offline(cb, 15)` → AudioBuffer → AudioEncoder
 *   - Realtime (MediaRecorder): connect `output` to a MediaStreamDestinationNode
 *                               and DO NOT route anywhere near the live speakers.
 *
 * `tone` is a ~150 KB gzipped dependency, so the factory lazy-imports the
 * package the first time it's called. Users who never tap Share never pay.
 */

// Narrow subset of the runtime `tone` module — avoids `any` while keeping the
// call sites legible. We use `unknown` at the module boundary and cast once.
type ToneNode = { connect: (dest: unknown) => ToneNode; dispose: () => void };
type ToneGainNode = ToneNode & { gain: { value: number; rampTo: (v: number, t: number) => void } };

export interface ShareSoundtrack {
  /**
   * Master output node. Caller connects this to:
   *   - `Tone.getDestination()` inside a `Tone.Offline(...)` callback, or
   *   - a `MediaStreamDestinationNode` (via `output.connect(streamDest)`)
   *     for the MediaRecorder fallback path.
   */
  output: ToneGainNode;
  /**
   * Programs every scheduled event on the Transport. Caller is responsible
   * for starting the Transport (`transport.start(startTime)`) after this.
   */
  scheduleAll: (startTime?: number) => void;
  /** Disconnect & free all nodes. */
  dispose: () => void;
}

/**
 * Build the soundtrack graph using whatever Tone context is currently active.
 *
 * MUST be called inside a `Tone.Offline(cb, 15)` callback for the offline
 * render path (so the synths use the OfflineAudioContext), or on the main
 * thread for the realtime MediaRecorder path.
 */
export async function buildShareSoundtrack(): Promise<ShareSoundtrack> {
  const Tone = (await import('tone')) as unknown as ToneModule;

  // ── Master bus: all voices fan in here at -6 dB ─────────────────────────
  const master = new Tone.Gain(0.5);

  // Bus-level reverb for pad + bell + sparkle. Kick/riser stay dry.
  const reverb = new Tone.Reverb({ decay: 3, preDelay: 0.02, wet: 0.38 });
  reverb.connect(master);

  // ── Voice 1: noise riser (tense sweep under the spin) ───────────────────
  const riser = new Tone.NoiseSynth({
    noise: { type: 'white' },
    envelope: { attack: 3.6, decay: 0.5, sustain: 0, release: 0.2 },
  });
  const riserFilter = new Tone.AutoFilter({
    frequency: 0.5,
    baseFrequency: 200,
    octaves: 5, // 200 Hz → 6.4 kHz
    wet: 1,
  }).start();
  const riserGain = new Tone.Gain(0.22);
  riser.connect(riserFilter);
  riserFilter.connect(riserGain);
  riserGain.connect(master);

  // ── Voice 2: pad (warm bed) ─────────────────────────────────────────────
  const pad = new Tone.PolySynth(Tone.FMSynth, {
    harmonicity: 2,
    modulationIndex: 3,
    envelope: { attack: 2.4, decay: 1, sustain: 0.7, release: 3 },
    modulationEnvelope: { attack: 2, decay: 0.5, sustain: 0.3, release: 3 },
  });
  const padGain = new Tone.Gain(0.35);
  pad.connect(padGain);
  padGain.connect(reverb);

  // ── Voice 3: bell (shine moment at 5.6s) ────────────────────────────────
  // One MetalSynth per chord tone — MetalSynth is monophonic, so a layered
  // chord on a single instance produces overlapping envelope automation and
  // AudioParam setValueAtTime throws "Start time must be strictly greater".
  const bellOpts = {
    harmonicity: 3.1,
    modulationIndex: 16,
    resonance: 4000,
    octaves: 1.5,
    envelope: { attack: 0.001, decay: 1.4, release: 0.4 },
  };
  const bells = [
    new Tone.MetalSynth(bellOpts),
    new Tone.MetalSynth(bellOpts),
    new Tone.MetalSynth(bellOpts),
  ];
  const bellGain = new Tone.Gain(0.28);
  bells.forEach((b) => b.connect(bellGain));
  bellGain.connect(reverb);

  // ── Voice 4: kick (percussive pop on each firework burst) ───────────────
  // Two MembraneSynth instances so the layered hits at t=12.0 don't collide
  // on the same monophonic envelope.
  const kickOpts = {
    pitchDecay: 0.03,
    octaves: 6,
    envelope: { attack: 0.001, decay: 0.5, sustain: 0, release: 0.35 },
  };
  const kickA = new Tone.MembraneSynth(kickOpts);
  const kickB = new Tone.MembraneSynth(kickOpts);
  const kickGain = new Tone.Gain(0.55);
  kickA.connect(kickGain);
  kickB.connect(kickGain);
  kickGain.connect(master);

  // ── Voice 5: sparkle (plucked arpeggio during hold) ─────────────────────
  const sparkle = new Tone.PluckSynth({
    attackNoise: 0.8,
    dampening: 5200,
    resonance: 0.92,
  });
  const sparkleGain = new Tone.Gain(0.26);
  sparkle.connect(sparkleGain);
  sparkleGain.connect(reverb);

  // ── Scheduling ──────────────────────────────────────────────────────────
  const scheduleAll = (startTime = 0) => {
    const transport = Tone.getTransport();
    const t = (s: number) => startTime + s;

    // Pad bed — sustained C2 for the full clip.
    transport.scheduleOnce((time) => {
      pad.triggerAttackRelease('C2', 13.5, time);
    }, t(0));

    // Riser — one long attack, starts at 0.8s, peaks near 4.6s.
    transport.scheduleOnce((time) => {
      riser.triggerAttackRelease(3.6, time);
    }, t(0.8));

    // Bell chord at 5.6s — one MetalSynth per tone.
    transport.scheduleOnce((time) => {
      bells[0].triggerAttackRelease('C6', '2n', time, 0.9);
      bells[1].triggerAttackRelease('G6', '2n', time + 0.01, 0.7);
      bells[2].triggerAttackRelease('E7', '2n', time + 0.02, 0.5);
    }, t(5.6));

    // Kick hits on firework bursts. `layered` hits use kickB so the two
    // overlapping triggers at t=12.0 don't stack on the same envelope.
    const kicks: Array<[number, string, number, 'A' | 'B']> = [
      [6.4, 'C2', 0.95, 'A'],
      [8.2, 'G1', 0.9, 'A'],
      [10.6, 'E2', 0.92, 'A'],
      [12.0, 'C2', 1.0, 'A'],
      [12.0, 'A2', 0.6, 'B'], // layered
      [13.2, 'G2', 0.6, 'A'],
    ];
    for (const [s, note, vel, voice] of kicks) {
      const target = voice === 'B' ? kickB : kickA;
      transport.scheduleOnce((time) => {
        target.triggerAttackRelease(note, '16n', time, vel);
      }, t(s));
    }

    // Sparkle arpeggio — C5 pentatonic up-down, 16th notes, 6.4s → 14s.
    const scale = ['C5', 'D5', 'E5', 'G5', 'A5', 'C6', 'A5', 'G5', 'E5', 'D5'];
    const totalSteps = Math.floor((14.0 - 6.4) / 0.125); // 60 sixteenths at 120 bpm default
    for (let i = 0; i < totalSteps; i++) {
      const s = 6.4 + i * 0.125;
      const note = scale[i % scale.length];
      // Fade out gently through the final 2 seconds.
      const fadeStart = 12.0;
      const atten = s < fadeStart ? 1 : Math.max(0, 1 - (s - fadeStart) / 2);
      transport.scheduleOnce((time) => {
        sparkle.triggerAttackRelease(note, '32n', time, 0.55 * atten);
      }, t(s));
    }
  };

  const dispose = () => {
    try {
      riser.dispose();
      riserFilter.dispose();
      riserGain.dispose();
      pad.dispose();
      padGain.dispose();
      bells.forEach((b) => b.dispose());
      bellGain.dispose();
      kickA.dispose();
      kickB.dispose();
      kickGain.dispose();
      sparkle.dispose();
      sparkleGain.dispose();
      reverb.dispose();
      master.dispose();
    } catch {
      // Nodes may already be disposed by Tone.Offline teardown — swallow.
    }
  };

  return { output: master, scheduleAll, dispose };
}

// ─── Offline-render helper ────────────────────────────────────────────────────

/**
 * Render the soundtrack to an `AudioBuffer` faster-than-realtime.
 * Used by the WebCodecs encoder path.
 */
export async function renderShareSoundtrackOffline(durationSec = 15): Promise<AudioBuffer> {
  const Tone = (await import('tone')) as unknown as ToneModule;
  const buffer = await Tone.Offline(async ({ transport }) => {
    const { output, scheduleAll } = await buildShareSoundtrack();
    // Inside Offline, route the master to the offline destination.
    output.connect(Tone.getDestination());
    scheduleAll(0);
    transport.start(0);
  }, durationSec);
  // `Tone.Offline` returns a `Tone.ToneAudioBuffer` wrapper — unwrap.
  type WithGet = { get: () => AudioBuffer };
  return (buffer as unknown as WithGet).get();
}

// ─── Minimal Tone module type — keeps imports typed without pulling @types ────
interface ToneModule {
  Gain: new (v?: number) => ToneGainNode;
  Reverb: new (opts: Record<string, unknown>) => ToneNode;
  NoiseSynth: new (opts: Record<string, unknown>) => ToneNode & {
    triggerAttackRelease: (duration: number | string, time?: number, velocity?: number) => void;
  };
  AutoFilter: new (opts: Record<string, unknown>) => ToneNode & { start: () => ToneNode };
  PolySynth: new (voice: unknown, opts: Record<string, unknown>) => ToneNode & {
    triggerAttackRelease: (note: string | string[], dur: number | string, time?: number, vel?: number) => void;
  };
  FMSynth: unknown;
  MetalSynth: new (opts: Record<string, unknown>) => ToneNode & {
    triggerAttackRelease: (note: string, dur: number | string, time?: number, vel?: number) => void;
  };
  MembraneSynth: new (opts: Record<string, unknown>) => ToneNode & {
    triggerAttackRelease: (note: string, dur: number | string, time?: number, vel?: number) => void;
  };
  PluckSynth: new (opts: Record<string, unknown>) => ToneNode & {
    triggerAttackRelease: (note: string, dur: number | string, time?: number, vel?: number) => void;
  };
  getTransport: () => {
    start: (time?: number) => void;
    stop: (time?: number) => void;
    scheduleOnce: (cb: (time: number) => void, when: number | string) => number;
    cancel: (time?: number) => void;
  };
  getContext: () => { createMediaStreamDestination: () => MediaStreamAudioDestinationNode };
  getDestination: () => ToneNode;
  now: () => number;
  Offline: (
    cb: (ctx: { transport: { start: (t?: number) => void } }) => void | Promise<void>,
    duration: number,
  ) => Promise<AudioBuffer>;
}
