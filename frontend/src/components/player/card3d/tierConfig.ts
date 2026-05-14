/**
 * Tier config — mirrors `TIER_DATA` + frame pattern map from
 * `/Users/josh/Desktop/Raredrop Clone/demo.html`.
 *
 * Public `CardTier` stays numeric (1..4) so the rest of the app keeps working.
 * Internally we map 1→common, 2→rare, 3→legendary, 4→gold to match demo slugs.
 */

export type CardTier = 1 | 2 | 3 | 4;

export type CardRarity = 'STANDARD' | 'PREMIUM' | 'EPIC' | 'LEGENDARY';

/** Demo slug for the tier — used when porting shader / color tables. */
export type CardTierSlug = 'common' | 'rare' | 'legendary' | 'gold';

/** Frame shader dispatch: 0 = plain metal, 1 = liquid flow, 2 = aurora. */
export type FramePattern = 0 | 1 | 2;

export interface TierBackStat {
  label: string;
  value: string;
}

export interface TierEntry {
  tier: CardTier;
  slug: CardTierSlug;
  rarity: CardRarity;
  /** Display label used for the UI tab + preview strip. */
  label: string;
  sublabel: string;
  /** Whether the tier is functionally unlocked (Phase 1: only tier 1). */
  locked: boolean;

  // ── Frame shader ─────────────────────────────────────────────────
  pattern: FramePattern;
  colorA: string;
  colorB: string;

  // ── Back-face placeholders (demo values; overridden by Player data where present) ──
  backStats: TierBackStat[];
  bio: string;
  serial: string;
  edition: string;

  /** When true, front-face jersey + last name are drawn with a warm gold gradient. */
  goldText: boolean;

  /**
   * Solid accent color for the front-face outlined design — year stamp stroke,
   * corner outline, QB pill text, HEIGHT block, LASTNAME fill, jersey stroke.
   * Tier 4 (`#eab308`) matches the PSD's yellow. Lower tiers swap to their
   * accent hue for parity.
   */
  frontAccentColor: string;
}

const BASE_BACK_STATS: TierBackStat[] = [
  { label: 'Height', value: "5'11\"" },
  { label: 'Weight', value: '178 LB' },
  { label: 'Hand', value: 'LEFT' },
  { label: '40-YD', value: '4.72s' },
  { label: 'Age', value: '17' },
  { label: 'Division', value: 'U18 M' },
];

const BASE_BIO =
  "Left-footed QB out of Montréal-Nord. Joined the 7v7 circuit in 2024. Known for quick reads and a willingness to run the option when the pocket breaks.";

const BASE_EDITION = '1ST EDITION · JUN 2026';

export const TIERS: Record<CardTier, TierEntry> = {
  1: {
    tier: 1,
    slug: 'common',
    rarity: 'STANDARD',
    label: 'Standard',
    sublabel: 'Metal',
    locked: false,
    pattern: 0,
    colorA: '#1a1c22',
    colorB: '#9097a3',
    backStats: BASE_BACK_STATS,
    bio: BASE_BIO,
    serial: '2,317 / 10,000',
    edition: BASE_EDITION,
    goldText: false,
    frontAccentColor: '#cbd5e1',
  },
  2: {
    tier: 2,
    slug: 'rare',
    rarity: 'PREMIUM',
    label: 'Premium',
    sublabel: 'Aurora',
    locked: true,
    pattern: 2,
    colorA: '#4c1d95',
    colorB: '#c084fc',
    backStats: BASE_BACK_STATS,
    bio: BASE_BIO,
    serial: '087 / 500',
    edition: BASE_EDITION,
    goldText: false,
    frontAccentColor: '#c084fc',
  },
  3: {
    tier: 3,
    slug: 'legendary',
    rarity: 'EPIC',
    label: 'Epic',
    sublabel: 'Liquid Flow',
    locked: true,
    pattern: 1,
    colorA: '#1b1b5c',
    colorB: '#7ad8ff',
    backStats: BASE_BACK_STATS,
    bio: BASE_BIO,
    serial: '001 / 50',
    edition: BASE_EDITION,
    goldText: false,
    frontAccentColor: '#7ad8ff',
  },
  4: {
    tier: 4,
    slug: 'gold',
    rarity: 'LEGENDARY',
    label: 'Legendary',
    sublabel: 'Gold Foil',
    locked: true,
    pattern: 1,
    colorA: '#8b6914',
    colorB: '#ffd76b',
    backStats: BASE_BACK_STATS,
    bio: BASE_BIO,
    serial: '001 / 10',
    edition: BASE_EDITION,
    goldText: true,
    frontAccentColor: '#eab308',
  },
};
