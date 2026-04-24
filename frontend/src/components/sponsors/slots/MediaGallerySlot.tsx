import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * MEDIA_GALLERY — tile sized to fit a media gallery grid (square-ish).
 * Shows one sponsor per instance; takes the first if multiple are placed
 * (J.5 may add rotation).
 */
export function MediaGallerySlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;
  const sponsor = sponsors[0];

  return (
    <div className="aspect-square w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-4 flex flex-col items-center justify-center gap-2">
      <span className="font-black uppercase italic tracking-tighter text-xs text-zinc-400">
        {t('sponsors.sponsored_by')}
      </span>
      <SponsorLogo
        sponsor={sponsor}
        imgClassName="max-h-20 max-w-[80%] w-auto h-auto object-contain"
      />
    </div>
  );
}
