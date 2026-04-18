export const CARD_VERT = `
varying vec2 vUv;
varying vec3 vViewDir;
varying vec3 vWorldNormal;
void main() {
  vUv = uv;
  vec4 worldPos = modelMatrix * vec4(position, 1.0);
  vWorldNormal = normalize(mat3(modelMatrix) * normal);
  vViewDir = normalize(cameraPosition - worldPos.xyz);
  gl_Position = projectionMatrix * viewMatrix * worldPos;
}`;

export const CARD_FRAG = `
varying vec2 vUv;
varying vec3 vViewDir;
varying vec3 vWorldNormal;
uniform sampler2D uBaseArt;
uniform float uTime;
uniform float uFoilRest;
uniform float uFoilMax;
uniform float uHueSat;
uniform float uBandFreq;
uniform float uShinePulse;

vec3 hsv2rgb(vec3 c) {
  vec4 K = vec4(1.0, 2.0/3.0, 1.0/3.0, 3.0);
  vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
  return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
}
float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p);
  float a = hash(i), b = hash(i + vec2(1.0,0.0));
  float c = hash(i + vec2(0.0,1.0)), d = hash(i + vec2(1.0,1.0));
  vec2 u = f * f * (3.0 - 2.0 * f);
  return mix(mix(a,b,u.x), mix(c,d,u.x), u.y);
}

void main() {
  vec3 art = texture2D(uBaseArt, vUv).rgb;

  float ndv = clamp(dot(normalize(vWorldNormal), normalize(vViewDir)), 0.0, 1.0);
  float edgeFactor = pow(1.0 - ndv, 2.6);

  float dx = min(vUv.x, 1.0 - vUv.x);
  float dy = min(vUv.y, 1.0 - vUv.y);
  float edgeUV = min(dx, dy);

  float rimZone = 1.0 - smoothstep(0.04, 0.28, edgeUV);
  float foilMask = 0.12 + 0.88 * rimZone;

  float hue = fract(vUv.x * 0.55 + vUv.y * 0.35 + (1.0 - ndv) * 1.6 + uTime * 0.015);
  vec3 holo = hsv2rgb(vec3(hue, uHueSat, 1.0));

  float band = sin(dot(vUv, vec2(uBandFreq, uBandFreq * 0.75)) + uTime * 0.45 + (1.0 - ndv) * 3.2);
  band = smoothstep(0.35, 1.0, band);
  holo *= 0.80 + 0.22 * band;

  float grain = noise(vUv * 220.0) * 0.04;
  holo += grain;

  float foilIntensity = (uFoilRest + edgeFactor * uFoilMax + uShinePulse) * foilMask;
  vec3 col = mix(art, holo, clamp(foilIntensity, 0.0, 1.0));

  col += holo * band * 0.08 * foilIntensity * rimZone;

  float frameRim = 1.0 - smoothstep(0.0, 0.014, edgeUV);
  vec3 rimLight = vec3(0.78, 0.82, 0.92) * frameRim * (0.25 + 0.75 * edgeFactor) * 0.75;
  col += rimLight;

  col = max(col, vec3(0.0));
  gl_FragColor = vec4(col, 1.0);
}`;
