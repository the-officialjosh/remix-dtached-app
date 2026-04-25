import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import { SponsorFade } from '../SponsorFade';
import { useRotatingWindow } from '../useRotatingWindow';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/** Visible cap — HERO stays tastefully small so it doesn't overshadow event content. */
const HERO_WINDOW = 3;
/** Rotation tick. Slow enough that users don't feel a ticker-tape banner. */
const HERO_ROTATE_MS = 8000;

/**
 * HERO — full-width section near the top of the event page.
 *
 * Density-capped at 3 logos on screen at once. If more than 3 HERO placements
 * exist we rotate gently every 8s, cross-fading between windows and respecting
 * `prefers-reduced-motion`. HERO is the only slot where logos render in full
 * color (it's the premium placement).
 */
export function HeroSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  const visible = useRotatingWindow(sponsors, HERO_WINDOW, HERO_ROTATE_MS);

  if (sponsors.length === 0) return null;

  const fadeKey = visible.map((s) => s.placementId).join('|');

  return (
    <section
      aria-label={t('sponsors.region.hero')}
      className="w-full my-6 lg:my-8 bg-zinc-900/30 backdrop-blur-sm border border-zinc-800/50 rounded-xl px-4 py-4 lg:py-5"
    >
      <div className="flex flex-col items-center gap-3 lg:flex-row lg:justify-center lg:gap-8">
        <span className="text-[10px] lg:text-xs uppercase tracking-[0.2em] text-zinc-500">
          {t('sponsors.presented_by')}
        </span>
        <SponsorFade
          windowKey={fadeKey}
          className="grid grid-cols-2 gap-4 lg:flex lg:flex-wrap lg:items-center lg:gap-8"
        >
          {visible.map((sponsor) => (
            <SponsorLogo
              key={sponsor.placementId}
              sponsor={sponsor}
              imgClassName="max-h-12 lg:max-h-14 max-w-[140px] lg:max-w-[180px] w-auto h-auto object-contain"
            />
          ))}
        </SponsorFade>
      </div>
    </section>
  );
}
