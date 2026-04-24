import { RotateCcw } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';

export type RefundBannerProps = {
  refundReason: string;
  refundedAt: string | null | undefined;
  className?: string;
};

function formatDate(iso: string | null | undefined): string {
  if (!iso) return '';
  return new Date(iso).toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

/**
 * Compact inline banner that surfaces refund information below a payment row.
 * Shown only when {@code refundReason} is present. Uses
 * {@code payments.refund.*} translation keys (issue #825).
 */
export default function RefundBanner({ refundReason, refundedAt, className = '' }: RefundBannerProps) {
  const { t } = useLanguage();
  const dateLabel = refundedAt ? ` · ${t('payments.refund.refundedOn')} ${formatDate(refundedAt)}` : '';

  return (
    <p
      role="note"
      className={`inline-flex items-center gap-1 text-[10px] text-zinc-400 mt-1 ${className}`}
    >
      <RotateCcw className="w-3 h-3 shrink-0" />
      <span>
        <span className="font-bold uppercase tracking-widest">
          {t('payments.refund.bannerLabel')}:
        </span>{' '}
        {refundReason}
        {dateLabel}
      </span>
    </p>
  );
}
