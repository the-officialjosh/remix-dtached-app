/**
 * Fireworks — additive THREE.Points bursts for the share video v2 export.
 *
 * Renders only when `enabled` is true and is entirely gated by the `progress`
 * prop (0..1, typically driven by the share-animation timeline). When progress
 * crosses a burst threshold, a pool slice is re-seeded at a random position in
 * a shallow hemisphere behind the card; points then drift + fade.
 *
 * Designed to be mounted ONLY inside ExportCanvas — the live `PlayerCard3D`
 * never sees fireworks.
 */

import { useEffect, useMemo, useRef } from 'react';
import * as THREE from 'three';
import { useFrame } from '@react-three/fiber';

export interface FireworksProps {
  /** When false, the `useFrame` body short-circuits to zero cost. */
  enabled: boolean;
  /**
   * Animation progress 0..1. Bursts fire when progress crosses thresholds
   * `BURST_THRESHOLDS`. Reset to 0 to re-arm the sequence.
   */
  progress: number;
  /** Optional RNG seed for deterministic playback across runs (default: random). */
  seed?: number;
}

// ─── Config ──────────────────────────────────────────────────────────────────

/**
 * Fraction-of-total-progress at which each burst fires. Aligned with the
 * soundtrack's kick pattern (shareSoundtrack.ts kicks at 6.4 / 8.2 / 10.6 /
 * 12.0 / 13.2 s on a 15 s timeline) so every pop is punched by a kick.
 */
const BURST_THRESHOLDS = [0.427, 0.547, 0.707, 0.8, 0.88] as const;
const MAX_BURSTS = BURST_THRESHOLDS.length;

/** Particles per burst. Keep under 180 so total pool ≤ 540. */
const PARTICLES_PER_BURST = 108;
const POOL_SIZE = MAX_BURSTS * PARTICLES_PER_BURST;

/** Warm festive palette (gold / amber / red / white). */
const PALETTE = [
  new THREE.Color('#ffd76b'),
  new THREE.Color('#ffe79a'),
  new THREE.Color('#ff9d4a'),
  new THREE.Color('#ff4f4f'),
  new THREE.Color('#ffffff'),
];

/** Seconds before a particle fades to 0. */
const PARTICLE_LIFETIME_S = 2.0;
const GRAVITY = -0.55; // y-accel, three.js units per second²
const DRAG = 0.85; // velocity damping per second

// ─── Shaders ─────────────────────────────────────────────────────────────────

const VERT = /* glsl */ `
attribute vec3 aVel;
attribute vec3 aColor;
attribute float aAge;   // seconds since emission; <0 means dormant
attribute float aLife;  // total lifetime

varying vec3 vColor;
varying float vAlpha;

void main() {
  vColor = aColor;
  // aAge < 0 → hide point entirely
  float alive = step(0.0, aAge);
  float t = clamp(aAge / aLife, 0.0, 1.0);
  vAlpha = alive * pow(1.0 - t, 1.8); // fast fade-in (implicit via emission), ease-out fade-out
  vec4 mv = modelViewMatrix * vec4(position, 1.0);
  gl_Position = projectionMatrix * mv;
  // Screen-space point size, tapers as it ages.
  gl_PointSize = alive * mix(26.0, 4.0, t) * (300.0 / -mv.z);
}
`;

const FRAG = /* glsl */ `
precision mediump float;
varying vec3 vColor;
varying float vAlpha;

void main() {
  if (vAlpha <= 0.001) discard;
  // Radial falloff disc.
  vec2 uv = gl_PointCoord - 0.5;
  float r = length(uv);
  float disc = smoothstep(0.5, 0.0, r);
  // Hot white core biased by alpha so fade-out softens the core too.
  vec3 core = mix(vColor, vec3(1.0), pow(disc, 5.0));
  gl_FragColor = vec4(core * vAlpha, disc * vAlpha);
}
`;

// ─── Component ───────────────────────────────────────────────────────────────

