import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * SCHEDULE_BANNER — narrow strip shown above/below the schedule view.
 * Shows "Presented by" + first two logos inline, with "+N more" if more exist.
 */
export function ScheduleBannerSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;

  const visible = sponsors.slice(0, 2);
  const extra = sponsors.length - visible.length;
  const moreText = t('sponsors.more').replace('{count}', String(extra));

  return (
    <div className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-4 py-3 lg:py-4">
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
