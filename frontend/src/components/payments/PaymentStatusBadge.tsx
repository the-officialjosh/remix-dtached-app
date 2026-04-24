import type { ReactNode } from 'react';
import { CheckCircle2, Clock, XCircle, AlertTriangle, RotateCcw } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';

export type PaymentStatus =
  | 'PENDING'
  | 'COMPLETED'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'REFUNDED'
  | 'PARTIALLY_REFUNDED'
  | 'DISPUTED'
  // Registration-layer statuses (RegistrationPaymentStatus enum — issue #846)
  | 'PAID'
  | 'UNPAID'
  | (string & {});

type BadgeConfig = {
  icon: ReactNode;
  colorClass: string;
  labelKey: string;
};

const ICON_SIZE = 'w-3 h-3';

function configs(): Record<string, BadgeConfig> {
  return {
    // Stripe-layer statuses
    COMPLETED:          { icon: <CheckCircle2 className={ICON_SIZE} />, colorClass: 'text-green-400 bg-green-500/10',   labelKey: 'payments.status.completed' },
    SUCCEEDED:          { icon: <CheckCircle2 className={ICON_SIZE} />, colorClass: 'text-green-400 bg-green-500/10',   labelKey: 'payments.status.succeeded' },
    PENDING:            { icon: <Clock        className={ICON_SIZE} />, colorClass: 'text-orange-400 bg-orange-500/10', labelKey: 'payments.status.pending' },
    FAILED:             { icon: <XCircle      className={ICON_SIZE} />, colorClass: 'text-red-400 bg-red-500/10',       labelKey: 'payments.status.failed' },
    DISPUTED:           { icon: <AlertTriangle className={ICON_SIZE}/>, colorClass: 'text-red-400 bg-red-500/10',       labelKey: 'payments.status.disputed' },
    REFUNDED:           { icon: <RotateCcw    className={ICON_SIZE} />, colorClass: 'text-zinc-400 bg-zinc-500/10',    labelKey: 'payments.status.refunded' },
    PARTIALLY_REFUNDED: { icon: <RotateCcw    className={ICON_SIZE} />, colorClass: 'text-zinc-400 bg-zinc-500/10',    labelKey: 'payments.status.partially_refunded' },
    // Registration-layer statuses (RegistrationPaymentStatus enum — issue #846)
    PAID:               { icon: <CheckCircle2 className={ICON_SIZE} />, colorClass: 'text-green-400 bg-green-500/10',   labelKey: 'payments.status.paid' },
    UNPAID:             { icon: <Clock        className={ICON_SIZE} />, colorClass: 'text-orange-400 bg-orange-500/10', labelKey: 'payments.status.unpaid' },
  };
}

export type PaymentStatusBadgeProps = {
  /** Raw status string from the API — case-insensitive normalised internally. */
  status: string | null | undefined;
  className?: string;
};

/**
 * Renders a payment status badge with a paired icon and colour for
 * accessibility — colour alone is not sufficient for WCAG 1.4.1 (issue #825).
 *
 * Uses the shared {@code payments.status.*} translation keys from
 * {@code frontend/src/lib/translations/payments.ts}.
 */
export default function PaymentStatusBadge({ status, className = '' }: PaymentStatusBadgeProps) {
  const { t } = useLanguage();
  const normalized = (status ?? '').toUpperCase() as PaymentStatus;
  const cfg = configs()[normalized];

  const colorClass = cfg?.colorClass ?? 'text-zinc-300 bg-zinc-500/10';
  const label = cfg ? t(cfg.labelKey) : t('payments.status.unknown');
  const icon = cfg?.icon ?? null;

  return (
    <span
      aria-label={`payment-status-${normalized.toLowerCase() || 'unknown'}`}
      className={`inline-flex items-center gap-1 text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${colorClass} ${className}`}
    >
      {icon}
      {label}
    </span>
  );
}
