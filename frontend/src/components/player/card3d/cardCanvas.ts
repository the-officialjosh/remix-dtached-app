import type { Player } from '../../../types';
import { type TierEntry } from './tierConfig';

const W = 768;
const H = 1080;

function roundRect(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r);
  ctx.arcTo(x, y, x + w, y, r);
  ctx.closePath();
}

function displayName(player: Player): { first: string; last: string } {
  const first = player.firstName || player.name?.split(' ')[0] || '';
  const last = player.lastName || player.name?.split(' ').slice(1).join(' ') || '';
  return { first, last };
}

export interface CardCanvasInputs {
  player: Player;
  tier: TierEntry;
  artImage?: HTMLImageElement;
}

export function buildFrontArt({ player, tier, artImage }: CardCanvasInputs): HTMLCanvasElement {
  const c = document.createElement('canvas');
  c.width = W;
  c.height = H;
  const ctx = c.getContext('2d')!;

  const FRAME_W = 24;
  const INNER_R = 6;
  const { first, last } = displayName(player);
  const number = player.number ?? player.jerseyNumber ?? null;
  const position = (player.position || '').toUpperCase();
  const teamName = player.teamName || '';

  // 1. Outer frame — dark graphite gradient
  const frame = ctx.createLinearGradient(0, 0, W, H);
  frame.addColorStop(0, '#1a1b22');
  frame.addColorStop(0.3, '#13141a');
  frame.addColorStop(0.7, '#101118');
  frame.addColorStop(1, '#0e0f16');
  ctx.fillStyle = frame;
  ctx.fillRect(0, 0, W, H);

  // Frame grain
  for (let i = 0; i < 12000; i++) {
    ctx.fillStyle = `rgba(255,255,255,${Math.random() * 0.015})`;
    ctx.fillRect(Math.random() * W, Math.random() * H, 1, 1);
  }

  const artX = FRAME_W;
  const artY = FRAME_W;
  const artW = W - FRAME_W * 2;
  const artH = H - FRAME_W * 2;

  // 2. Bevel
  ctx.strokeStyle = 'rgba(200, 205, 220, 0.12)';
  ctx.lineWidth = 1;
  roundRect(ctx, artX - 1, artY - 1, artW + 2, artH + 2, INNER_R + 1);
  ctx.stroke();
  ctx.strokeStyle = 'rgba(0, 0, 0, 0.4)';
  roundRect(ctx, artX + 1, artY + 1, artW - 2, artH - 2, INNER_R - 1);
  ctx.stroke();

  // 3. Artwork window
  ctx.save();
  roundRect(ctx, artX, artY, artW, artH, INNER_R);
  ctx.clip();

  if (artImage) {
    const imgAspect = artImage.width / artImage.height;
    const winAspect = artW / artH;
    let sx = 0, sy = 0, sw = artImage.width, sh = artImage.height;
    if (imgAspect > winAspect) {
      sw = artImage.height * winAspect;
      sx = (artImage.width - sw) / 2;
    } else {
      sh = artImage.width / winAspect;
      sy = (artImage.height - sh) / 2;
    }
    ctx.drawImage(artImage, sx, sy, sw, sh, artX, artY, artW, artH);
  } else {
    const g = ctx.createLinearGradient(0, 0, 0, H);
    g.addColorStop(0, '#111118');
    g.addColorStop(0.55, '#0a0a12');
    g.addColorStop(1, '#050508');
    ctx.fillStyle = g;
    ctx.fillRect(artX, artY, artW, artH);

    // Initials fallback
    ctx.fillStyle = 'rgba(234, 179, 8, 0.08)';
    ctx.font = "italic 900 320px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    const initials = `${(first[0] || '?').toUpperCase()}${(last[0] || '?').toUpperCase()}`;
    ctx.fillText(initials, W / 2, H / 2 - 80);
    ctx.textAlign = 'start';
  }

  // Photo darkening gradient (bottom-up) for text legibility
  const photoDim = ctx.createLinearGradient(0, artY + artH * 0.45, 0, artY + artH);
  photoDim.addColorStop(0, 'rgba(0,0,0,0)');
  photoDim.addColorStop(1, 'rgba(0,0,0,0.78)');
  ctx.fillStyle = photoDim;
  ctx.fillRect(artX, artY, artW, artH);

  // Vignette
  const vig = ctx.createRadialGradient(W / 2, H / 2, artW * 0.3, W / 2, H / 2, artW * 0.78);
  vig.addColorStop(0, 'rgba(0,0,0,0)');
  vig.addColorStop(1, 'rgba(0,0,0,0.45)');
  ctx.fillStyle = vig;
  ctx.fillRect(artX, artY, artW, artH);

  ctx.restore();

  // 4. Top title slab — DTACHED wordmark + rarity chip
  const titleBarH = 64;
  const titleBarY = artY + 8;
  const titleGrad = ctx.createLinearGradient(0, titleBarY, 0, titleBarY + titleBarH);
  titleGrad.addColorStop(0, 'rgba(8, 8, 14, 0.95)');
  titleGrad.addColorStop(1, 'rgba(6, 6, 12, 0.92)');
  ctx.fillStyle = titleGrad;
  ctx.fillRect(artX, titleBarY, artW, titleBarH);

  ctx.fillStyle = 'rgba(180, 185, 200, 0.18)';
  ctx.fillRect(artX, titleBarY, artW, 1);
  ctx.fillStyle = 'rgba(180, 185, 200, 0.12)';
  ctx.fillRect(artX, titleBarY + titleBarH, artW, 1);

  // DTACHED wordmark
  ctx.fillStyle = '#eab308';
  ctx.font = "italic 900 30px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';
  ctx.shadowColor = 'rgba(0,0,0,0.8)';
  ctx.shadowBlur = 6;
  ctx.fillText('DTACHED', artX + 24, titleBarY + titleBarH / 2);
  ctx.shadowColor = 'transparent';
  ctx.shadowBlur = 0;

  // Rarity chip — slanted parallelogram
  const chipX = artX + artW - 180;
  const chipY = titleBarY + 15;
  const chipH = 34;
  const chipW = 160;
  ctx.save();
  ctx.beginPath();
  ctx.moveTo(chipX + 14, chipY);
  ctx.lineTo(chipX + chipW, chipY);
  ctx.lineTo(chipX + chipW - 14, chipY + chipH);
  ctx.lineTo(chipX, chipY + chipH);
  ctx.closePath();
  ctx.fillStyle = tier.chipBg;
  ctx.fill();
  ctx.strokeStyle = 'rgba(255,255,255,0.15)';
  ctx.lineWidth = 0.5;
  ctx.stroke();
  ctx.restore();

  ctx.fillStyle = tier.chipText;
  ctx.font = "900 13px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'center';
  ctx.fillText(tier.rarity, chipX + chipW / 2 - 4, chipY + chipH / 2);

  // 5. Massive jersey number, low-opacity, right side
  if (number !== null) {
    ctx.save();
    ctx.fillStyle = 'rgba(255,255,255,0.10)';
    ctx.font = "italic 900 380px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
    ctx.textBaseline = 'alphabetic';
    ctx.textAlign = 'right';
    ctx.fillText(String(number), artX + artW - 36, artY + artH - 220);
    ctx.restore();
  }

  // 6. Player name — bottom, bold italic uppercase
  const nameBaseY = artY + artH - 184;
  ctx.textAlign = 'left';
  ctx.textBaseline = 'alphabetic';

  // Position label above name
  if (position) {
    ctx.fillStyle = '#eab308';
    ctx.font = "900 16px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
    ctx.fillText(position + (number !== null ? `   #${number}` : ''), artX + 28, nameBaseY - 68);
  }

  // First name
  ctx.fillStyle = '#ffffff';
  ctx.font = "italic 900 62px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
  ctx.shadowColor = 'rgba(0,0,0,0.9)';
  ctx.shadowBlur = 10;
  ctx.shadowOffsetY = 2;
  ctx.fillText(first.toUpperCase(), artX + 28, nameBaseY - 8);

  // Last name — accent color
  ctx.fillStyle = '#eab308';
  ctx.fillText(last.toUpperCase(), artX + 28, nameBaseY + 50);
  ctx.shadowColor = 'transparent';
  ctx.shadowBlur = 0;
  ctx.shadowOffsetY = 0;

  // Team name
  if (teamName) {
    ctx.fillStyle = '#a8a8b8';
    ctx.font = "700 13px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
    ctx.fillText(teamName.toUpperCase(), artX + 28, nameBaseY + 74);
  }

  // 7. Stats row
  const metaH = 56;
  const metaY = artY + artH - metaH;
  ctx.fillStyle = 'rgba(5, 5, 10, 0.96)';
  ctx.fillRect(artX, metaY, artW, metaH);
  ctx.fillStyle = 'rgba(180, 185, 200, 0.15)';
  ctx.fillRect(artX, metaY, artW, 1);

  const stats = [
    { label: 'TD', val: player.totalTouchdowns ?? 0 },
    { label: 'YDS', val: player.totalYards ?? 0 },
    { label: 'REC', val: player.totalCatches ?? 0 },
    { label: 'INT', val: player.totalInterceptions ?? 0 },
  ];
  const cellW = artW / stats.length;
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'center';
  stats.forEach((s, i) => {
    const cx = artX + cellW * (i + 0.5);
    ctx.fillStyle = '#ffffff';
    ctx.font = "900 22px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
    ctx.fillText(String(s.val), cx, metaY + 22);
    ctx.fillStyle = '#6e6e7e';
    ctx.font = "800 10px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
    ctx.fillText(s.label, cx, metaY + 42);
    // divider
    if (i < stats.length - 1) {
      ctx.fillStyle = 'rgba(180,185,200,0.12)';
      ctx.fillRect(artX + cellW * (i + 1), metaY + 10, 1, metaH - 20);
    }
  });

  return c;
}

