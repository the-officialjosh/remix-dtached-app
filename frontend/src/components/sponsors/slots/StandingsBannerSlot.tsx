import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * STANDINGS_BANNER — narrow strip shown above/below the standings grid.
 * Same pattern as ScheduleBanner, slightly tighter vertical padding.
 */
export function StandingsBannerSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;

  const visible = sponsors.slice(0, 2);
  const extra = sponsors.length - visible.length;
  const moreText = t('sponsors.more').replace('{count}', String(extra));

  return (
    <div className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-4 py-2.5 lg:py-3">
      <div className="flex flex-wrap items-center justify-center gap-x-6 gap-y-2">
        <span className="font-black uppercase italic tracking-tighter text-xs text-zinc-400">
          {t('sponsors.presented_by')}
        </span>
        {visible.map((sponsor) => (
          <SponsorLogo
            key={sponsor.placementId}
            sponsor={sponsor}
            imgClassName="max-h-8 max-w-[120px] w-auto h-auto object-contain"
          />
        ))}
        {extra > 0 && (
          <span className="text-xs text-zinc-500">{moreText}</span>
        )}
      </div>
    </div>
  );
}
