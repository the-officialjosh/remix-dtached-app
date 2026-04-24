import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/**
 * TEAM_PAGE — small card consistent with the team sidebar.
 * Single sponsor (first of the placement list) with a desaturated logo that
 * regains color on hover.
 */
export function TeamPageSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  if (sponsors.length === 0) return null;
  const sponsor = sponsors[0];

  return (
    <section
      aria-label={t('sponsors.region.team_page')}
      className="w-full my-6 lg:my-8 bg-zinc-900/30 backdrop-blur-sm border border-zinc-800/50 rounded-lg p-4 flex flex-col items-center gap-2 text-center"
    >
      <span className="text-[10px] lg:text-xs uppercase tracking-[0.2em] text-zinc-500">
        {t('sponsors.sponsored_by')}
      </span>
      <SponsorLogo
        sponsor={sponsor}
        imgClassName="max-h-12 max-w-[140px] w-auto h-auto object-contain opacity-80 grayscale hover:grayscale-0 hover:opacity-100 transition-all duration-300"
      />
      <span className="text-sm font-medium text-zinc-200">{sponsor.name}</span>
      {sponsor.websiteUrl && (
        <a
          href={`/api/public/sponsors/placements/${sponsor.placementId}/click`}
          target="_blank"
          rel="noopener noreferrer"
          aria-label={`${sponsor.name} — ${t('sponsors.visit_website')}`}
          className="text-xs text-zinc-400 hover:text-zinc-200 underline-offset-2 hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-yellow-500 focus-visible:ring-offset-2 focus-visible:ring-offset-zinc-900 rounded"
        >
          {t('sponsors.visit_website')}
        </a>
      )}
    </section>
  );
}
