import { isPresent } from '../../../lib/utils';
/**
 * Canvas art — ported 1:1 from `/Users/josh/Desktop/Raredrop Clone/demo.html`.
 *
 *   - `buildFrontArt` ≡ demo `buildFrontArt` (demo.html lines 197–396)
 *   - `buildBackArt`  ≡ demo `buildBackArt`  (demo.html lines 470–624)
 *
 * The only adaptation is a `resolveBackData(player, tier)` step that swaps
 * demo placeholders for real `Player` fields when present (height, weight,
 * bio, serial from cardSerial — server-derived HMAC, display-only). Front
 * data slots (name / jersey / pos / team / stats) always come from `Player`
 * with safe fallbacks.
 */

import type { Player } from '../../../types/player';
import type { TierEntry, TierBackStat } from './tierConfig';

const W = 768;
const H = 1080;

// ─── Dtached app-logo (back-card header mark) ────────────────────────────────
// Loaded once at module scope and reused for every back-texture build. Until
// the PNG has decoded, `buildBackArt` paints the legacy yellow "D" square so
// the first frame isn't blank. `CardMesh.tsx` awaits `preloadDtachedLogo()`
// and re-runs the back-texture `useMemo` once the PNG resolves.
let dtachedLogo: HTMLImageElement | null = null;
let dtachedLogoPromise: Promise<HTMLImageElement> | null = null;

export function preloadDtachedLogo(): Promise<HTMLImageElement> {
  if (dtachedLogo) return Promise.resolve(dtachedLogo);
  if (!dtachedLogoPromise) {
    dtachedLogoPromise = new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => {
        dtachedLogo = img;
        resolve(img);
      };
      img.onerror = reject;
      img.src = '/logo.png';
    });
  }
  return dtachedLogoPromise;
}

// ─── Team-logo cache (front card top-left) ──────────────────────────────────
// One promise per unique URL; resolves to the decoded image, or null on
// decode error so the card can fall back to the yellow "D" placeholder.
// Mirrors the `preloadDtachedLogo` pattern.
const teamLogoCache = new Map<string, Promise<HTMLImageElement | null>>();

export function preloadTeamLogo(url: string | undefined | null): Promise<HTMLImageElement | null> {
  if (!url) return Promise.resolve(null);
  const cached = teamLogoCache.get(url);
  if (cached) return cached;
  const promise = new Promise<HTMLImageElement | null>((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = () => resolve(null);
    img.src = url;
  });
  teamLogoCache.set(url, promise);
  return promise;
}

// ─── DTACHED holographic sticker (front-card mid-right badge) ───────────────
// Static asset baked from the PSD layer at /public/card3d/dtached-sticker.png.
// Uses the same lazy-load + cache + opt-in `stickerReady` flag pattern as the
// back-card Dtached logo so the front-texture rebuild flips once the PNG
// decodes. Until then the badge is omitted (no flicker fallback needed —
// the surrounding card still reads as the PSD design without it).
let dtachedSticker: HTMLImageElement | null = null;
let dtachedStickerPromise: Promise<HTMLImageElement> | null = null;

export function preloadDtachedSticker(): Promise<HTMLImageElement> {
  if (dtachedSticker) return Promise.resolve(dtachedSticker);
  if (!dtachedStickerPromise) {
    dtachedStickerPromise = new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => {
        dtachedSticker = img;
        resolve(img);
      };
      img.onerror = reject;
      img.src = '/card3d/dtached-sticker.png';
    });
  }
  return dtachedStickerPromise;
}

function rrect(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r);
  ctx.arcTo(x, y, x + w, y, r);
  ctx.closePath();
}

/** Emulates CSS letter-spacing, which 2D canvas lacks. */
function fillTracked(ctx: CanvasRenderingContext2D, text: string, x: number, y: number, trackingPx: number) {
  let cx = x;
  for (const ch of text) {
    ctx.fillText(ch, cx, y);
    cx += ctx.measureText(ch).width + trackingPx;
  }
}

function measureTracked(ctx: CanvasRenderingContext2D, text: string, trackingPx: number) {
  let w = 0;
  for (const ch of text) w += ctx.measureText(ch).width + trackingPx;
  return w - trackingPx;
}

