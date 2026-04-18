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
 *   4. Shine / foil pulse via shader uniform
 *   5. Hero pose settle
 *   6. Hold
 *
 * Returns a promise that resolves after step 6.
 */
export function playShareAnimation(
  mesh: CardMeshHandle | null,
  options: ShareTimelineOptions = {},
): Promise<void> {
  return new Promise((resolve) => {
    const group = mesh?.group;
    const shader = mesh?.shader;
    if (!group || !shader) {
      options.onComplete?.();
      resolve();
      return;
    }

    const restFoil = shader.uniforms.uFoilRest.value as number;
    const pulse = { v: restFoil };
    const band = { v: 2.0 };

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

    // Reset rotation, scale down slightly — "stage" frame
    tl.to(group.rotation, { x: 0, y: 0, duration: 0.5 }, 0)
      .to(group.scale, { x: 0.78, y: 0.78, z: 0.78, duration: 0.5 }, 0)
      // Intro hold
      .to({}, { duration: 0.25 }, '>')
      // Controlled spin
      .to(group.rotation, { y: Math.PI * 2, duration: 1.6, ease: 'power2.inOut' }, '>')
      // Shine pulse — overlap with mid-spin
      .to(
        pulse,
        {
          v: 0.9,
          duration: 0.4,
          ease: 'power2.in',
          onUpdate: () => {
            shader.uniforms.uFoilRest.value = pulse.v;
          },
        },
        '-=1.2',
      )
      .to(
        band,
        {
          v: 4.8,
          duration: 0.8,
          ease: 'power2.inOut',
          onUpdate: () => {
            shader.uniforms.uBandFreq.value = band.v;
          },
        },
        '<',
      )
      .to(
        pulse,
        {
          v: restFoil,
          duration: 0.5,
          ease: 'power2.out',
          onUpdate: () => {
            shader.uniforms.uFoilRest.value = pulse.v;
          },
        },
        '>',
      )
      .to(
        band,
        {
          v: 2.0,
          duration: 0.4,
          onUpdate: () => {
            shader.uniforms.uBandFreq.value = band.v;
          },
        },
        '<',
      )
      // Hero pose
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
      // Hold
      .to({}, { duration: 0.8 })
      // Restore
      .to(group.rotation, { x: restoreRotX, y: restoreRotY, duration: 0.5 })
      .to(
        group.scale,
        { x: restoreScale, y: restoreScale, z: restoreScale, duration: 0.5 },
        '<',
      );
  });
}
