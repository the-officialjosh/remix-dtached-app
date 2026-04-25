import { useLanguage } from '../../lib/LanguageContext';

export type RegistrationPaymentSummaryProps = {
  totalRegistrations: number;
  paid: number;
  unpaid: number;
  refunded: number;
};

/**
 * Renders registration-layer payment summary counts for the coach event-registration
 * list. Counts are plain inline text — no pills or chips (UX preference).
 *
 * Mobile: stacked two-column grid.
 * Desktop: single row of four counts side by side.
 *
 * Issue #846.
 */
export default function RegistrationPaymentSummary({
  totalRegistrations,
  paid,
  unpaid,
  refunded,
}: RegistrationPaymentSummaryProps) {
  const { t } = useLanguage();

  return (
    <section
      aria-label={t('registrations.summary.title')}
      className="grid grid-cols-2 gap-3 lg:flex lg:gap-6"
    >
      <SummaryItem
        label={t('registrations.summary.total')}
        value={totalRegistrations}
        valueClass="text-white"
      />
      <SummaryItem
        label={t('registrations.summary.paid')}
        value={paid}
        valueClass="text-green-400"
      />
      <SummaryItem
        label={t('registrations.summary.unpaid')}
        value={unpaid}
        valueClass="text-orange-400"
      />
      <SummaryItem
        label={t('registrations.summary.refunded')}
        value={refunded}
        valueClass="text-zinc-400"
      />
    </section>
  );
}

function SummaryItem({
  label,
  value,
  valueClass,
}: {
  label: string;
  value: number;
  valueClass: string;
}) {
  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-4">
      <p className={`text-2xl font-black ${valueClass}`}>{value}</p>
      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">
        {label}
      </p>
    </div>
  );
}