function wrapText(
  ctx: CanvasRenderingContext2D,
  text: string,
  x: number,
  y: number,
  maxW: number,
  lineH: number,
) {
  const words = text.split(' ');
  let line = '';
  let cy = y;
  for (const word of words) {
    const test = line + word + ' ';
    if (ctx.measureText(test).width > maxW && line) {
      ctx.fillText(line.trim(), x, cy);
      line = word + ' ';
      cy += lineH;
    } else {
      line = test;
    }
  }
  ctx.fillText(line.trim(), x, cy);
  return cy + lineH;
}

/**
 * Draw a back-card name left-aligned at (x, y) and make it fit `maxW`.
 *
 * Strategy: start at `maxPx`, shrink in 2-px steps down to `minPx` until the
 * text fits on one line. If still too wide at min size, split on whitespace
 * and render two lines at min size. Long hyphenated surnames like
 * "Atuahene-Bouchard" won't break mid-word — that's fine, the min size is
 * chosen so they still fit.
 *
 * Returns the total y-advance consumed so the caller can keep laying out
 * downstream rows without overlap. Short names always return the legacy
 * ~62-px advance, so there's no visual regression for common cases.
 */
function drawFittedName(
  ctx: CanvasRenderingContext2D,
  text: string,
  x: number,
  y: number,
  maxW: number,
  fontFamily: string,
  maxPx = 50,
  minPx = 30,
): number {
  const makeFont = (px: number) => `italic 900 ${px}px ${fontFamily}`;
  let size = maxPx;
  ctx.font = makeFont(size);
  while (size > minPx && ctx.measureText(text).width > maxW) {
    size -= 2;
    ctx.font = makeFont(size);
  }
  if (ctx.measureText(text).width <= maxW) {
    ctx.fillText(text, x, y);
    return size + 12;
  }
  // Still too wide at min size — wrap on the longest whitespace prefix that
  // fits, render both lines at min size.
  const parts = text.split(' ');
  let split = parts.length - 1;
  while (split > 0 && ctx.measureText(parts.slice(0, split).join(' ')).width > maxW) {
    split -= 1;
  }
  const head = Math.max(1, split);
  const line1 = parts.slice(0, head).join(' ');
  const line2 = parts.slice(head).join(' ');
  const lineH = size + 6;
  ctx.fillText(line1, x, y);
  ctx.fillText(line2, x, y + lineH);
  return lineH * 2 + 12;
}

// ═══════════════════════════════════════════════════════════════════
// DATA RESOLVERS — map Player → demo slots
// ═══════════════════════════════════════════════════════════════════

interface FrontData {
  first: string;
  last: string;
  pos: string;
  jersey: string;
  /** Player height (e.g. `5'11"`). Empty string hides the HEIGHT label + value rows. */
  height: string;
  /** `MONTRÉAL, QC` formed from `player.city` + `provinceState`/`province`. Empty hides the row. */
  cityLine: string;
  /** Edition year (`2026`) parsed from `tier.edition`. Empty hides the stamp. */
  year: string;
}

interface BackData {
  first: string;
  last: string;
  pos: string;
  jersey: string;
  team: string;
  bio: string;
  backStats: TierBackStat[];
  serial: string;
  edition: string;
}

function splitName(player: Player): { first: string; last: string } {
  const first = (player.firstName || player.name?.split(' ')[0] || '').toUpperCase();
  const last = (player.lastName || player.name?.split(' ').slice(1).join(' ') || '').toUpperCase();
  return { first, last };
}

/**
 * Extract the 4-digit year from an edition string like `"1ST EDITION · JUN 2026"`.
 * Returns `''` when no 4-digit run is present, so the year stamp is suppressed.
 */
export function parseEditionYear(edition: string | undefined | null): string {
  if (!edition) return '';
  return edition.match(/\d{4}/)?.[0] ?? '';
}

/**
 * Build the bottom-left city/province line. Hides the whole row unless BOTH
 * city and province/state are present — avoids ugly trailing or leading commas.
 */
