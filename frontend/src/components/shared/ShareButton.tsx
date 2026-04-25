import { useState } from 'react';
import { useLanguage } from '../../lib/LanguageContext';

/**
 * One-tap share/copy-link control used on public event/team/player/rankings
 * pages. Plan F.9 (#784).
 *
 * Uses Web Share API on phones (navigator.share) so users land in the native
 * share sheet; falls back to clipboard on desktop with a brief "copied"
 * confirmation. We treat the absence of navigator.share as the common case
 * because most shares happen from mobile.
 */

interface Props {
  title: string;
  url?: string;
  className?: string;
}

export default function ShareButton({ title, url, className }: Props) {
  const { t } = useLanguage();
  const [copied, setCopied] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const share = async () => {
    const shareUrl = url ?? (typeof window !== 'undefined' ? window.location.href : '');
    setError(null);
    if (typeof navigator !== 'undefined' && 'share' in navigator) {
      try {
        await (navigator as Navigator & {
          share: (data: ShareData) => Promise<void>;
        }).share({ title, url: shareUrl });
        return;
      } catch {
        // User cancelled or share unavailable — fall through to clipboard.
      }
    }
    try {
      await navigator.clipboard.writeText(shareUrl);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1500);
    } catch {
      setError(t('share.error.copy'));
    }
  };

  return (
    <button
      type="button"
      onClick={share}
      className={
        className ??
        'px-3 py-1.5 rounded-full text-xs font-bold uppercase tracking-wider bg-zinc-900/60 border border-zinc-800 text-zinc-200 hover:border-yellow-500/50 hover:text-yellow-400 transition'
      }
      aria-label={t('share.aria')}
    >
      {copied
        ? t('share.copied')
        : error
          ? error
          : t('share.cta')}
    </button>
  );
}
