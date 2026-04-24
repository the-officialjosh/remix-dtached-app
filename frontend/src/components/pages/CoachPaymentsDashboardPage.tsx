import { useEffect, useMemo, useState } from 'react';
import { CreditCard, AlertCircle } from 'lucide-react';

import { api } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';
import PaymentTotalsCard, { type PaymentTotals } from '../payments/PaymentTotalsCard';
import PaymentTransactionTable, { type PaymentEntry } from '../payments/PaymentTransactionTable';

type DashboardResponse = {
  payments: PaymentEntry[];
  totals: PaymentTotals;
};

type StatusFilter = 'all' | 'COMPLETED' | 'PENDING' | 'REFUNDED';

/**
 * Coach payment dashboard page — read-only view of payment transactions across
 * all events the coach manages. Issue #825.
 *
 * Data source: GET /api/my/coach/payments/dashboard via api.coach.getPaymentDashboard().
 * Mobile-first; desktop table at lg+ breakpoint (handled by PaymentTransactionTable).
 */
export default function CoachPaymentsDashboardPage() {
  const { t } = useLanguage();
  const [data, setData] = useState<DashboardResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('all');

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');
    api.coach
      .getPaymentDashboard()
      .then((payload) => {
        if (cancelled) return;
        setData(payload as DashboardResponse);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(
          err instanceof Error ? err.message : t('payments.load_error'),
        );
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [t]);

  const filteredPayments = useMemo(() => {
    if (!data) return [];
    if (statusFilter === 'all') return data.payments;
    return data.payments.filter(
      (p) => (p.status || '').toUpperCase() === statusFilter,
    );
  }, [data, statusFilter]);

  if (loading) {
    return (
      <div className="flex justify-center py-16">
        <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  if (error) {
    return (
      <div
        role="alert"
        className="flex items-center gap-2 bg-red-500/10 border border-red-500/20 px-4 py-3 rounded-xl text-sm text-red-400"
      >
        <AlertCircle className="w-4 h-4 shrink-0" />
        {error}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <header>
        <h1 className="text-xl font-black text-white uppercase italic tracking-tighter">
          {t('payments.dashboard.title')}
        </h1>
        <p className="text-xs text-zinc-500 mt-1">{t('payments.dashboard.subtitle')}</p>
      </header>

      {data?.totals && (
        <PaymentTotalsCard totals={data.totals} />
      )}

      {/* Status filter buttons */}
      <div className="flex flex-wrap gap-2">
        {(['all', 'COMPLETED', 'PENDING', 'REFUNDED'] as StatusFilter[]).map((key) => (
          <button
            key={key}
            type="button"
            onClick={() => setStatusFilter(key)}
            className={`px-3 py-1.5 text-[10px] font-bold uppercase rounded-lg tracking-widest transition-all ${
              statusFilter === key
                ? 'bg-yellow-500 text-black'
                : 'bg-zinc-800/60 text-zinc-400 hover:bg-zinc-700/60'
            }`}
          >
            {t(`payments.filter.${key === 'all' ? 'all' : key.toLowerCase()}`)}
          </button>
        ))}
      </div>

      {filteredPayments.length === 0 ? (
        <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl px-4 py-10 text-center">
          <CreditCard className="w-8 h-8 text-zinc-600 mx-auto mb-2" />
          <p className="text-sm text-zinc-500">{t('payments.empty')}</p>
        </div>
      ) : (
        <PaymentTransactionTable payments={filteredPayments} />
      )}
    </div>
  );
}
