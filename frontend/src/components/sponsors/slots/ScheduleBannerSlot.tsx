import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * SCHEDULE_BANNER — narrow strip shown above/below the schedule view.
 * Cap at 2 inline logos; any remainder is summarised as "+N more" plain inline text
 * (no pill/chip UI per CLAUDE.md). Logos render desaturated so the strip recedes.
 */
export function ScheduleBannerSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;

  const visible = sponsors.slice(0, 2);
  const extra = sponsors.length - visible.length;
  const moreText = t('sponsors.more').replace('{count}', String(extra));

  return (
    <section
      aria-label={t('sponsors.region.schedule_banner')}
      className="w-full my-6 lg:my-8 bg-zinc-900/30 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-4 py-3 lg:py-4"
    >
      <div className="flex flex-wrap items-center justify-center gap-x-6 gap-y-2">
        <span className="text-[10px] lg:text-xs uppercase tracking-[0.2em] text-zinc-500">
          {t('sponsors.presented_by')}
        </span>
        {visible.map((sponsor) => (
          <SponsorLogo
            key={sponsor.placementId}
            sponsor={sponsor}
            imgClassName="max-h-8 max-w-[120px] w-auto h-auto object-contain opacity-80 grayscale hover:grayscale-0 hover:opacity-100 transition-all duration-300"
          />
        ))}
        {extra > 0 && (
          <span className="text-xs text-zinc-500">{moreText}</span>
        )}
      </div>
    </section>
  );
}
