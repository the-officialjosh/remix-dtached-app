import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * RECAP_SECTION — inline horizontal row meant to appear between recap paragraphs.
 * "Partners" label + up to 3 desaturated logos, bracketed by soft horizontal
 * rules so the row reads as editorial furniture rather than an ad block.
 */
export function RecapSectionSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;
  const visible = sponsors.slice(0, 3);

  return (
    <section
      aria-label={t('sponsors.region.recap_section')}
      className="w-full my-6 lg:my-8"
    >
      <div className="flex flex-wrap items-center justify-center gap-x-6 gap-y-3 border-t border-b border-zinc-800/50 py-4">
        <span className="text-[10px] lg:text-xs uppercase tracking-[0.2em] text-zinc-500">
          {t('sponsors.partners')}
        </span>
        {visible.map((sponsor) => (
          <SponsorLogo
            key={sponsor.placementId}
            sponsor={sponsor}
            imgClassName="max-h-10 max-w-[140px] w-auto h-auto object-contain opacity-80 grayscale hover:grayscale-0 hover:opacity-100 transition-all duration-300"
          />
        ))}
      </div>
    </section>
  );
}
