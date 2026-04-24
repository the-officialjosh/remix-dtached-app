import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * FOOTER — full-width horizontal bar at the page footer. Row of logos centered
 * with larger gaps and a low-contrast treatment. No frame — sits flush with
 * the surrounding footer.
 */
export function FooterSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;

  return (
    <div className="w-full py-6">
      <div className="flex flex-col items-center gap-4">
        <span className="font-black uppercase italic tracking-tighter text-xs text-zinc-500">
          {t('sponsors.our_partners')}
        </span>
        <div className="flex flex-wrap items-center justify-center gap-x-10 gap-y-6 opacity-80">
          {sponsors.map((sponsor) => (
            <SponsorLogo
              key={sponsor.placementId}
              sponsor={sponsor}
              imgClassName="max-h-10 lg:max-h-12 max-w-[140px] lg:max-w-[160px] w-auto h-auto object-contain"
            />
          ))}
        </div>
      </div>
    </div>
  );
}
