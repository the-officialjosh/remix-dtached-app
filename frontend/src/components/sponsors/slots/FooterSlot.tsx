import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/** Footers tolerate a denser row of partners than in-page slots. */
const FOOTER_CAP = 6;

/**
 * FOOTER — full-width horizontal bar at the page footer. Static row of up to
 * six desaturated logos that wraps on mobile. Extra top margin (`mt-10 lg:mt-16`)
 * to separate from whatever content sits directly above the footer. No
 * rotation — footer sponsors are a set-and-forget billboard.
 */
export function FooterSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;
  const visible = sponsors.slice(0, FOOTER_CAP);

  return (
    <section
      aria-label={t('sponsors.region.footer')}
      className="w-full mt-10 lg:mt-16 py-6"
    >
      <div className="flex flex-col items-center gap-4">
        <span className="text-[10px] lg:text-xs uppercase tracking-[0.2em] text-zinc-500">
          {t('sponsors.our_partners')}
        </span>
        <div className="flex flex-wrap items-center justify-center gap-x-10 gap-y-6">
          {visible.map((sponsor) => (
            <SponsorLogo
              key={sponsor.placementId}
              sponsor={sponsor}
              imgClassName="max-h-10 lg:max-h-12 max-w-[140px] lg:max-w-[160px] w-auto h-auto object-contain opacity-80 grayscale hover:grayscale-0 hover:opacity-100 transition-all duration-300"
            />
          ))}
        </div>
      </div>
    </section>
  );
}
