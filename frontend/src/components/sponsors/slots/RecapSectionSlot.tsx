import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * RECAP_SECTION — inline horizontal row meant to appear between recap paragraphs.
 * "Partners" label + up to 3 logos.
 */
export function RecapSectionSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;
  const visible = sponsors.slice(0, 3);

  return (
    <div className="w-full my-6">
      <div className="flex flex-wrap items-center justify-center gap-x-6 gap-y-3 border-t border-b border-zinc-800/50 py-4">
        <span className="font-black uppercase italic tracking-tighter text-xs text-zinc-400">
          {t('sponsors.partners')}
        </span>
        {visible.map((sponsor) => (
          <SponsorLogo
            key={sponsor.placementId}
            sponsor={sponsor}
            imgClassName="max-h-10 max-w-[140px] w-auto h-auto object-contain"
          />
        ))}
      </div>
    </div>
  );
}
