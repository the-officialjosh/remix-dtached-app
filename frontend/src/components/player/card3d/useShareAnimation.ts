import { gsap } from 'gsap';
import type { CardMeshHandle } from './CardMesh';

export interface ShareTimelineOptions {
  onComplete?: () => void;
}

/**
 * Staged share animation, GSAP-driven:
 *   1. Intro hold (250 ms)
 *   2. Stage-down to presentation frame
 *   3. Controlled 360° Y-spin
 *   4. Hero pose settle
 *   5. Hold
 *
 * The shine pulse (previously driven by the glare shader's `uIntensity`) has
 * been removed along with the glare mesh. Share video v2 will redesign the
 * shine effect from scratch.
 *
 * Returns a promise that resolves after the final hold.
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

    const tl = gsap.timeline({
      defaults: { duration: 0.6, ease: 'power2.out' },
      onComplete: () => {
        options.onComplete?.();
        resolve();
      },
    });

    tl.to(group.rotation, { x: 0, y: 0, duration: 0.5 }, 0)
      .to(group.scale, { x: 0.78, y: 0.78, z: 0.78, duration: 0.5 }, 0)
      .to({}, { duration: 0.25 }, '>')
      .to(group.rotation, { y: Math.PI * 2, duration: 1.6, ease: 'power2.inOut' }, '>')
      .to(
        group.rotation,
        { x: -0.08, y: restoreRotY + 0.12, duration: 0.5, ease: 'back.out(1.4)' },
        '>',
      )
      .to(
        group.scale,
        { x: 1.08, y: 1.08, z: 1.08, duration: 0.5, ease: 'back.out(1.4)' },
        '<',
      )
      .to({}, { duration: 0.8 })
      .to(group.rotation, { x: restoreRotX, y: restoreRotY, duration: 0.5 })
      .to(
        group.scale,
        { x: restoreScale, y: restoreScale, z: restoreScale, duration: 0.5 },
        '<',
      );
  });
}