function formatCityLine(player: Player): string {
  const city = (player.city ?? '').trim();
  const prov = (player.provinceState ?? player.province ?? '').trim();
  if (!city || !prov) return '';
  return `${city.toUpperCase()}, ${prov.toUpperCase()}`;
}

function resolveFrontData(player: Player, tier: TierEntry): FrontData {
  const { first, last } = splitName(player);
  const pos = player.position?.toUpperCase() || '-';
  const jerseyNum = player.number ?? player.jerseyNumber;
  // PSD shows the jersey as `#1` (no leading zero). We match that — the giant
  // stroked digits read best at native width.
  const jersey = isPresent(jerseyNum) ? String(jerseyNum) : '-';
  const height = (player.height ?? '').trim();
  return {
    first: first || '-',
    last: last || '-',
    pos,
    jersey,
    height,
    cityLine: formatCityLine(player),
    year: parseEditionYear(tier.edition),
  };
}

function ageFromDob(dob?: string): string | undefined {
  if (!dob) return undefined;
  const ts = Date.parse(dob);
  if (Number.isNaN(ts)) return undefined;
  const d = new Date(ts);
  const now = new Date();
  let age = now.getFullYear() - d.getFullYear();
  const mDiff = now.getMonth() - d.getMonth();
  if (mDiff < 0 || (mDiff === 0 && now.getDate() < d.getDate())) age -= 1;
  return String(age);
}

/** Normalise a possibly-empty field into a displayable string, using `-` as the canonical empty value. */
function orDash(value: string | number | undefined | null): string {
  if (value === undefined || value === null) return '-';
  const s = String(value).trim();
  return s.length > 0 ? s : '-';
}

export function resolveBackData(player: Player, tier: TierEntry): BackData {
  const { first, last } = splitName(player);
  const pos = orDash(player.position?.toUpperCase());
  const jersey = String(player.number ?? player.jerseyNumber ?? 0).padStart(2, '0');
  const team = orDash(player.teamName?.toUpperCase());

  const derivedAge = ageFromDob(player.dob);
  const division = player.divisionName || player.division_name || player.division;

  // Back-face stats. Missing backend fields render as "-" (no demo
  // placeholder values leaking through).
  const backStats: TierBackStat[] = [
    { label: 'Height', value: orDash(player.height) },
    { label: 'Weight', value: orDash(player.weight) },
    { label: 'Age', value: orDash(derivedAge) },
    { label: 'Division', value: orDash(division?.toUpperCase()) },
    { label: 'Team', value: orDash(player.teamName?.toUpperCase()) },
  ];

  return {
    first: first || '-',
    last: last || '-',
    pos,
    jersey,
    team,
    bio: orDash(player.bio),
    backStats,
    // `playerTag` is the team-invite code (POST /api/teams/join-by-tag) — never
    // render it on the card. `cardSerial` is the display-only HMAC from the API.
    serial: orDash(player.cardSerial),
    edition: tier.edition,
  };
}

// ═══════════════════════════════════════════════════════════════════
// FRONT ART — PSD redesign (port of /Users/josh/Downloads/remix_-dtached-app/playerCard.psd).
// Replaces the prior demo-aligned layout. Back face unchanged.
// ═══════════════════════════════════════════════════════════════════
export interface BuildFrontArtOpts {
  player: Player;
  tier: TierEntry;
  artImage?: HTMLImageElement;
}

// ── Drawing helpers ─────────────────────────────────────────────────
//
// Layout coordinates are taken directly from the PSD layer bboxes, then shifted
// by (−7, −16) — the PSD's inner card area starts at (35, 44) while the canvas
// sampled region starts at (28, 28). Elements that originally extended INTO
// the PSD's yellow border (the year stamp, the jersey number's bottom) are
// nudged inward because the canvas is only sampled inside the inner clip; the
// 3D mesh draws the frame as a separate ring around this art.

