import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * TEAM_PAGE — small card consistent with the team sidebar.
 * Shows a single sponsor (first of the placement list): logo + name + link.
 */
export function TeamPageSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;
  const sponsor = sponsors[0];

  return (
    <div className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg p-4 flex flex-col items-center gap-2 text-center">
      <span className="font-black uppercase italic tracking-tighter text-xs text-zinc-400">
        {t('sponsors.sponsored_by')}
      </span>
      <SponsorLogo
        sponsor={sponsor}
        imgClassName="max-h-12 max-w-[140px] w-auto h-auto object-contain"
      />
      <span className="text-sm font-medium text-zinc-200">{sponsor.name}</span>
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
  );
}
