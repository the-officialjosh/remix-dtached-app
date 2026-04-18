/**
 * Shaders ported 1:1 from `/Users/josh/Desktop/Raredrop Clone/demo.html`.
 *
 * FRAME_FRAG runs on the card's ring mesh only — never on the printed art —
 * so the photo is never tinted by the tier animation.
 * GLARE_FRAG is an additive specular sweep that travels diagonally across
 * the art plane every few seconds.
 */

export const CARD_VERT = /* glsl */ `
varying vec2 vUv;
void main() {
  vUv = uv;
  gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
}`;

export const FRAME_FRAG = /* glsl */ `
varying vec2 vUv;
uniform float uTime;
uniform int uPattern;
uniform vec3 uColorA;
uniform vec3 uColorB;

void main() {
  vec3 col;
  if (uPattern == 0) {
    // Tier 1 — plain metal: single flat metallic tone, no grain, no sweep.
    col = mix(uColorA, uColorB, 0.6);
  } else if (uPattern == 1) {
    // Tier 2 / Tier 4 (gold) — liquid flow.
    float n = sin(vUv.x * 6.0 + uTime * 0.6)
            + sin(vUv.y * 9.0 - uTime * 0.9)
            + 0.5 * sin((vUv.x + vUv.y) * 4.0 + uTime * 0.4);
    float m = smoothstep(-0.6, 1.8, n);
    col = mix(uColorA, uColorB, m) * 1.35;
  } else {
    // Tier 3 — aurora: domain-warped flowing bands with iridescent tint.
    float w1 = sin(vUv.x * 5.0 + uTime * 0.55 + sin(vUv.y * 4.0 - uTime * 0.3) * 1.6);
    float w2 = sin(vUv.y * 7.0 - uTime * 0.7  + sin(vUv.x * 6.0 + uTime * 0.45) * 1.3);
    float aurora = smoothstep(-1.4, 1.4, w1 + w2);
    vec3 base    = mix(uColorA, uColorB, 0.25 + aurora * 0.75);
    float iri    = 0.5 + 0.5 * sin(aurora * 6.28 + uTime * 0.8);
    base += vec3(iri * 0.1, iri * 0.05, iri * 0.18);
    col = base * 1.5;
  }
  gl_FragColor = vec4(col, 1.0);
}`;

export const GLARE_FRAG = /* glsl */ `
varying vec2 vUv;
uniform float uTime;
uniform float uIntensity;
void main() {
  // Narrow diagonal band that travels across the art every ~3s.
  float sweep = mod(uTime * 0.18, 3.0) - 0.5;
  float d = (vUv.x * 0.55 + vUv.y * 0.45) - sweep;
  float band = exp(-55.0 * d * d) * 0.32 * uIntensity;
  gl_FragColor = vec4(vec3(band), band);
}`;
