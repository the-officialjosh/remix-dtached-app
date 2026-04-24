import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * HERO — full-width section near the top of the event page.
 * Shows up to 4 logos in a wrapping row (2 per row on mobile, inline on desktop).
 * J.5 may later add rotation/density rules.
 */
export function HeroSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;
  const visible = sponsors.slice(0, 4);

  return (
    <div className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl px-4 py-4 lg:py-5">
      <div className="flex flex-col items-center gap-3 lg:flex-row lg:justify-center lg:gap-8">
        <span className="font-black uppercase italic tracking-tighter text-xs text-zinc-400">
          {t('sponsors.presented_by')}
        </span>
        <div className="grid grid-cols-2 gap-4 lg:flex lg:flex-wrap lg:items-center lg:gap-8">
          {visible.map((sponsor) => (
            <SponsorLogo
              key={sponsor.placementId}
              sponsor={sponsor}
              imgClassName="max-h-12 lg:max-h-14 max-w-[140px] lg:max-w-[180px] w-auto h-auto object-contain"
            />
          ))}
        </div>
      </div>
    </div>
  );
}
