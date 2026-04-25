import { useLanguage } from '../../lib/LanguageContext';
import PaymentStatusBadge from './PaymentStatusBadge';
import RefundBanner from './RefundBanner';

export type PaymentEntry = {
  id: number;
  amountCents: number | null;
  currency: string | null;
  status: string | null;
  paymentType: string | null;
  playerName: string | null;
  teamName: string | null;
  eventName: string | null;
  description: string | null;
  paymentDate: string | null;
  completedAt: string | null;
  refundedAt: string | null;
  refundReason: string | null;
};

export type PaymentTransactionTableProps = {
  payments: PaymentEntry[];
};

function formatCurrency(cents: number | null | undefined, currency = 'CAD') {
  return `$${((cents || 0) / 100).toFixed(2)} ${currency}`;
}

function formatDate(iso: string | null | undefined) {
  if (!iso) return '—';
  return new Date(iso).toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

/**
 * Responsive payment transaction table for the coach dashboard (issue #825).
 *
 * Desktop: full table layout (lg+ breakpoint).
 * Mobile: stacked card layout (below lg).
 * Uses {@code payments.table.headers.*} translation keys.
 */
export default function PaymentTransactionTable({ payments }: PaymentTransactionTableProps) {
  const { t } = useLanguage();

  return (
    <>
      {/* Desktop table — hidden on mobile */}
      <div className="hidden lg:block bg-zinc-900/40 backdrop-blur-sm rounded-xl overflow-hidden border border-zinc-800/50">
        <table className="w-full text-left">
          <thead>
            <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
              <th className="px-4 py-3">{t('payments.table.headers.date')}</th>
              <th className="px-4 py-3">{t('payments.table.headers.team')}</th>
              <th className="px-4 py-3">{t('payments.table.headers.player')}</th>
              <th className="px-4 py-3">{t('payments.table.headers.event')}</th>
              <th className="px-4 py-3">{t('payments.table.headers.type')}</th>
              <th className="px-4 py-3">{t('payments.table.headers.amount')}</th>
              <th className="px-4 py-3">{t('payments.table.headers.status')}</th>
            </tr>
          </thead>
          <tbody>
            {payments.map((p) => (
              <tr key={p.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                <td className="px-4 py-3 text-xs text-zinc-400 whitespace-nowrap">
                  {formatDate(p.paymentDate)}
                </td>
                <td className="px-4 py-3 text-xs text-white font-bold">
                  {p.teamName || '—'}
                </td>
                <td className="px-4 py-3 text-xs text-zinc-300">
                  {p.playerName || '—'}
                </td>
                <td className="px-4 py-3 text-xs text-zinc-300">
                  {p.eventName || p.description || '—'}
                </td>
                <td className="px-4 py-3 text-[10px] uppercase font-bold text-zinc-400">
                  {p.paymentType || '—'}
                </td>
                <td className="px-4 py-3 text-xs text-white whitespace-nowrap">
                  {formatCurrency(p.amountCents, p.currency || 'CAD')}
                </td>
                <td className="px-4 py-3">
                  <PaymentStatusBadge status={p.status} />
                  {p.refundReason && (
                    <RefundBanner
                      refundReason={p.refundReason}
                      refundedAt={p.refundedAt}
                    />
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Mobile cards — hidden on desktop */}
      <div className="lg:hidden space-y-3">
        {payments.map((p) => (
          <article
            key={p.id}
            className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-4 space-y-2"
          >
            <div className="flex items-start justify-between gap-3">
              <div>
                <p className="text-sm font-bold text-white">{p.teamName || '—'}</p>
                <p className="text-xs text-zinc-400">{p.eventName || p.description || p.paymentType || '—'}</p>
              </div>
              <PaymentStatusBadge status={p.status} />
            </div>
            <div className="flex items-center justify-between text-xs">
              <span className="text-zinc-500">{formatDate(p.paymentDate)}</span>
              <span className="font-bold text-white">
                {formatCurrency(p.amountCents, p.currency || 'CAD')}
              </span>
            </div>
            {p.playerName && (
              <p className="text-[10px] text-zinc-500 uppercase tracking-widest">
                {p.playerName}
              </p>
            )}
            {p.refundReason && (
              <RefundBanner refundReason={p.refundReason} refundedAt={p.refundedAt} />
            )}
          </article>
        ))}
      </div>
    </>
  );
}
