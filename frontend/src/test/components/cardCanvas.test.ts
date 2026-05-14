import { describe, it, expect, beforeAll, vi } from 'vitest';
import { parseEditionYear, buildFrontArt } from '@/components/player/card3d/cardCanvas';
import { TIERS } from '@/components/player/card3d/tierConfig';
import type { Player } from '@/types/player';

// jsdom's HTMLCanvasElement doesn't have a real 2D backend, so getContext('2d')
// returns null. Install a no-op proxy that satisfies every call the front-art
// builder makes (measureText/createLinearGradient/etc. need to return plausible
// values; everything else is a void method). We don't assert on pixels — only
// on the resulting canvas dimensions and that no exceptions are thrown.
beforeAll(() => {
  type Ctx = CanvasRenderingContext2D;
  const stubCtx = new Proxy({} as Ctx, {
    get(_, key) {
      if (key === 'measureText') return () => ({ width: 50 } as TextMetrics);
      if (key === 'createLinearGradient') {
        return () => ({ addColorStop: () => {} } as unknown as CanvasGradient);
      }
      if (key === 'createPattern') return () => null;
      // Mutable state we let through (assignments are no-ops):
      if (typeof key === 'string' && /^(fillStyle|strokeStyle|font|textAlign|textBaseline|filter|globalAlpha|lineWidth|shadowColor|shadowBlur|shadowOffsetY)$/.test(key)) {
        return '';
      }
      return () => {};
    },
    set: () => true,
  });
  (HTMLCanvasElement.prototype as unknown as { getContext: unknown }).getContext = vi.fn(() => stubCtx);
});

function makePlayer(o: Partial<Player> = {}): Player {
  return {
    id: 1,
    name: '',
    teamName: '',
    number: 0,
    position: '',
    totalYards: 0,
    totalCatches: 0,
    totalInterceptions: 0,
    totalTouchdowns: 0,
    ...o,
  } as Player;
}

describe('parseEditionYear', () => {
  it('extracts a 4-digit year', () => {
    expect(parseEditionYear('1ST EDITION · JUN 2026')).toBe('2026');
  });

  it('returns empty string when no 4-digit run is present', () => {
    expect(parseEditionYear('1ST EDITION')).toBe('');
    expect(parseEditionYear('')).toBe('');
  });

  it('tolerates undefined / null', () => {
    expect(parseEditionYear(undefined)).toBe('');
    expect(parseEditionYear(null)).toBe('');
  });
});

describe('buildFrontArt', () => {
  it('returns a 768×1080 canvas', () => {
    const c = buildFrontArt({
      player: makePlayer({
        firstName: 'Jean',
        lastName: 'Tremblay',
        number: 7,
        position: 'QB',
        height: `5'11"`,
        city: 'Montréal',
        provinceState: 'QC',
      }),
      tier: TIERS[1],
    });
    expect(c.width).toBe(768);
    expect(c.height).toBe(1080);
  });

  it('tolerates a minimal player (no height, city, jersey, photo)', () => {
    expect(() => buildFrontArt({ player: makePlayer(), tier: TIERS[1] })).not.toThrow();
  });

  it('renders for every tier without throwing', () => {
    const p = makePlayer({
      firstName: 'Jean',
      lastName: 'Tremblay',
      number: 7,
      position: 'QB',
    });
    for (const t of [1, 2, 3, 4] as const) {
      expect(() => buildFrontArt({ player: p, tier: TIERS[t] })).not.toThrow();
    }
  });
});