/** Hollow stroked year stamp ("20" / "26"). Solid-color outline, no fill. */
function drawYearStamp(
  ctx: CanvasRenderingContext2D,
  year: string,
  x: number,
  y: number,
  color: string,
) {
  if (!year || year.length < 4) return;
  const PX = 110;
  const LINE_H = 94;
  ctx.save();
  ctx.font = `italic 900 ${PX}px Inter, -apple-system, sans-serif`;
  ctx.textAlign = 'left';
  ctx.textBaseline = 'top';
  ctx.lineWidth = 3.5;
  ctx.strokeStyle = color;
  ctx.lineJoin = 'round';
  ctx.miterLimit = 2;
  ctx.shadowColor = 'rgba(0,0,0,0.85)';
  ctx.shadowBlur = 16;
  ctx.shadowOffsetY = 3;
  ctx.strokeText(year.slice(0, 2), x, y);
  ctx.strokeText(year.slice(2), x, y + LINE_H);
  ctx.restore();
}

/**
 * Top-right framed corner block:
 *   - thin rounded-rect outline ring
 *   - "QB" pill text in the top half
 *   - horizontal divider
 *   - "HEIGHT" tracked label + value in the bottom half
 *
 * When height is empty, the divider and HEIGHT subsection are dropped and
 * the position text centers vertically in the full box.
 */
function drawCornerBlock(
  ctx: CanvasRenderingContext2D,
  pos: string,
  height: string,
  x: number,
  y: number,
  w: number,
  h: number,
  color: string,
) {
  // Outline ring.
  ctx.save();
  ctx.lineWidth = 2;
  ctx.strokeStyle = color;
  ctx.shadowColor = 'rgba(0,0,0,0.65)';
  ctx.shadowBlur = 10;
  ctx.shadowOffsetY = 2;
  rrect(ctx, x, y, w, h, 12);
  ctx.stroke();
  ctx.restore();

  const xCenter = x + w / 2;
  const hasHeight = !!height;
  // PSD divider is at y=287 inside a (163, 415) box → 49% down.
  const dividerY = y + Math.round(h * 0.49);
  const posCenterY = hasHeight ? y + (dividerY - y) / 2 : y + h / 2;

  // Position text.
  ctx.save();
  ctx.font = 'italic 900 44px Inter, -apple-system, sans-serif';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillStyle = color;
  ctx.shadowColor = 'rgba(0,0,0,0.8)';
  ctx.shadowBlur = 8;
  ctx.fillText(pos, xCenter, posCenterY + 2);
  ctx.restore();

  if (!hasHeight) return;

  // Divider.
  ctx.save();
  ctx.fillStyle = color;
  ctx.globalAlpha = 0.9;
  ctx.fillRect(x + 1, dividerY - 1, w - 2, 2);
  ctx.restore();

  // "HEIGHT" tracked label.
  ctx.save();
  ctx.font = '700 13px Inter, sans-serif';
  ctx.textAlign = 'left';
  ctx.textBaseline = 'middle';
  ctx.fillStyle = color;
  ctx.shadowColor = 'rgba(0,0,0,0.7)';
  ctx.shadowBlur = 6;
  const labelW = measureTracked(ctx, 'HEIGHT', 4);
  fillTracked(ctx, 'HEIGHT', xCenter - labelW / 2, dividerY + 26, 4);
  ctx.restore();

  // Height value.
  ctx.save();
  ctx.font = 'italic 900 34px Inter, -apple-system, sans-serif';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillStyle = color;
  ctx.shadowColor = 'rgba(0,0,0,0.85)';
  ctx.shadowBlur = 10;
  ctx.fillText(height, xCenter, dividerY + 64);
  ctx.restore();
}

/**
 * Holographic DTACHED sticker — bitmap asset baked from the PSD layer.
 * Skipped silently when the PNG hasn't decoded yet; CardMesh kicks the
 * preload on mount and re-builds the texture once it resolves.
 */
function drawDtachedSticker(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
) {
  if (!dtachedSticker || !dtachedSticker.complete || !dtachedSticker.naturalWidth) return;
  ctx.save();
  ctx.shadowColor = 'rgba(0,0,0,0.6)';
  ctx.shadowBlur = 16;
  ctx.shadowOffsetY = 5;
  ctx.drawImage(dtachedSticker, x, y, w, h);
  ctx.restore();
}