export function Fireworks({ enabled, progress, seed }: FireworksProps) {
  const pointsRef = useRef<THREE.Points>(null);
  const lastProgressRef = useRef(progress);
  const firedRef = useRef<boolean[]>(BURST_THRESHOLDS.map(() => false));
  const rngSeedRef = useRef<number>(seed ?? Math.floor(Math.random() * 1e9));

  // Geometry — pre-allocated pool with per-vertex attributes.
  const geometry = useMemo(() => {
    const g = new THREE.BufferGeometry();
    const pos = new Float32Array(POOL_SIZE * 3);
    const vel = new Float32Array(POOL_SIZE * 3);
    const col = new Float32Array(POOL_SIZE * 3);
    const age = new Float32Array(POOL_SIZE);
    const life = new Float32Array(POOL_SIZE);
    age.fill(-1); // all dormant
    for (let i = 0; i < POOL_SIZE; i++) life[i] = PARTICLE_LIFETIME_S;
    g.setAttribute('position', new THREE.BufferAttribute(pos, 3));
    g.setAttribute('aVel', new THREE.BufferAttribute(vel, 3));
    g.setAttribute('aColor', new THREE.BufferAttribute(col, 3));
    g.setAttribute('aAge', new THREE.BufferAttribute(age, 1));
    g.setAttribute('aLife', new THREE.BufferAttribute(life, 1));
    // Wide bounding sphere so frustum culling never hides us.
    g.boundingSphere = new THREE.Sphere(new THREE.Vector3(0, 0, 0), 20);
    return g;
  }, []);

  const material = useMemo(
    () =>
      new THREE.ShaderMaterial({
        vertexShader: VERT,
        fragmentShader: FRAG,
        transparent: true,
        depthWrite: false,
        blending: THREE.AdditiveBlending,
      }),
    [],
  );

  useEffect(() => {
    return () => {
      geometry.dispose();
      material.dispose();
    };
  }, [geometry, material]);

  // Deterministic-ish RNG (mulberry32).
  const rand = useMemo(() => {
    let s = rngSeedRef.current >>> 0;
    return () => {
      s = (s + 0x6d2b79f5) >>> 0;
      let t = s;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }, []);

  // Reset state when enabled flips off.
  useEffect(() => {
    if (!enabled) {
      firedRef.current = BURST_THRESHOLDS.map(() => false);
      const ageAttr = geometry.getAttribute('aAge') as THREE.BufferAttribute;
      (ageAttr.array as Float32Array).fill(-1);
      ageAttr.needsUpdate = true;
      lastProgressRef.current = 0;
    }
  }, [enabled, geometry]);

  useFrame((_, delta) => {
    if (!enabled) return;

    const ageAttr = geometry.getAttribute('aAge') as THREE.BufferAttribute;
    const posAttr = geometry.getAttribute('position') as THREE.BufferAttribute;
    const velAttr = geometry.getAttribute('aVel') as THREE.BufferAttribute;
    const colAttr = geometry.getAttribute('aColor') as THREE.BufferAttribute;

    const ages = ageAttr.array as Float32Array;
    const pos = posAttr.array as Float32Array;
    const vel = velAttr.array as Float32Array;
    const col = colAttr.array as Float32Array;

    // ── Advance live particles ────────────────────────────────────────
    const dragFactor = Math.exp(-(1 - DRAG) * delta * 10);
    for (let i = 0; i < POOL_SIZE; i++) {
      if (ages[i] < 0) continue;
      ages[i] += delta;
      if (ages[i] >= PARTICLE_LIFETIME_S) {
        ages[i] = -1;
        continue;
      }
      const j = i * 3;
      vel[j + 1] += GRAVITY * delta;
      vel[j] *= dragFactor;
      vel[j + 1] *= dragFactor;
      vel[j + 2] *= dragFactor;
      pos[j] += vel[j] * delta;
      pos[j + 1] += vel[j + 1] * delta;
      pos[j + 2] += vel[j + 2] * delta;
    }

    // ── Fire new bursts when progress crosses thresholds ──────────────
    const lastP = lastProgressRef.current;
    const curP = progress;
    for (let b = 0; b < MAX_BURSTS; b++) {
      const threshold = BURST_THRESHOLDS[b];
      if (!firedRef.current[b] && lastP <= threshold && curP >= threshold) {
        firedRef.current[b] = true;
        emitBurst(b, pos, vel, col, ages, rand);
      }
    }
    lastProgressRef.current = curP;

    ageAttr.needsUpdate = true;
    posAttr.needsUpdate = true;
    velAttr.needsUpdate = true;
    colAttr.needsUpdate = true;
  });

  return <points ref={pointsRef} geometry={geometry} material={material} />;
}

// ─── Burst emission ──────────────────────────────────────────────────────────

function emitBurst(
  burstIndex: number,
  pos: Float32Array,
  vel: Float32Array,
  col: Float32Array,
  ages: Float32Array,
  rand: () => number,
) {
  // Random-ish position: shallow hemisphere behind the card.
  const cx = (rand() * 2 - 1) * 1.8;
  const cy = -0.4 + rand() * 1.8;
  const cz = -1.2 - rand() * 0.4;

  // Each burst picks a dominant color from the palette.
  const dominant = PALETTE[Math.floor(rand() * PALETTE.length)];

  const base = burstIndex * PARTICLES_PER_BURST;
  for (let k = 0; k < PARTICLES_PER_BURST; k++) {
    const i = base + k;
    const j = i * 3;

    // Isotropic spherical direction.
    const theta = rand() * Math.PI * 2;
    const phi = Math.acos(2 * rand() - 1);
    const sinPhi = Math.sin(phi);
    const dx = Math.cos(theta) * sinPhi;
    const dy = Math.cos(phi);
    const dz = Math.sin(theta) * sinPhi;

    // Speed: fast core, slow trailers.
    const speed = 1.4 + rand() * 2.2;

    pos[j] = cx;
    pos[j + 1] = cy;
    pos[j + 2] = cz;
    vel[j] = dx * speed;
    vel[j + 1] = dy * speed + 0.6; // slight upward bias
    vel[j + 2] = dz * speed;

    // 75% dominant tint, 25% random accent so bursts aren't monochrome.
    const tint = rand() < 0.75 ? dominant : PALETTE[Math.floor(rand() * PALETTE.length)];
    col[j] = tint.r;
    col[j + 1] = tint.g;
    col[j + 2] = tint.b;

    ages[i] = 0;
  }
}
