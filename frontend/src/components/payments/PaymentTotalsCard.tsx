import { useLanguage } from '../../lib/LanguageContext';

export type PaymentTotals = {
  totalCount: number;
  totalRevenueCents: number;
  pendingCount: number;
  completedCount: number;
  refundedCount: number;
};

export type PaymentTotalsCardProps = {
  totals: PaymentTotals;
  currency?: string;
  className?: string;
};

function formatRevenue(cents: number, currency = 'CAD') {
  return `$${(cents / 100).toFixed(2)} ${currency}`;
}

/**
 * Totals summary strip for the coach payment dashboard (issue #825).
 *
 * Renders plain inline numbers — no pills or chips (user preference).
 * Uses the shared {@code payments.totals.*} translation keys.
 */
export default function PaymentTotalsCard({
  totals,
  currency = 'CAD',
  className = '',
}: PaymentTotalsCardProps) {
  const { t } = useLanguage();

  return (
    <div className={`grid grid-cols-2 lg:grid-cols-4 gap-3 ${className}`}>
      <Stat
        label={t('payments.totals.revenue')}
        value={formatRevenue(totals.totalRevenueCents, currency)}
        accent="text-yellow-400"
      />
      <Stat
        label={t('payments.totals.completed')}
        value={String(totals.completedCount)}
        accent="text-green-400"
      />
      <Stat
        label={t('payments.totals.pending')}
        value={String(totals.pendingCount)}
        accent="text-orange-400"
      />
      <Stat
        label={t('payments.totals.refunded')}
        value={String(totals.refundedCount)}
        accent="text-zinc-300"
      />
    </div>
  );
}

function Stat({
  label,
  value,
  accent,
}: {
  label: string;
  value: string;
  accent: string;
}) {
  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4">
      <p className={`text-xl font-black ${accent}`}>{value}</p>
      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">
        {label}
      </p>
    </div>
  );
}
