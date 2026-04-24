import { useEffect, useState } from 'react';
import { CalendarDays, AlertCircle } from 'lucide-react';

import { api } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';
import PaymentStatusBadge from '../payments/PaymentStatusBadge';
import RegistrationPaymentSummary from '../payments/RegistrationPaymentSummary';

/**
 * Per-registration payment detail returned by the backend (issue #846).
 * Null when no Payment row is linked yet (registration not yet paid).
 */
type RegistrationPaymentDetail = {
  id: number;
  /** Registration-layer status: UNPAID | PAID | REFUNDED */
  status: string;
  amountCents: number | null;
  paidAt: string | null;
  refundedAt: string | null;
  refundReason: string | null;
} | null;

type RegistrationRow = {
  id: number;
  eventId: number;
  eventName: string | null;
  status: string | null;
  paymentStatus: string | null;
  registeredAt: string | null;
  teamId: number;
  teamName: string | null;
  divisionId: number | null;
  divisionName: string | null;
  packageId: number | null;
  packageName: string | null;
  rosterLocked: boolean | null;
  purchasedSlots: number | null;
  paidSlots: number | null;
  packagePrice: number | string | null;
  payment: RegistrationPaymentDetail;
};

type RegistrationsSummary = {
  totalRegistrations: number;
  paid: number;
  unpaid: number;
  refunded: number;
};

type RegistrationsResponse = {
  registrations: RegistrationRow[];
  summary: RegistrationsSummary;
};

/**
 * Filter values match RegistrationPaymentStatus enum: UNPAID | PAID | REFUNDED.
 * These are registration-layer states, NOT Stripe-layer statuses.
 */
type PaymentFilter = 'all' | 'PAID' | 'UNPAID' | 'REFUNDED';

const FILTER_OPTIONS: PaymentFilter[] = ['all', 'PAID', 'UNPAID', 'REFUNDED'];

function formatDate(iso: string | null | undefined) {
  if (!iso) return '—';
  return new Date(iso).toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

export default function CoachTeamRegistrationsPanel({ teamId }: { teamId: number }) {
  const { t } = useLanguage();
  const [data, setData] = useState<RegistrationsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [filter, setFilter] = useState<PaymentFilter>('all');

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');
    const paymentStatus = filter === 'all' ? undefined : filter;
    api.coach
      .getTeamRegistrationsWithPayments(teamId, paymentStatus)
      .then((payload) => {
        if (cancelled) return;
        setData(payload as RegistrationsResponse);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(err instanceof Error ? err.message : t('coach.registrations.load_error'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [teamId, filter, t]);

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

  const summary = data?.summary;
  const rows = data?.registrations ?? [];

  return (
    <div className="space-y-6">
      <header>
        <h2 className="text-xl font-black text-white uppercase italic tracking-tighter">
          {t('coach.registrations.title')}
        </h2>
        <p className="text-xs text-zinc-500 mt-1">
          {t('coach.registrations.subtitle')}
        </p>
      </header>

      {summary && (
        <RegistrationPaymentSummary
          totalRegistrations={summary.totalRegistrations}
          paid={summary.paid}
          unpaid={summary.unpaid}
          refunded={summary.refunded}
        />
      )}

      {/* Payment status filter — button group, not pills (UX preference) */}
      <div
        role="group"
        aria-label={t('registrations.filters.paymentStatus.label')}
        className="flex flex-wrap gap-2"
      >
        {FILTER_OPTIONS.map((key) => (
          <button
            key={key}
            type="button"
            onClick={() => setFilter(key)}
            className={`px-3 py-1.5 text-[10px] font-bold uppercase rounded-lg tracking-widest transition-all ${
              filter === key
                ? 'bg-yellow-500 text-black'
                : 'bg-zinc-800/60 text-zinc-400 hover:bg-zinc-700/60'
            }`}
          >
            {key === 'all'
              ? t('registrations.filters.paymentStatus.all')
              : t(`registrations.filters.paymentStatus.${key.toLowerCase()}`)}
          </button>
        ))}
      </div>

      {rows.length === 0 ? (
        <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl px-4 py-10 text-center">
          <CalendarDays className="w-8 h-8 text-zinc-600 mx-auto mb-2" />
          <p className="text-sm text-zinc-500">{t('coach.registrations.empty')}</p>
        </div>
      ) : (
        <>
          {/* Desktop table */}
          <div className="hidden lg:block bg-zinc-800/20 rounded-xl overflow-hidden border border-zinc-800">
            <table className="w-full text-left">
              <thead>
                <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
                  <th className="px-4 py-3">{t('coach.registrations.col_event')}</th>
                  <th className="px-4 py-3">{t('coach.registrations.col_division')}</th>
                  <th className="px-4 py-3">{t('coach.registrations.col_package')}</th>
                  <th className="px-4 py-3">{t('coach.registrations.col_registered')}</th>
                  <th className="px-4 py-3">{t('coach.registrations.col_payment')}</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((r) => (
                  <tr key={r.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30">
                    <td className="px-4 py-3 text-xs text-white font-bold">{r.eventName || '—'}</td>
                    <td className="px-4 py-3 text-xs text-zinc-300">{r.divisionName || '—'}</td>
                    <td className="px-4 py-3 text-xs text-zinc-300">{r.packageName || '—'}</td>
                    <td className="px-4 py-3 text-xs text-zinc-400">{formatDate(r.registeredAt)}</td>
                    <td className="px-4 py-3">
                      <PaymentStatusBadge status={r.paymentStatus} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Mobile cards */}
          <div className="lg:hidden space-y-3">
            {rows.map((r) => (
              <article
                key={r.id}
                className="bg-zinc-800/30 border border-zinc-800 rounded-xl p-4 space-y-2"
              >
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <p className="text-sm font-bold text-white">{r.eventName || '—'}</p>
                    <p className="text-xs text-zinc-400">
                      {[r.divisionName, r.packageName].filter(Boolean).join(' · ') || '—'}
                    </p>
                  </div>
                  {/* Badge positioned top-right — does not overlap player name */}
                  <PaymentStatusBadge status={r.paymentStatus} />
                </div>
                <div className="flex items-center justify-between text-xs">
                  <span className="text-zinc-500">{formatDate(r.registeredAt)}</span>
                </div>
              </article>
            ))}
          </div>
        </>
      )}
    </div>
  );
}
