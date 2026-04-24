import { useEffect, useMemo, useState } from 'react';
import { CreditCard, AlertCircle } from 'lucide-react';

import { api } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';

type DashboardEntry = {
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

type DashboardTotals = {
  totalCount: number;
  totalRevenueCents: number;
  pendingCount: number;
  completedCount: number;
  refundedCount: number;
};

type DashboardResponse = {
  payments: DashboardEntry[];
  totals: DashboardTotals;
};

type StatusFilter = 'all' | 'COMPLETED' | 'PENDING' | 'REFUNDED';

const STATUS_ACCENT: Record<string, string> = {
  COMPLETED: 'text-green-400 bg-green-500/10',
  PENDING: 'text-orange-400 bg-orange-500/10',
  REFUNDED: 'text-zinc-400 bg-zinc-500/10',
  PARTIALLY_REFUNDED: 'text-zinc-400 bg-zinc-500/10',
  FAILED: 'text-red-400 bg-red-500/10',
  DISPUTED: 'text-red-400 bg-red-500/10',
};

function formatCurrency(cents: number | null | undefined, currency = 'CAD') {
  const value = ((cents || 0) / 100).toFixed(2);
  return `$${value} ${currency}`;
}

function formatDate(iso: string | null | undefined) {
  if (!iso) return '—';
  return new Date(iso).toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

export default function CoachPaymentsDashboard() {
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
          err instanceof Error
            ? err.message
            : t('coach.payments.dashboard.load_error'),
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
    return data.payments.filter((p) => (p.status || '').toUpperCase() === statusFilter);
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

  const totals = data?.totals;

  return (
    <div className="space-y-6">
      <header>
        <h2 className="text-xl font-black text-white uppercase italic tracking-tighter">
          {t('coach.payments.dashboard.title')}
        </h2>
        <p className="text-xs text-zinc-500 mt-1">
          {t('coach.payments.dashboard.subtitle')}
        </p>
      </header>

      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
        <SummaryCard
          label={t('coach.payments.dashboard.total_revenue')}
          value={formatCurrency(totals?.totalRevenueCents || 0)}
          accent="text-yellow-400"
        />
        <SummaryCard
          label={t('coach.payments.dashboard.completed')}
          value={String(totals?.completedCount || 0)}
          accent="text-green-400"
        />
        <SummaryCard
          label={t('coach.payments.dashboard.pending')}
          value={String(totals?.pendingCount || 0)}
          accent="text-orange-400"
        />
        <SummaryCard
          label={t('coach.payments.dashboard.refunded')}
          value={String(totals?.refundedCount || 0)}
          accent="text-zinc-300"
        />
      </div>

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
            {key === 'all'
              ? t('coach.payments.dashboard.filter_all')
              : t(`coach.payments.dashboard.${key.toLowerCase()}`)}
          </button>
        ))}
      </div>

      {filteredPayments.length === 0 ? (
        <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl px-4 py-10 text-center">
          <CreditCard className="w-8 h-8 text-zinc-600 mx-auto mb-2" />
          <p className="text-sm text-zinc-500">
            {t('coach.payments.dashboard.empty')}
          </p>
        </div>
      ) : (
        <>
          <div className="hidden lg:block bg-zinc-800/20 rounded-xl overflow-hidden border border-zinc-800">
            <table className="w-full text-left">
              <thead>
                <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
                  <th className="px-4 py-3">{t('coach.payments.dashboard.col_date')}</th>
                  <th className="px-4 py-3">{t('coach.payments.dashboard.col_team')}</th>
                  <th className="px-4 py-3">{t('coach.payments.dashboard.col_player')}</th>
                  <th className="px-4 py-3">{t('coach.payments.dashboard.col_event')}</th>
                  <th className="px-4 py-3">{t('coach.payments.dashboard.col_type')}</th>
                  <th className="px-4 py-3">{t('coach.payments.dashboard.col_amount')}</th>
                  <th className="px-4 py-3">{t('coach.payments.dashboard.col_status')}</th>
                </tr>
              </thead>
              <tbody>
                {filteredPayments.map((p) => (
                  <tr key={p.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30">
                    <td className="px-4 py-3 text-xs text-zinc-400">{formatDate(p.paymentDate)}</td>
                    <td className="px-4 py-3 text-xs text-white font-bold">{p.teamName || '—'}</td>
                    <td className="px-4 py-3 text-xs text-zinc-300">{p.playerName || '—'}</td>
                    <td className="px-4 py-3 text-xs text-zinc-300">{p.eventName || p.description || '—'}</td>
                    <td className="px-4 py-3 text-[10px] uppercase font-bold text-zinc-400">
                      {p.paymentType || '—'}
                    </td>
                    <td className="px-4 py-3 text-xs text-white">{formatCurrency(p.amountCents, p.currency || 'CAD')}</td>
                    <td className="px-4 py-3">
                      <StatusBadge status={p.status} />
                      {p.refundReason && (
                        <p className="text-[10px] text-zinc-500 mt-1">
                          {t('coach.payments.dashboard.refund_reason')}: {p.refundReason}
                        </p>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="lg:hidden space-y-3">
            {filteredPayments.map((p) => (
              <article
                key={p.id}
                className="bg-zinc-800/30 border border-zinc-800 rounded-xl p-4 space-y-2"
              >
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <p className="text-sm font-bold text-white">{p.teamName || '—'}</p>
                    <p className="text-xs text-zinc-400">{p.eventName || p.description || p.paymentType}</p>
                  </div>
                  <StatusBadge status={p.status} />
                </div>
                <div className="flex items-center justify-between text-xs">
                  <span className="text-zinc-500">{formatDate(p.paymentDate)}</span>
                  <span className="font-bold text-white">{formatCurrency(p.amountCents, p.currency || 'CAD')}</span>
                </div>
                {p.playerName && (
                  <p className="text-[10px] text-zinc-500 uppercase tracking-widest">
                    {p.playerName}
                  </p>
                )}
                {p.refundReason && (
                  <p className="text-[10px] text-zinc-500">
                    {t('coach.payments.dashboard.refund_reason')}: {p.refundReason}
                  </p>
                )}
              </article>
            ))}
          </div>
        </>
      )}
    </div>
  );
}

function SummaryCard({
  label,
  value,
  accent = 'text-white',
}: {
  label: string;
  value: string;
  accent?: string;
}) {
  return (
    <div className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-4">
      <p className={`text-xl font-black ${accent}`}>{value}</p>
      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">
        {label}
      </p>
    </div>
  );
}

function StatusBadge({ status }: { status: string | null }) {
  const normalized = (status || 'PENDING').toUpperCase();
  const accent = STATUS_ACCENT[normalized] || 'text-zinc-300 bg-zinc-500/10';
  return (
    <span
      aria-label={`status-${normalized.toLowerCase()}`}
      className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${accent}`}
    >
      {normalized}
    </span>
  );
}