export function buildBackArt(tier: TierEntry): HTMLCanvasElement {
  const c = document.createElement('canvas');
  c.width = W;
  c.height = H;
  const ctx = c.getContext('2d')!;

  const g = ctx.createLinearGradient(0, 0, 0, H);
  g.addColorStop(0, tier.backGradTop);
  g.addColorStop(0.55, tier.backGradMid);
  g.addColorStop(1, tier.backGradBottom);
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, W, H);

  // Diagonal streaks
  ctx.strokeStyle = 'rgba(255,255,255,0.04)';
  for (let i = -H; i < W; i += 22) {
    ctx.beginPath();
    ctx.moveTo(i, 0);
    ctx.lineTo(i + H, H);
    ctx.stroke();
  }

  // Logo mark
  ctx.fillStyle = '#eab308';
  ctx.font = "italic 900 84px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.shadowColor = 'rgba(0,0,0,0.6)';
  ctx.shadowBlur = 20;
  ctx.fillText('DTACHED', W / 2, H / 2 - 40);
  ctx.shadowColor = 'transparent';
  ctx.shadowBlur = 0;

  // Tier label
  ctx.fillStyle = tier.chipBg;
  ctx.font = "900 26px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText(tier.label.toUpperCase(), W / 2, H / 2 + 40);

  ctx.fillStyle = 'rgba(255,255,255,0.55)';
  ctx.font = "700 14px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText(tier.sublabel.toUpperCase(), W / 2, H / 2 + 74);

  // Bottom footer
  ctx.fillStyle = 'rgba(255,255,255,0.35)';
  ctx.font = "800 12px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText('OFFICIAL PLAYER CARD', W / 2, H - 60);

  ctx.textAlign = 'start';
  return c;
}