/**
 * Bottom-left text block: FIRSTNAME (white, regular tracked), LASTNAME
 * (solid accent, italic 900, auto-shrink), CITY, PROVINCE (white, tracked,
 * suppressed when both city + province missing).
 */
function drawBottomBlock(
  ctx: CanvasRenderingContext2D,
  d: FrontData,
  leftX: number,
  firstY: number,
  lastY: number,
  cityY: number,
  maxTextW: number,
  color: string,
) {
  // FIRSTNAME — white regular weight, tracked.
  ctx.save();
  ctx.fillStyle = '#ffffff';
  ctx.shadowColor = 'rgba(0,0,0,0.8)';
  ctx.shadowBlur = 10;
  ctx.textBaseline = 'alphabetic';
  let firstPx = 30;
  let firstTrack = 6;
  const firstMakeFont = (px: number) => `500 ${px}px Inter, sans-serif`;
  ctx.font = firstMakeFont(firstPx);
  if (measureTracked(ctx, d.first, firstTrack) > maxTextW) firstTrack = 3;
  while (firstPx > 18 && measureTracked(ctx, d.first, firstTrack) > maxTextW) {
    firstPx -= 2;
    ctx.font = firstMakeFont(firstPx);
  }
  fillTracked(ctx, d.first, leftX, firstY, firstTrack);
  ctx.restore();

  // LASTNAME — solid accent color, italic 900, auto-shrink for long names.
  const lastMakeFont = (px: number) => `italic 900 ${px}px Inter, -apple-system, sans-serif`;
  let lastPx = 58;
  ctx.font = lastMakeFont(lastPx);
  while (lastPx > 38 && ctx.measureText(d.last).width > maxTextW) {
    lastPx -= 2;
    ctx.font = lastMakeFont(lastPx);
  }
  ctx.save();
  ctx.textAlign = 'left';
  ctx.textBaseline = 'alphabetic';
  ctx.fillStyle = color;
  ctx.shadowColor = 'rgba(0,0,0,0.85)';
  ctx.shadowBlur = 22;
  ctx.shadowOffsetY = 4;
  ctx.fillText(d.last, leftX, lastY);
  ctx.restore();

  // CITY, PROVINCE — white tracked, drops to tracking 2 / size 16 for long lines.
  if (d.cityLine) {
    ctx.save();
    ctx.fillStyle = '#ffffff';
    ctx.shadowColor = 'rgba(0,0,0,0.8)';
    ctx.shadowBlur = 8;
    let cityPx = 22;
    let cityTrack = 4;
    const cityMakeFont = (px: number) => `500 ${px}px Inter, sans-serif`;
    ctx.font = cityMakeFont(cityPx);
    if (measureTracked(ctx, d.cityLine, cityTrack) > maxTextW) cityTrack = 2;
    while (cityPx > 16 && measureTracked(ctx, d.cityLine, cityTrack) > maxTextW) {
      cityPx -= 1;
      ctx.font = cityMakeFont(cityPx);
    }
    fillTracked(ctx, d.cityLine, leftX, cityY, cityTrack);
    ctx.restore();
  }
}

/** Hollow stroked giant `#N` jersey — italic, solid-color outline, no fill. */
function drawJersey(
  ctx: CanvasRenderingContext2D,
  jersey: string,
  rightX: number,
  baselineY: number,
  color: string,
) {
  ctx.save();
  ctx.font = 'italic 900 210px Inter, -apple-system, sans-serif';
  ctx.textAlign = 'right';
  ctx.textBaseline = 'alphabetic';
  ctx.lineWidth = 5;
  ctx.strokeStyle = color;
  ctx.lineJoin = 'round';
  ctx.miterLimit = 2;
  ctx.shadowColor = 'rgba(0,0,0,0.85)';
  ctx.shadowBlur = 28;
  ctx.shadowOffsetY = 6;
  ctx.strokeText(`#${jersey}`, rightX, baselineY);
  ctx.restore();
}

