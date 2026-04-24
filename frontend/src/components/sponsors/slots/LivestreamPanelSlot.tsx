import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * LIVESTREAM_PANEL — vertical sidebar tile meant to sit beside the livestream
 * video player. Stacks logo + website link centered.
 */
export function LivestreamPanelSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;

  return (
    <div className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-4 flex flex-col gap-3">
      <span className="font-black uppercase italic tracking-tighter text-xs text-zinc-400 text-center">
        {t('sponsors.sponsored_by')}
      </span>
      <div className="flex flex-col items-center gap-3">
        {sponsors.map((sponsor) => (
          <div key={sponsor.placementId} className="flex flex-col items-center gap-1">
            <SponsorLogo
              sponsor={sponsor}
              imgClassName="max-h-16 max-w-[180px] w-auto h-auto object-contain"
            />
            {sponsor.websiteUrl && (
              <a
                href={sponsor.websiteUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="text-xs text-zinc-400 hover:text-zinc-200 underline-offset-2 hover:underline"
              >
                {t('sponsors.visit_website')}
              </a>
            )}
          </div>
        ))}
      </div>
    </div>
  );
}
