import { gsap } from 'gsap';
import type { CardMeshHandle } from './CardMesh';

export interface ShareTimelineOptions {
  onComplete?: () => void;
  /**
   * Called on every RAF tick with `elapsed / TOTAL_DURATION` in [0,1].
   * Consumed by Fireworks so bursts fire in lockstep with the wallclock
   * timeline (and, by extension, the soundtrack kicks scheduled at fixed
   * seconds-offset by shareSoundtrack.ts).
   */
  onProgress?: (p: number) => void;
}

/** Full share-video v2 duration in seconds. Kept in sync with the soundtrack. */
export const SHARE_TIMELINE_DURATION_S = 15.0;

/**
 * Share-video v2 timeline — 15 seconds end-to-end.
 *
 * Beats:
 *   0.00–0.75  stage-down (reset rotation, scale to 0.78)
 *   0.75–1.00  settle hold
 *   1.00–4.50  slow 360° Y-spin (power2.inOut)
 *   4.50–6.40  present-front pause with subtle push-forward
 *   6.40–9.00  hero lift (scale 1.10, slight tilt) — aligns with first kick + sparkle onset
 *   9.00–12.50 celebratory hold with gentle oscillation — fireworks peak here
 *   12.50–14.00 settle back to rest pose
 *   14.00–15.00 tail hold
 *
 * Fireworks bursts fire at progress thresholds that (after mapping back to
 * wallclock seconds at 15 s total) coincide with the kick pattern in
 * shareSoundtrack.ts (6.4 / 8.2 / 10.6 / 12.0 / 13.2 s).
 */
export function playShareAnimation(
  mesh: CardMeshHandle | null,
  options: ShareTimelineOptions = {},
): Promise<void> {
  return new Promise((resolve) => {
    const group = mesh?.group;
    if (!group) {
      options.onComplete?.();
      resolve();
      return;
    }

    const restoreRotX = group.rotation.x;
    const restoreRotY = group.rotation.y;
    const restoreScale = group.scale.x;

    // Wallclock-driven progress — decoupled from the GSAP timeline's internal
    // easings so fireworks + soundtrack stay locked to real seconds.
    const startWall = performance.now();
    let rafHandle: number | null = null;
    const tickProgress = () => {
      const elapsed = (performance.now() - startWall) / 1000;
      const p = Math.max(0, Math.min(1, elapsed / SHARE_TIMELINE_DURATION_S));
      options.onProgress?.(p);
      if (elapsed < SHARE_TIMELINE_DURATION_S) {
        rafHandle = requestAnimationFrame(tickProgress);
      }
    };
    rafHandle = requestAnimationFrame(tickProgress);

    const finish = () => {
      if (rafHandle !== null) cancelAnimationFrame(rafHandle);
      options.onProgress?.(1);
      options.onComplete?.();
      resolve();
    };

    const tl = gsap.timeline({
      defaults: { duration: 0.6, ease: 'power2.out' },
      onComplete: finish,
    });

    // 0.00–0.75 : stage-down
    tl.to(group.rotation, { x: 0, y: 0, duration: 0.75 }, 0).to(
      group.scale,
      { x: 0.78, y: 0.78, z: 0.78, duration: 0.75 },
      0,
    );

    // 0.75–1.00 : settle hold
    tl.to({}, { duration: 0.25 }, 0.75);

    // 1.00–4.50 : slow 360° Y-spin
    tl.to(
      group.rotation,
      { y: Math.PI * 2, duration: 3.5, ease: 'power2.inOut' },
      1.0,
    );

    // 4.50–6.40 : present-front pause with subtle push-forward
    tl.to(
      group.scale,
      { x: 0.84, y: 0.84, z: 0.84, duration: 1.9, ease: 'power1.inOut' },
      4.5,
    );

    // 6.40–9.00 : hero lift — scale up + slight top-back tilt
    tl.to(
      group.rotation,
      { x: -0.09, y: Math.PI * 2 + 0.12, duration: 2.6, ease: 'back.out(1.3)' },
      6.4,
    ).to(
      group.scale,
      { x: 1.1, y: 1.1, z: 1.1, duration: 2.6, ease: 'back.out(1.3)' },
      6.4,
    );

    // 9.00–12.50 : celebratory hold with tiny oscillation
    tl.to(
      group.rotation,
      { y: Math.PI * 2 + 0.22, duration: 1.75, ease: 'sine.inOut' },
      9.0,
    ).to(
      group.rotation,
      { y: Math.PI * 2 + 0.02, duration: 1.75, ease: 'sine.inOut' },
      10.75,
    );

    // 12.50–14.00 : settle back to rest pose
    tl.to(
      group.rotation,
      { x: restoreRotX, y: restoreRotY, duration: 1.5, ease: 'power2.inOut' },
      12.5,
    ).to(
      group.scale,
      {
        x: restoreScale,
        y: restoreScale,
        z: restoreScale,
        duration: 1.5,
        ease: 'power2.inOut',
      },
      12.5,
    );

    // 14.00–15.00 : tail hold — keeps the timeline alive until the encoder
    // has captured the full 15 s, even though nothing new is happening.
    tl.to({}, { duration: 1.0 }, 14.0);
  });
}