export function buildFrontArt({ player, tier, artImage }: BuildFrontArtOpts): HTMLCanvasElement {
  const c = document.createElement('canvas');
  c.width = W;
  c.height = H;
  const ctx = c.getContext('2d')!;

  const R_OUTER = 44;
  const FT = 28;
  const R_INNER = 17;
  const IX = FT, IY = FT, IW = W - FT * 2, IH = H - FT * 2;

  // Outer clip + solid black fill — protects against UV samples near the
  // inner-corner rounding showing grey.
  ctx.save();
  rrect(ctx, 0, 0, W, H, R_OUTER);
  ctx.clip();
  ctx.fillStyle = '#000';
  ctx.fillRect(0, 0, W, H);
  ctx.restore();

  // Inner card region — every PSD element draws inside this clip.
  ctx.save();
  rrect(ctx, IX, IY, IW, IH, R_INNER);
  ctx.clip();

  ctx.fillStyle = '#050505';
  ctx.fillRect(IX, IY, IW, IH);

  // Photo — cover-fit, center 22%.
  if (artImage && artImage.complete && artImage.naturalWidth) {
    const scale = Math.max(IW / artImage.naturalWidth, IH / artImage.naturalHeight);
    const dw = artImage.naturalWidth * scale;
    const dh = artImage.naturalHeight * scale;
    const dx = IX + (IW - dw) / 2;
    const dy = IY + (IH - dh) * 0.22;
    ctx.save();
    ctx.filter =
      tier.slug === 'common'
        ? 'saturate(100%) contrast(105%)'
        : 'saturate(105%) contrast(106%)';
    ctx.drawImage(artImage, dx, dy, dw, dh);
    ctx.restore();
  }

  // Photo overlay: top dim + heavy bottom fade.
  {
    const g = ctx.createLinearGradient(0, IY, 0, IY + IH);
    g.addColorStop(0.0, 'rgba(0,0,0,0.45)');
    g.addColorStop(0.22, 'rgba(0,0,0,0.00)');
    g.addColorStop(0.48, 'rgba(0,0,0,0.00)');
    g.addColorStop(1.0, 'rgba(0,0,0,0.95)');
    ctx.fillStyle = g;
    ctx.fillRect(IX, IY, IW, IH);
  }

  const d = resolveFrontData(player, tier);
  const C = tier.frontAccentColor;

  // PSD elements at exact bbox positions (shifted into inner-clip coords).
  // Year stamp: PSD (23, 40) — bumped to (34, 34) so it lives inside the
  // sampled area (PSD original extended into the yellow border).
  drawYearStamp(ctx, d.year, 34, 34, C);

  // Corner block: PSD (552, 163, 142, 252) → (545, 147).
  drawCornerBlock(ctx, d.pos, d.height, 545, 147, 142, 252, C);

  // DTACHED sticker: PSD (543, 549, 223, 123) → (536, 533).
  drawDtachedSticker(ctx, 536, 533, 223, 123);

  // FIRSTNAME baseline ≈ PSD bbox bottom (880) − 16 ≈ 864.
  // LASTNAME baseline  ≈ PSD bbox bottom (941) − 16 ≈ 925.
  // CITY baseline       ≈ PSD bbox bottom (982) − 16 ≈ 966.
  drawBottomBlock(ctx, d, 78, 864, 925, 966, 360, C);

  // Jersey: right edge at PSD x=740 → canvas 733; baseline just above the
  // inner-clip bottom so the strokes don't get clipped.
  drawJersey(ctx, d.jersey, 733, 1048, C);

  ctx.restore(); // end inner clip

  return c;
}

// ═══════════════════════════════════════════════════════════════════
// BACK ART — verbatim port of demo `buildBackArt` (demo.html:470–624)
// ═══════════════════════════════════════════════════════════════════
interface Palette {
  bgTop: string;
  bgBot: string;
  streak: [number, number, number];
  shine: string;
  shineTail: string;
  divider: string;
  markBg: string;
  markText: string;
  name: string;
  sub: string;
  bioLabel: string;
  bio: string;
  label: string;
  gridLine: string;
  barBg: string;
  barRule: string;
  barLabel: string;
  barValue: string;
}

