/**
 * Fireworks — fullscreen ShaderToy-style fragment shader used only inside the
 * share-video ExportCanvas. Renders a billboard plane behind the card with an
 * additive-blended GLSL fireworks effect driven by `progress` (0..1).
 *
 * Public props (`enabled`, `progress`, `seed`) are preserved so ExportCanvas
 * continues to drive emission exactly as before.
 */

import { useEffect, useMemo } from 'react';
import * as THREE from 'three';
import { useFrame } from '@react-three/fiber';

export interface FireworksProps {
  /** When false, the plane is fully unmounted. */
  enabled: boolean;
  /**
   * Animation progress 0..1, mapped linearly to shader `iTime` across
   * `SHADER_DURATION_S`. Reset to 0 to restart the sequence.
   */
  progress: number;
  /** Optional seed — shifts the shader start time so bursts vary per run. */
  seed?: number;
}

/** iTime range spanned by progress 0..1. Matches the 15 s share-video timeline. */
const SHADER_DURATION_S = 15;

/** Export canvas pixel dimensions — kept in sync with ExportCanvas. */
const EXPORT_WIDTH = 1080;
const EXPORT_HEIGHT = 1522;

/** Plane sits behind the card (z=0) and is oversized to cover the frustum. */
const PLANE_Z = -1.8;
const PLANE_W = 7;
const PLANE_H = 10;

const VERT = /* glsl */ `
varying vec2 vUv;
void main() {
  vUv = uv;
  gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
}
`;

const FRAG = /* glsl */ `
precision highp float;

#define NUM_EXPLOSIONS 5.
#define NUM_PARTICLES 75.

uniform float iTime;
uniform vec2 iResolution;
varying vec2 vUv;

vec2 Hash12(float t){
  float x = fract(sin(t*674.3)*453.2);
  float y = fract(sin((t+x)*714.3)*263.2);
  return vec2(x, y);
}

vec2 Hash12_Polar(float t){
  float p_Angle = fract(sin(t*674.3)*453.2)*6.2832;
  float p_Dist = fract(sin((t+p_Angle)*714.3)*263.2);
  return vec2(sin(p_Angle), cos(p_Angle))*p_Dist;
}

float Explosion(vec2 uv, float t){
  float sparks = 0.;
  for(float i = 0.; i<NUM_PARTICLES; i++){
    vec2 dir = Hash12_Polar(i+1.)*.5;
    float dist = length(uv - dir*t);
    float brightness = mix(.0005, .0005, smoothstep(.05, 0., t));
    brightness *= sin(t*20. + i)*.5 + .5;
    brightness *= smoothstep(1., .6, t);
    sparks += brightness / dist;
  }
  return sparks;
}

void main() {
  vec2 fragCoord = vUv * iResolution;
  vec2 uv = (fragCoord - .5 * iResolution) / iResolution.y;

  vec3 col = vec3(0);
  for(float i = 0.; i<NUM_EXPLOSIONS; i++){
    float t = iTime + i / NUM_EXPLOSIONS;
    float ft = floor(t);
    vec3 color = sin(4. * vec3(.34, .54, .43) * ft) * .25 + .75;
    vec2 offset = Hash12(i + 1. + ft) - .5;
    offset *= vec2(1.77, 1.);
    col += Explosion(uv - offset, fract(t)) * color;
  }
  col *= 2.;
  // Additive blending ignores alpha, but set it to luminance so the effect
  // composites cleanly if the blend mode ever changes.
  float lum = clamp(max(max(col.r, col.g), col.b), 0., 1.);
  gl_FragColor = vec4(col, lum);
}
`;

export function Fireworks({ enabled, progress, seed }: FireworksProps) {
  // Stable per-mount time offset so consecutive exports don't replay the
  // identical RNG sequence.
  const seedOffset = useMemo(() => {
    const s = typeof seed === 'number' ? seed : Math.floor(Math.random() * 1e9);
    return (s % 997) / 100; // ~0..10 seconds of phase offset
  }, [seed]);

  const material = useMemo(
    () =>
      new THREE.ShaderMaterial({
        vertexShader: VERT,
        fragmentShader: FRAG,
        uniforms: {
          iTime: { value: 0 },
          iResolution: { value: new THREE.Vector2(EXPORT_WIDTH, EXPORT_HEIGHT) },
        },
        transparent: true,
        depthWrite: false,
        depthTest: false,
        blending: THREE.AdditiveBlending,
      }),
    [],
  );

  useEffect(() => {
    return () => material.dispose();
  }, [material]);

  useFrame(() => {
    if (!enabled) return;
    material.uniforms.iTime.value = progress * SHADER_DURATION_S + seedOffset;
  });

  if (!enabled) return null;

  return (
    <mesh position={[0, 0, PLANE_Z]} renderOrder={-1}>
      <planeGeometry args={[PLANE_W, PLANE_H]} />
      <primitive object={material} attach="material" />
    </mesh>
  );
}
