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
  team: string;
  /** Display form of the player's preferred division: `14U`, `16U`, `18U`, `ELITE`. */
  division: string;
  teamLogoUrl: string | undefined;
  /** [value, key] tuples, 3 cells. */
  stats: Array<[string, string]>;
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

function formatK(n: number): string {
  if (!Number.isFinite(n)) return '0';
  if (Math.abs(n) >= 1000) {
    const k = n / 1000;
    return `${k.toFixed(k < 10 ? 1 : 0)}K`;
  }
  return String(Math.round(n));
}

function frontStats(player: Player): Array<[string, string]> {
  const games = player.totalGames ?? 0;
  const yds = player.totalPassYards ?? player.totalYards ?? 0;
  const td = player.totalTouchdowns ?? 0;
  return [
    [String(games), 'GAMES'],
    [formatK(yds), 'YARDS'],
    [String(td), 'TD'],
  ];
}

function divisionLabel(div: Player['preferredDivision']): string {
  if (!div) return '';
  if (div === 'ELITE') return 'ELITE';
  // `U14` -> `14U`, `U16` -> `16U`, `U18` -> `18U`.
  return div.replace('U', '') + 'U';
}

function resolveFrontData(player: Player, tier: TierEntry): FrontData {
  void tier;
  const { first, last } = splitName(player);
  const posRaw = player.position?.toUpperCase();
  const side = (player.teamPosition || player.team_position || '').toUpperCase();
  const pos = posRaw ? (side ? `${posRaw} · ${side}` : posRaw) : '-';
  const jerseyNum = player.number ?? player.jerseyNumber;
  const jersey = jerseyNum != null ? String(jerseyNum).padStart(2, '0') : '-';
  // Empty string (not '-') when no team — the front card hides the logo + label
  // entirely in that case. The back sub-line uses `orDash` separately.
  const team = player.teamName?.toUpperCase() || '';
  return {
    first: first || '-',
    last: last || '-',
    pos,
    jersey,
    team,
    division: divisionLabel(player.preferredDivision),
    teamLogoUrl: player.teamLogoUrl,
    stats: frontStats(player),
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
// FRONT ART — verbatim port of demo `buildFrontArt` (demo.html:197–396)
// ═══════════════════════════════════════════════════════════════════
export interface BuildFrontArtOpts {
  player: Player;
  tier: TierEntry;
  artImage?: HTMLImageElement;
  /** Pre-loaded team logo image (from `preloadTeamLogo`). Null if the team has no logo or decode failed. */
  teamLogoImage?: HTMLImageElement | null;
}

export function buildFrontArt({ player, tier, artImage, teamLogoImage }: BuildFrontArtOpts): HTMLCanvasElement {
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

  // Inner card region
  ctx.save();
  rrect(ctx, IX, IY, IW, IH, R_INNER);
  ctx.clip();

  ctx.fillStyle = '#050505';
  ctx.fillRect(IX, IY, IW, IH);

  // Photo — cover-fit, center 22% (matches background-position of the CSS source).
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

  // ── Top row: team logo + name | jersey ────────────────────────────
  const TOP_Y = IY + 32;
  const L_PAD = IX + 36;
  const logoSize = 44;

  // Top-left: team logo (real image when loaded, yellow "D" fallback otherwise)
  // + division label. Only rendered when the player has a team. Team name text
  // is intentionally omitted — the division is what identifies the bracket.
  if (d.team) {
    ctx.save();
    ctx.shadowColor = 'rgba(0,0,0,0.6)';
    ctx.shadowBlur = 16;
    ctx.shadowOffsetY = 4;
    rrect(ctx, L_PAD, TOP_Y, logoSize, logoSize, 10);
    if (teamLogoImage && teamLogoImage.complete && teamLogoImage.naturalWidth) {
      ctx.save();
      ctx.clip();
      ctx.fillStyle = '#000';
      ctx.fillRect(L_PAD, TOP_Y, logoSize, logoSize);
      ctx.drawImage(teamLogoImage, L_PAD, TOP_Y, logoSize, logoSize);
      ctx.restore();
    } else {
      ctx.fillStyle = '#eab308';
      ctx.fill();
    }
    ctx.restore();

    if (!teamLogoImage || !teamLogoImage.complete || !teamLogoImage.naturalWidth) {
      ctx.fillStyle = '#000';
      ctx.font = 'italic 900 26px Inter, -apple-system, sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText('D', L_PAD + logoSize / 2, TOP_Y + logoSize / 2 + 1);
    }

    if (d.division) {
      ctx.save();
      ctx.shadowColor = 'rgba(0,0,0,0.9)';
      ctx.shadowBlur = 8;
      ctx.shadowOffsetY = 2;
      ctx.fillStyle = '#fff';
      ctx.font = '900 20px Inter, -apple-system, sans-serif';
      ctx.textBaseline = 'middle';
      ctx.textAlign = 'left';
      fillTracked(ctx, d.division, L_PAD + logoSize + 16, TOP_Y + logoSize / 2, 5);
      ctx.restore();
    }
  }

  // Jersey number — huge italic mono, top-right.
  ctx.save();
  ctx.shadowColor = 'rgba(0,0,0,0.85)';
  ctx.shadowBlur = 36;
  ctx.shadowOffsetY = 4;
  ctx.font = 'italic 900 90px "JetBrains Mono", ui-monospace, monospace';
  ctx.textAlign = 'right';
  ctx.textBaseline = 'top';
  if (tier.goldText) {
    const jGrad = ctx.createLinearGradient(0, TOP_Y - 14, 0, TOP_Y - 14 + 90);
    jGrad.addColorStop(0.0, '#fff4c2');
    jGrad.addColorStop(0.25, '#ffd76b');
    jGrad.addColorStop(0.55, '#c08a1a');
    jGrad.addColorStop(0.7, '#6b4a0e');
    jGrad.addColorStop(0.85, '#b07a15');
    jGrad.addColorStop(1.0, '#ffe79a');
    ctx.fillStyle = jGrad;
  } else {
    ctx.fillStyle = '#fff';
  }
  ctx.fillText(`#${d.jersey}`, IX + IW - 36, TOP_Y - 14);
  ctx.restore();

  // ── Bottom content: stats pill, name block, position ──────────────
  const BTM_PAD_X = IX + 44;
  const BTM_W = IW - 88;
  const STATS_H = 74;
  const STATS_Y = IY + IH - 44 - STATS_H;

  // Stats pill.
  ctx.save();
  rrect(ctx, BTM_PAD_X, STATS_Y, BTM_W, STATS_H, 20);
  ctx.fillStyle = 'rgba(0,0,0,0.55)';
  ctx.fill();
  ctx.lineWidth = 2;
  ctx.strokeStyle = 'rgba(255,255,255,0.08)';
  ctx.stroke();
  ctx.restore();

  const colW = BTM_W / 3;
  for (let i = 1; i < 3; i++) {
    const dx = BTM_PAD_X + colW * i;
    ctx.fillStyle = 'rgba(255,255,255,0.08)';
    ctx.fillRect(dx, STATS_Y + 10, 2, STATS_H - 20);
  }
  d.stats.forEach(([v, k], i) => {
    const cx = BTM_PAD_X + colW * i + colW / 2;
    ctx.fillStyle = '#fff';
    ctx.font = '800 36px "JetBrains Mono", ui-monospace, monospace';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText(v, cx, STATS_Y + 26);

    ctx.fillStyle = 'rgba(255,255,255,0.55)';
    ctx.font = '900 16px Inter, sans-serif';
    const kw = measureTracked(ctx, k, 4);
    ctx.textAlign = 'left';
    fillTracked(ctx, k, cx - kw / 2, STATS_Y + 58, 4);
  });

  // LAST name block — auto-shrink (72 → 44 px) so long surnames like
  // "ATUAHENE-BOUCHARD" fit on one line without a right-edge clip.
  ctx.textAlign = 'left';
  ctx.textBaseline = 'alphabetic';
  const lastY = STATS_Y - 28;
  const lastMakeFont = (px: number) => `italic 900 ${px}px Inter, -apple-system, sans-serif`;
  let lastPx = 72;
  ctx.font = lastMakeFont(lastPx);
  while (lastPx > 44 && ctx.measureText(d.last).width > BTM_W) {
    lastPx -= 2;
    ctx.font = lastMakeFont(lastPx);
  }

  ctx.save();
  ctx.shadowColor = 'rgba(0,0,0,0.85)';
  ctx.shadowBlur = 24;
  ctx.shadowOffsetY = 4;
  if (tier.goldText) {
    const gradTop = lastY - lastPx + 4;
    const grad = ctx.createLinearGradient(0, gradTop, 0, lastY + 4);
    grad.addColorStop(0.0, '#fff4c2');
    grad.addColorStop(0.35, '#ffd76b');
    grad.addColorStop(0.6, '#c89324');
    grad.addColorStop(0.8, '#ffd76b');
    grad.addColorStop(1.0, '#ffe79a');
    ctx.fillStyle = grad;
  } else {
    ctx.fillStyle = '#fff';
  }
  ctx.fillText(d.last, BTM_PAD_X, lastY);
  ctx.restore();

  // First name (small, tracked, muted) above last — auto-fit by first
  // tightening tracking (5 → 2 px) and then shrinking the font (26 → 16 px)
  // so multi-word first names like "JAYKE KOFI" fully render without clip.
  ctx.save();
  ctx.shadowColor = 'rgba(0,0,0,0.8)';
  ctx.shadowBlur = 12;
  ctx.fillStyle = 'rgba(255,255,255,0.75)';
  let firstPx = 26;
  let firstTrack = 5;
  const firstMakeFont = (px: number) => `800 ${px}px Inter, sans-serif`;
  ctx.font = firstMakeFont(firstPx);
  if (measureTracked(ctx, d.first, firstTrack) > BTM_W) {
    firstTrack = 2;
  }
  while (firstPx > 16 && measureTracked(ctx, d.first, firstTrack) > BTM_W) {
    firstPx -= 2;
    ctx.font = firstMakeFont(firstPx);
  }
  fillTracked(ctx, d.first, BTM_PAD_X, lastY - 68, firstTrack);
  ctx.restore();

  // Position label above first name.
  ctx.save();
  ctx.shadowColor = 'rgba(0,0,0,0.8)';
  ctx.shadowBlur = 8;
  ctx.fillStyle = 'rgba(255,255,255,0.7)';
  ctx.font = '900 20px Inter, sans-serif';
  fillTracked(ctx, d.pos, BTM_PAD_X, lastY - 108, 6);
  ctx.restore();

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

export function buildBackArt(player: Player, tier: TierEntry): HTMLCanvasElement {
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
  if (dtachedLogo && dtachedLogo.complete && dtachedLogo.naturalWidth) {
    const aspect = dtachedLogo.naturalWidth / dtachedLogo.naturalHeight;
    const markW = Math.round(markH * aspect);
    ctx.drawImage(dtachedLogo, x, y + (markSize - markH) / 2, markW, markH);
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
