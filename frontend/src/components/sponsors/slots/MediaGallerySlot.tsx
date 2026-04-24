import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * MEDIA_GALLERY — tile sized to fit a media gallery grid (square-ish).
 * Single sponsor per render; if multiple are placed, the first (deterministic
 * by backend ordering) is shown — D-group can vary the starting index per
 * gallery tile if richer rotation is desired later. Desaturated treatment.
 */
export function MediaGallerySlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;
  const sponsor = sponsors[0];

  return (
    <section
      aria-label={t('sponsors.region.media_gallery')}
      className="aspect-square w-full my-6 lg:my-8 bg-zinc-900/30 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-4 flex flex-col items-center justify-center gap-2"
    >
      <span className="text-[10px] lg:text-xs uppercase tracking-[0.2em] text-zinc-500">
        {t('sponsors.sponsored_by')}
      </span>
      <SponsorLogo
        sponsor={sponsor}
        imgClassName="max-h-20 max-w-[80%] w-auto h-auto object-contain opacity-80 grayscale hover:grayscale-0 hover:opacity-100 transition-all duration-300"
      />
    </section>
  );
}