const PAL_GOLD: Palette = {
  bgTop: '#3d2e12', bgBot: '#15100a',
  streak: [180, 150, 90],
  shine: 'rgba(255,210,120,0.12)', shineTail: 'rgba(255,210,120,0.05)',
  divider: 'rgba(232,199,107,0.22)',
  markBg: '#e8c76b', markText: '#2a1f0c',
  name: '#fff5d0', sub: '#e8c76b', bioLabel: 'rgba(255,240,200,0.55)', bio: '#d9c99a', label: '#e8c76b',
  gridLine: 'rgba(232,199,107,0.18)', barBg: '#1f1608', barRule: 'rgba(232,199,107,0.10)',
  barLabel: '#b89455', barValue: '#ffe2a2',
};

const PAL_SILVER: Palette = {
  bgTop: '#2a2c33', bgBot: '#151619',
  streak: [180, 184, 190],
  shine: 'rgba(255,255,255,0.08)', shineTail: 'rgba(255,255,255,0.04)',
  divider: 'rgba(224,228,236,0.18)',
  markBg: '#c0c4cc', markText: '#15171c',
  name: '#e5e7eb', sub: '#c0c4cc', bioLabel: 'rgba(224,228,236,0.55)', bio: '#d6d8dd', label: '#e5e7eb',
  gridLine: 'rgba(224,228,236,0.14)', barBg: '#1f2025', barRule: 'rgba(224,228,236,0.08)',
  barLabel: '#8b8f96', barValue: '#e5e7eb',
};

