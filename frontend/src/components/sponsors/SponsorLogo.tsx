import { useState } from 'react';
import { useLanguage } from '../../lib/LanguageContext';
import type { PublicSponsor } from '../../types/sponsorPlacement';

interface SponsorLogoProps {
  sponsor: PublicSponsor;
  /** Tailwind class controlling the visible logo/name box. */
  className?: string;
  /** Tailwind class applied to the <img> itself (sizing, object-fit). */
  imgClassName?: string;
  /** Optional small label text for a11y / title tooltip. Defaults to "Visit website". */
  textClassName?: string;
}

/**
 * Renders a sponsor logo with graceful fallback to the sponsor name if the
 * image is missing or fails to load. Wraps in an external <a> when a
 * `websiteUrl` is present, always with `target="_blank" rel="noopener noreferrer"`.
 *
 * J.7 will later intercept the click for tracking via a backend endpoint —
 * until then we link straight to the advertiser's site.
 */
export function SponsorLogo({
  sponsor,
  className = '',
  imgClassName = 'max-h-12 max-w-[160px] w-auto h-auto object-contain',
  textClassName = 'text-sm font-semibold text-zinc-100',
}: SponsorLogoProps) {
  const { t } = useLanguage();
  const [imageFailed, setImageFailed] = useState(false);

  const showImage = !!sponsor.logoUrl && !imageFailed;
  const label = t('sponsors.visit_website');

  const content = showImage ? (
    <img
      src={sponsor.logoUrl ?? ''}
      alt={sponsor.name}
      loading="lazy"
      onError={() => setImageFailed(true)}
      className={imgClassName}
    />
  ) : (
    <span className={textClassName}>{sponsor.name}</span>
  );

  if (sponsor.websiteUrl) {
    return (
      <a
        href={sponsor.websiteUrl}
        target="_blank"
        rel="noopener noreferrer"
        aria-label={`${sponsor.name} — ${label}`}
        title={label}
        className={`inline-flex items-center justify-center transition-opacity hover:opacity-80 ${className}`}
      >
        {content}
      </a>
    );
  }

  return (
    <span
      aria-label={sponsor.name}
      className={`inline-flex items-center justify-center ${className}`}
    >
      {content}
    </span>
  );
}
