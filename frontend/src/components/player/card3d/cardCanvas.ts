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

function displayName(player: Player): string {
  const first = player.firstName || player.name?.split(' ')[0] || '';
  const last = player.lastName || player.name?.split(' ').slice(1).join(' ') || '';
  return `${first} ${last}`.trim();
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

  const title = displayName(player) || 'PLAYER';
  const number = player.number ?? player.jerseyNumber ?? null;
  const position = (player.position || '').toUpperCase();
  const teamName = player.teamName || '';
  const editionText = player.playerTag ? `#${player.playerTag}` : (number !== null ? `#${number}` : '');

  // ─── 1. OUTER FRAME ───
  const frameFill = ctx.createLinearGradient(0, 0, W, H);
  frameFill.addColorStop(0, '#1a1b22');
  frameFill.addColorStop(0.3, '#13141a');
  frameFill.addColorStop(0.7, '#101118');
  frameFill.addColorStop(1, '#0e0f16');
  ctx.fillStyle = frameFill;
  ctx.fillRect(0, 0, W, H);

  // Frame grain
  for (let i = 0; i < 12000; i++) {
    ctx.fillStyle = `rgba(255,255,255,${Math.random() * 0.015})`;
    ctx.fillRect(Math.random() * W, Math.random() * H, 1, 1);
  }

  // ─── 2. INNER BEVEL ───
  const artX = FRAME_W;
  const artY = FRAME_W;
  const artW = W - FRAME_W * 2;
  const artH = H - FRAME_W * 2;

  ctx.strokeStyle = 'rgba(200, 205, 220, 0.12)';
  ctx.lineWidth = 1;
  roundRect(ctx, artX - 1, artY - 1, artW + 2, artH + 2, INNER_R + 1);
  ctx.stroke();
  ctx.strokeStyle = 'rgba(0, 0, 0, 0.4)';
  ctx.lineWidth = 1;
  roundRect(ctx, artX + 1, artY + 1, artW - 2, artH - 2, INNER_R - 1);
  ctx.stroke();

  // ─── 3. ARTWORK WINDOW ───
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
    g.addColorStop(0, '#030208');
    g.addColorStop(0.55, '#0a0a18');
    g.addColorStop(1, '#010006');
    ctx.fillStyle = g;
    ctx.fillRect(artX, artY, artW, artH);
  }

  // Inner shadow vignette
  const vignetteGrad = ctx.createRadialGradient(W / 2, H / 2, artW * 0.3, W / 2, H / 2, artW * 0.75);
  vignetteGrad.addColorStop(0, 'rgba(0,0,0,0)');
  vignetteGrad.addColorStop(1, 'rgba(0,0,0,0.45)');
  ctx.fillStyle = vignetteGrad;
  ctx.fillRect(artX, artY, artW, artH);

  ctx.restore();

  // ─── 4. TITLE SLAB (player name) ───
  const titleBarH = 72;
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

  ctx.fillStyle = '#f2f4f8';
  ctx.font = "italic 900 38px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';
  ctx.shadowColor = 'rgba(0,0,0,0.8)';
  ctx.shadowBlur = 8;
  ctx.shadowOffsetY = 2;
  ctx.fillText(title.toUpperCase(), artX + 24, titleBarY + titleBarH / 2);
  ctx.shadowColor = 'transparent';
  ctx.shadowBlur = 0;
  ctx.shadowOffsetY = 0;

  // ─── 5. RARITY CHIP (slanted parallelogram) ───
  const chipX = artX + artW - 185;
  const chipY = artY + 12;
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
  ctx.textAlign = 'left';
  ctx.fillText(tier.rarity, chipX + 24, chipY + chipH / 2);

  if (editionText) {
    ctx.fillStyle = tier.chipText === '#ffffff' ? 'rgba(255,255,255,0.55)' : 'rgba(0,0,0,0.45)';
    ctx.font = "700 12px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
    ctx.fillText(editionText, chipX + 24 + ctx.measureText(tier.rarity + '  ').width, chipY + chipH / 2);
  }

  // ─── 6. LORE / INFO PANEL (position · #N · team) ───
  const loreH = 135;
  const loreY = artY + artH - loreH - 12;

  const loreGrad = ctx.createLinearGradient(0, loreY, 0, loreY + loreH);
  loreGrad.addColorStop(0, 'rgba(5, 5, 10, 0.88)');
  loreGrad.addColorStop(1, 'rgba(3, 3, 8, 0.92)');
  ctx.fillStyle = loreGrad;
  roundRect(ctx, artX + 16, loreY, artW - 32, loreH, 4);
  ctx.fill();

  ctx.fillStyle = 'rgba(180, 185, 200, 0.15)';
  ctx.fillRect(artX + 16, loreY, artW - 32, 1);

  ctx.strokeStyle = 'rgba(180, 185, 200, 0.08)';
  ctx.lineWidth = 0.5;
  roundRect(ctx, artX + 16, loreY, artW - 32, loreH, 4);
  ctx.stroke();

  const loreParts: string[] = [];
  if (position) loreParts.push(position);
  if (number !== null) loreParts.push(`#${number}`);
  if (teamName) loreParts.push(teamName.toUpperCase());
  const loreText = loreParts.join('   ·   ');

  ctx.fillStyle = '#bbbec8';
  ctx.font = "italic 500 20px -apple-system, BlinkMacSystemFont, 'SF Pro Text', system-ui, sans-serif";
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';
  ctx.fillText(loreText, artX + 36, loreY + loreH / 2);

  // ─── 7. METADATA ROW (4-cell stats: TD / YDS / REC / INT) ───
  const metaH = 36;
  const metaY = artY + artH - metaH;

  ctx.fillStyle = 'rgba(5, 5, 10, 0.96)';
  ctx.fillRect(artX, metaY, artW, metaH);

  ctx.fillStyle = 'rgba(180, 185, 200, 0.12)';
  ctx.fillRect(artX, metaY, artW, 1);

  const metaCenterY = metaY + metaH / 2;
  const stats = [
    { label: 'TD', val: String(player.totalTouchdowns ?? 0) },
    { label: 'YDS', val: String(player.totalYards ?? 0) },
    { label: 'REC', val: String(player.totalCatches ?? 0) },
    { label: 'INT', val: String(player.totalInterceptions ?? 0) },
  ];
  const cellW = artW / stats.length;
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';

  stats.forEach((s, i) => {
    const cellX = artX + cellW * i;
    ctx.fillStyle = '#5e616b';
    ctx.font = "800 11px -apple-system, BlinkMacSystemFont, 'SF Pro Display', system-ui, sans-serif";
    ctx.fillText(s.label, cellX + 20, metaCenterY);
    ctx.fillStyle = '#f2f4f8';
    const labelAdvance = ctx.measureText(s.label).width + 12;
    ctx.fillText(s.val, cellX + 20 + labelAdvance, metaCenterY);

    if (i < stats.length - 1) {
      ctx.fillStyle = 'rgba(180, 185, 200, 0.12)';
      ctx.fillRect(artX + cellW * (i + 1), metaY + 8, 1, metaH - 16);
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

  ctx.strokeStyle = 'rgba(255,255,255,0.04)';
  for (let i = -H; i < W; i += 22) {
    ctx.beginPath();
    ctx.moveTo(i, 0);
    ctx.lineTo(i + H, H);
    ctx.stroke();
  }

  ctx.fillStyle = '#ffffff';
  ctx.font = "800 64px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillText('Dtached', W / 2, H / 2);

  ctx.textAlign = 'start';
  return c;
}