export function buildBackArt(player: Player, tier: TierEntry, logo: HTMLImageElement | null = dtachedLogo): HTMLCanvasElement {
  const c = document.createElement('canvas');
  c.width = W;
  c.height = H;
  const ctx = c.getContext('2d')!;

  const pal = tier.slug === 'gold' ? PAL_GOLD : PAL_SILVER;

  // Full-bleed plate.
  const bg = ctx.createLinearGradient(0, 0, 0, H);
  bg.addColorStop(0, pal.bgTop);
  bg.addColorStop(1, pal.bgBot);
  ctx.fillStyle = bg;
  ctx.fillRect(0, 0, W, H);

  // Brushed-metal hairline noise.
  ctx.save();
  ctx.globalAlpha = 0.08;
  for (let y = 0; y < H; y += 2) {
    const v = Math.floor(Math.random() * 28);
    ctx.fillStyle = `rgb(${pal.streak[0] + v},${pal.streak[1] + v},${pal.streak[2] + v})`;
    ctx.fillRect(0, y, W, 1);
  }
  ctx.restore();

  // Diagonal shine.
  {
    const g = ctx.createLinearGradient(0, 0, W, H);
    g.addColorStop(0.0, pal.shine);
    g.addColorStop(0.35, 'rgba(0,0,0,0)');
    g.addColorStop(0.65, 'rgba(0,0,0,0)');
    g.addColorStop(1.0, pal.shineTail);
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, W, H);
  }

  const d = resolveBackData(player, tier);
  const PAD = 56;
  let x = PAD, y = PAD;
  const innerW = W - PAD * 2;

  // Header: Dtached app logo + edition label. The PNG is preloaded at module
  // scope by `preloadDtachedLogo()`; if it hasn't resolved yet (first paint),
  // fall back to the legacy yellow "D" square so the header isn't blank.
  const markSize = 58;
  const markH = 42;
  if (logo && logo.complete && logo.naturalWidth) {
    const aspect = logo.naturalWidth / logo.naturalHeight;
    const markW = Math.round(markH * aspect);
    ctx.drawImage(logo, x, y + (markSize - markH) / 2, markW, markH);
  } else {
    ctx.save();
    rrect(ctx, x, y, markSize, markSize, 12);
    ctx.fillStyle = pal.markBg;
    ctx.fill();
    ctx.restore();
    ctx.fillStyle = pal.markText;
    ctx.font = 'italic 900 34px Inter, sans-serif';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText('D', x + markSize / 2, y + markSize / 2 + 1);
  }

  ctx.fillStyle = pal.name;
  ctx.font = '900 18px Inter, sans-serif';
  ctx.textAlign = 'left';
  ctx.textBaseline = 'middle';
  const edW = measureTracked(ctx, d.edition, 5);
  fillTracked(ctx, d.edition, x + innerW - edW, y + markSize / 2, 5);

  // Divider under header.
  y += markSize + 26;
  ctx.fillStyle = pal.divider;
  ctx.fillRect(x, y, innerW, 1);
  y += 30;

  // Player name — auto-shrink (and wrap on whitespace if needed) so long
  // names like "Jayke Kofi Atuahene-Bouchard" don't clip the right edge.
  // Short names still render at the original ~50 px with the legacy 62-px
  // y-advance, so common cases look unchanged.
  ctx.fillStyle = pal.name;
  ctx.textAlign = 'left';
  ctx.textBaseline = 'top';
  const nameText = `${d.first} ${d.last}`;
  const nameConsumed = drawFittedName(ctx, nameText, x, y, innerW, 'Inter, sans-serif');
  y += Math.max(62, nameConsumed);

  // Sub line: POS · #N · TEAM.
  ctx.fillStyle = pal.sub;
  ctx.font = '800 20px Inter, sans-serif';
  const subText = `${d.pos.split('·')[0].trim()} · #${d.jersey} · ${d.team}`;
  fillTracked(ctx, subText, x, y, 5);
  y += 50;

  // Bio label.
  ctx.fillStyle = pal.bioLabel;
  ctx.font = '900 16px Inter, sans-serif';
  fillTracked(ctx, 'PLAYER BIO', x, y, 6);
  y += 32;

  // Bio body.
  ctx.fillStyle = pal.bio;
  ctx.font = '500 22px Inter, sans-serif';
  ctx.textBaseline = 'top';
  y = wrapText(ctx, d.bio, x, y, innerW, 32);
  y += 14;

  // Stats grid.
  ctx.fillStyle = pal.gridLine;
  ctx.fillRect(x, y, innerW, 1);
  y += 22;

  const colGap = 28;
  const col1 = x;
  const col2 = x + innerW / 2 + colGap / 2;
  const rowH = 32;
  const statsLeft = d.backStats.filter((_, i) => i % 2 === 0);
  const statsRight = d.backStats.filter((_, i) => i % 2 === 1);
  const rows = Math.max(statsLeft.length, statsRight.length);

  for (let i = 0; i < rows; i++) {
    drawStatRow(ctx, statsLeft[i], col1, y + i * rowH, innerW / 2 - colGap / 2);
    drawStatRow(ctx, statsRight[i], col2, y + i * rowH, innerW / 2 - colGap / 2);
  }
  y += rows * rowH + 10;
  ctx.fillStyle = pal.gridLine;
  ctx.fillRect(x, y, innerW, 1);

  // Footer serial bar — full-width.
  const barH = 64;
  ctx.fillStyle = pal.barBg;
  ctx.fillRect(0, H - barH, W, barH);
  ctx.fillStyle = pal.barRule;
  ctx.fillRect(0, H - barH, W, 1);

  ctx.fillStyle = pal.barLabel;
  ctx.font = '700 18px "JetBrains Mono", ui-monospace, monospace';
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';
  ctx.fillText('SERIAL ', PAD, H - barH / 2 + 1);
  const serialLabelW = ctx.measureText('SERIAL ').width;
  ctx.fillStyle = pal.barValue;
  ctx.fillText(d.serial, PAD + serialLabelW, H - barH / 2 + 1);

  ctx.fillStyle = pal.barLabel;
  ctx.textAlign = 'right';
  ctx.fillText('DTACHED · TOURNOI 2026', W - PAD, H - barH / 2 + 1);

  return c;
}

function drawStatRow(ctx: CanvasRenderingContext2D, pair: TierBackStat | undefined, x: number, y: number, w: number) {
  if (!pair) return;
  ctx.fillStyle = 'rgba(255,255,255,0.55)';
  ctx.font = '700 16px Inter, sans-serif';
  ctx.textAlign = 'left';
  ctx.textBaseline = 'alphabetic';
  fillTracked(ctx, pair.label.toUpperCase(), x, y + 22, 4);

  ctx.fillStyle = '#fff';
  ctx.font = '700 20px "JetBrains Mono", ui-monospace, monospace';
  ctx.textAlign = 'right';
  ctx.fillText(pair.value, x + w, y + 22);
}
