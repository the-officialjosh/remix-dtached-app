export type CardTier = 1 | 2 | 3 | 4;

export type CardFinish = 'standard' | 'holo' | 'prism' | 'gold';

export type CardRarity = 'COMMON' | 'RARE' | 'EPIC' | 'LEGENDARY';

export interface TierEntry {
  tier: CardTier;
  finish: CardFinish;
  rarity: CardRarity;
  label: string;
  sublabel: string;
  locked: boolean;
  chipBg: string;
  chipText: string;
  backGradTop: string;
  backGradMid: string;
  backGradBottom: string;
}

export const TIERS: Record<CardTier, TierEntry> = {
  1: {
    tier: 1,
    finish: 'standard',
    rarity: 'COMMON',
    label: 'Rookie',
    sublabel: 'Unverified',
    locked: false,
    chipBg: '#e8e8ef',
    chipText: '#000000',
    backGradTop: '#0c0320',
    backGradMid: '#2a0f5e',
    backGradBottom: '#070218',
  },
  2: {
    tier: 2,
    finish: 'holo',
    rarity: 'RARE',
    label: 'Verified',
    sublabel: 'Holographic',
    locked: true,
    chipBg: '#9a55ff',
    chipText: '#ffffff',
    backGradTop: '#1a0a3a',
    backGradMid: '#4a1e8a',
    backGradBottom: '#0a0418',
  },
  3: {
    tier: 3,
    finish: 'prism',
    rarity: 'EPIC',
    label: 'Premium',
    sublabel: 'Prism Finish',
    locked: true,
    chipBg: '#ff4dd2',
    chipText: '#ffffff',
    backGradTop: '#2a0838',
    backGradMid: '#6e1a78',
    backGradBottom: '#0e0220',
  },
  4: {
    tier: 4,
    finish: 'gold',
    rarity: 'LEGENDARY',
    label: 'Legendary',
    sublabel: 'Gold Foil',
    locked: true,
    chipBg: '#ffb000',
    chipText: '#000000',
    backGradTop: '#2a1a00',
    backGradMid: '#8a5a00',
    backGradBottom: '#1a1000',
  },
};

export function getFinishSettings(finish: CardFinish) {
  switch (finish) {
    case 'holo':
      return { foilRest: 0.0, foilMax: 1.0, hueSat: 0.44 };
    case 'gold':
      return { foilRest: 0.0, foilMax: 0.6, hueSat: 0.15 };
    case 'prism':
      return { foilRest: 0.0, foilMax: 0.8, hueSat: 0.6 };
    case 'standard':
    default:
      return { foilRest: 0.0, foilMax: 0.0, hueSat: 0.44 };
  }
}
