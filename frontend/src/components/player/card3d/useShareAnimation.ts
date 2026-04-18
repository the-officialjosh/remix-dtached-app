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
 *   4. Shine pulse via glare shader uIntensity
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
    const glareShader = mesh?.glareShader;
    if (!group || !glareShader) {
      options.onComplete?.();
      resolve();
      return;
    }

    const restIntensity = glareShader.uniforms.uIntensity.value as number;
    const pulse = { v: restIntensity };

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
        pulse,
        {
          v: 3.4,
          duration: 0.45,
          ease: 'power2.in',
          onUpdate: () => {
            glareShader.uniforms.uIntensity.value = pulse.v;
          },
        },
        '-=1.2',
      )
      .to(
        pulse,
        {
          v: restIntensity,
          duration: 0.6,
          ease: 'power2.out',
          onUpdate: () => {
            glareShader.uniforms.uIntensity.value = pulse.v;
          },
        },
        '>',
      )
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
