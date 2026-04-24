import { useLanguage } from '../../../lib/LanguageContext';
import { SponsorLogo } from '../SponsorLogo';
import { SponsorFade } from '../SponsorFade';
import { useRotatingWindow } from '../useRotatingWindow';
import type { PublicSponsor } from '../../../types/sponsorPlacement';

export interface SponsorSlotProps {
  sponsors: PublicSponsor[];
}

/** Single visible sponsor at a time — the panel is narrow by design. */
const LIVESTREAM_WINDOW = 1;
/** Slower rotation than HERO — sidebar sponsors linger to avoid distraction from the stream. */
const LIVESTREAM_ROTATE_MS = 12000;

/**
 * LIVESTREAM_PANEL — vertical sidebar tile meant to sit beside the livestream
 * video player. Shows one sponsor at a time; rotates every 12s if multiple are
 * placed. Desaturated-by-default treatment so it doesn't compete with the
 * live feed. Margin is `my-0` — this slot sits in a pre-sized sidebar.
 */
export function LivestreamPanelSlot({ sponsors }: SponsorSlotProps) {
  const { t } = useLanguage();
  const visible = useRotatingWindow(sponsors, LIVESTREAM_WINDOW, LIVESTREAM_ROTATE_MS);

  if (sponsors.length === 0) return null;
  const current = visible[0];
  if (!current) return null;

  return (
    <section
      aria-label={t('sponsors.region.livestream_panel')}
      className="w-full my-0 bg-zinc-900/30 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-4 flex flex-col gap-3"
    >
      <span className="text-[10px] lg:text-xs uppercase tracking-[0.2em] text-zinc-500 text-center">
        {t('sponsors.sponsored_by')}
      </span>
      <SponsorFade windowKey={current.placementId} className="flex flex-col items-center gap-3">
        <div className="flex flex-col items-center gap-1">
          <SponsorLogo
            sponsor={current}
            imgClassName="max-h-16 max-w-[180px] w-auto h-auto object-contain opacity-80 grayscale hover:grayscale-0 hover:opacity-100 transition-all duration-300"
          />
          {current.websiteUrl && (
            <a
              href={`/api/public/sponsors/placements/${current.placementId}/click`}
              target="_blank"
              rel="noopener noreferrer"
              aria-label={`${current.name} — ${t('sponsors.visit_website')}`}
              className="text-xs text-zinc-400 hover:text-zinc-200 underline-offset-2 hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-yellow-500 focus-visible:ring-offset-2 focus-visible:ring-offset-zinc-900 rounded"
            >
              {t('sponsors.visit_website')}
            </a>
          )}
        </div>
      </SponsorFade>
    </section>
  );
}
