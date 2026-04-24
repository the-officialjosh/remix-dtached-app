import { useLanguage } from '../../lib/LanguageContext';

export type PaymentStatusBadgeProps = {
  status: string | null | undefined;
  className?: string;
};

const PALETTE: Record<string, string> = {
  COMPLETED: 'text-green-400 bg-green-500/10',
  PAID: 'text-green-400 bg-green-500/10',
  SUCCEEDED: 'text-green-400 bg-green-500/10',
  PENDING: 'text-orange-400 bg-orange-500/10',
  FAILED: 'text-red-400 bg-red-500/10',
  DISPUTED: 'text-red-400 bg-red-500/10',
  REFUNDED: 'text-zinc-400 bg-zinc-500/10',
  PARTIALLY_REFUNDED: 'text-zinc-400 bg-zinc-500/10',
};

const LABEL_KEY: Record<string, string> = {
  COMPLETED: 'payment.status.paid',
  PAID: 'payment.status.paid',
  SUCCEEDED: 'payment.status.paid',
  PENDING: 'payment.status.pending',
  FAILED: 'payment.status.failed',
  DISPUTED: 'payment.status.failed',
  REFUNDED: 'payment.status.refunded',
  PARTIALLY_REFUNDED: 'payment.status.partially_refunded',
};

export default function PaymentStatusBadge({ status, className = '' }: PaymentStatusBadgeProps) {
  const { t } = useLanguage();
  const normalized = (status || '').toUpperCase();
  const accent = PALETTE[normalized] || 'text-zinc-300 bg-zinc-500/10';
  const label = normalized && LABEL_KEY[normalized]
    ? t(LABEL_KEY[normalized])
    : t('payment.status.unknown');

  return (
    <span
      aria-label={`payment-status-${normalized.toLowerCase() || 'unknown'}`}
      className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${accent} ${className}`}
    >
      {label}
    </span>
  );
}
