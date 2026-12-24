import { isPresent } from '../../../lib/utils';
import { useEffect, useMemo, useState } from 'react';
import { AlertTriangle, Download, ShieldCheck, Scale, RotateCcw } from 'lucide-react';

import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { useToast } from '../../../hooks/useToast';
import PaymentStatusBadge from '../../shared/PaymentStatusBadge';
import DiscrepancyBadge from './DiscrepancyBadge';
import { RefundConfirmationModal } from '../payments/RefundConfirmationModal';

type ReconciliationRow = {
  paymentId: number;
  stripeSessionId: string | null;
  stripePaymentIntentId: string | null;
  amountCents: number | null;
  currency: string | null;
  status: string | null;
  paymentType: string | null;
  eventRegistrationId: number | null;
  eventName: string | null;
  teamName: string | null;
  playerName: string | null;
  userEmail: string | null;
  createdAt: string | null;
  completedAt: string | null;
  refundedAt: string | null;
  discrepancyType: string | null;
};

type ReconciliationSummary = {
  totalPayments: number;
  withStripeRef: number;
  withoutStripeRef: number;
  discrepancyCount: number;
  discrepanciesByType: Record<string, number>;
};

type ReconciliationResponse = {
  rows: ReconciliationRow[];
  summary: ReconciliationSummary;
};

function defaultRange(): { from: string; to: string } {
  const to = new Date();
  const from = new Date();
  from.setDate(from.getDate() - 30);
  return { from: toInputValue(from), to: toInputValue(to) };
}

function toInputValue(d: Date): string {
  // yyyy-MM-ddTHH:mm (input[type=datetime-local])
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function toIso(inputValue: string): string {
  if (!inputValue) return '';
  return new Date(inputValue).toISOString();
}

function formatAmount(cents: number | null, currency: string | null): string {
  if (!isPresent(cents)) return '–';
  const amount = (cents / 100).toFixed(2);
  return currency ? `${amount} ${currency}` : amount;
}

export default function AdminReconciliationPanel() {
  const { t } = useLanguage();
  const { showToast, ToastOverlay } = useToast();
  const [{ from, to }, setRange] = useState(defaultRange);
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [data, setData] = useState<ReconciliationResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [refundTarget, setRefundTarget] = useState<{ paymentId: number; amountCents: number } | null>(null);
  const [fetchTick, setFetchTick] = useState(0);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');
    api.admin
      .getReconciliation({
        from: toIso(from),
        to: toIso(to),
        status: statusFilter || undefined,
      })
      .then((payload) => {
        if (cancelled) return;
        setData(payload as ReconciliationResponse);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(err instanceof Error ? err.message : t('admin.reconciliation.load_error'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [from, to, statusFilter, t, fetchTick]);

  const rows = useMemo(() => data?.rows ?? [], [data?.rows]);
  const summary = data?.summary;

  const discrepancyRows = useMemo(
    () => rows.filter((r) => isPresent(r.discrepancyType)),
    [rows],
  );

  const reload = () => {
    setFetchTick((n) => n + 1);
  };

  return (
    <div className="space-y-6">
      {ToastOverlay}
      {refundTarget && (
        <RefundConfirmationModal
          open={true}
          paymentId={refundTarget.paymentId}
          amountCents={refundTarget.amountCents}
          onClose={() => setRefundTarget(null)}
          onSuccess={() => { setRefundTarget(null); reload(); }}
          showToast={showToast}
        />
      )}
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="p-2.5 bg-orange-500/10 border border-orange-500/20 rounded-xl">
            <Scale className="w-5 h-5 text-orange-400" />
          </div>
          <div>
            <h2 className="text-lg font-bold text-white tracking-tight">
              {t('admin.reconciliation.title')}
            </h2>
            <p className="text-xs text-zinc-500 mt-0.5">
              {t('admin.reconciliation.subtitle')}
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => api.admin.exportReconciliation({
            from: toIso(from),
            to: toIso(to),
            status: statusFilter || undefined,
          })}
          className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 rounded-xl transition-all"
        >
          <Download className="w-3.5 h-3.5" />
          {t('admin.reconciliation.export_csv')}
        </button>
      </header>

      <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
        <label className="block">
          <span className="text-3xs text-zinc-500 uppercase font-bold tracking-widest">
            {t('admin.reconciliation.from')}
          </span>
          <input
            type="datetime-local"
            value={from}
            onChange={(e) => setRange((r) => ({ ...r, from: e.target.value }))}
            className="mt-1 w-full bg-zinc-900/60 border border-zinc-800 rounded-lg px-3 py-2 text-xs text-white"
          />
        </label>
        <label className="block">
          <span className="text-3xs text-zinc-500 uppercase font-bold tracking-widest">
            {t('admin.reconciliation.to')}
          </span>
          <input
            type="datetime-local"
            value={to}
            onChange={(e) => setRange((r) => ({ ...r, to: e.target.value }))}
            className="mt-1 w-full bg-zinc-900/60 border border-zinc-800 rounded-lg px-3 py-2 text-xs text-white"
          />
        </label>
        <label className="block">
          <span className="text-3xs text-zinc-500 uppercase font-bold tracking-widest">
            {t('admin.reconciliation.status')}
          </span>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="mt-1 w-full bg-zinc-900/60 border border-zinc-800 rounded-lg px-3 py-2 text-xs text-white"
          >
            <option value="">{t('admin.reconciliation.status_all')}</option>
            <option value="PENDING">{t('payment.status.pending')}</option>
            <option value="COMPLETED">{t('payment.status.completed')}</option>
            <option value="REFUNDED">{t('payment.status.refunded')}</option>
            <option value="FAILED">{t('payment.status.failed')}</option>
          </select>
        </label>
      </div>

      {error && (
        <div
          role="alert"
          className="flex items-center gap-2 bg-red-500/10 border border-red-500/20 px-4 py-3 rounded-xl text-sm text-red-400"
        >
          <AlertTriangle className="w-4 h-4 shrink-0" />
          {error}
        </div>
      )}

      {loading ? (
        <div className="flex justify-center py-16">
          <div className="w-6 h-6 border-2 border-orange-500/20 border-t-orange-500 rounded-full animate-spin" />
        </div>
      ) : (
        <>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
            <Tile
              label={t('admin.reconciliation.summary.total')}
              value={summary?.totalPayments ?? 0}
              accent="text-white"
            />
            <Tile
              label={t('admin.reconciliation.summary.with_ref')}
              value={summary?.withStripeRef ?? 0}
              accent="text-green-400"
            />
            <Tile
              label={t('admin.reconciliation.summary.without_ref')}
              value={summary?.withoutStripeRef ?? 0}
              accent="text-zinc-300"
            />
            <Tile
              label={t('admin.reconciliation.summary.discrepancies')}
              value={summary?.discrepancyCount ?? 0}
              accent={(summary?.discrepancyCount ?? 0) > 0 ? 'text-orange-400' : 'text-zinc-300'}
            />
          </div>

          {discrepancyRows.length === 0 ? (
            <div className="flex items-center gap-3 bg-green-500/5 border border-green-500/20 rounded-xl px-4 py-6">
              <ShieldCheck className="w-5 h-5 text-green-400 shrink-0" />
              <p className="text-sm text-zinc-300">
                {t('admin.reconciliation.all_clear')}
              </p>
            </div>
          ) : (
            <div className="bg-zinc-800/20 rounded-xl overflow-x-auto border border-zinc-800">
              <table className="w-full text-left min-w-215">
                <thead>
                  <tr className="bg-zinc-800/80 border-b border-zinc-800 text-3xs text-zinc-400 uppercase tracking-widest">
                    <th className="px-4 py-3">{t('admin.reconciliation.col_payment')}</th>
                    <th className="px-4 py-3">{t('admin.reconciliation.col_type')}</th>
                    <th className="px-4 py-3">{t('admin.reconciliation.col_event')}</th>
                    <th className="px-4 py-3">{t('admin.reconciliation.col_team')}</th>
                    <th className="px-4 py-3">{t('admin.reconciliation.col_amount')}</th>
                    <th className="px-4 py-3">{t('admin.reconciliation.col_status')}</th>
                    <th className="px-4 py-3">{t('admin.reconciliation.col_discrepancy')}</th>
                    <th className="px-4 py-3">{t('admin.refund.button')}</th>
                  </tr>
                </thead>
                <tbody>
                  {discrepancyRows.map((r) => (
                    <tr key={r.paymentId} className="border-b border-zinc-800/50 hover:bg-zinc-800/30">
                      <td className="px-4 py-3 text-xs text-white font-bold">#{r.paymentId}</td>
                      <td className="px-4 py-3 text-xs text-zinc-300">{r.paymentType || '—'}</td>
                      <td className="px-4 py-3 text-xs text-zinc-300">{r.eventName || '—'}</td>
                      <td className="px-4 py-3 text-xs text-zinc-300">{r.teamName || '—'}</td>
                      <td className="px-4 py-3 text-xs text-zinc-300">
                        {formatAmount(r.amountCents, r.currency)}
                      </td>
                      <td className="px-4 py-3"><PaymentStatusBadge status={r.status} /></td>
                      <td className="px-4 py-3"><DiscrepancyBadge type={r.discrepancyType} /></td>
                      <td className="px-4 py-3">
                        {r.status === 'COMPLETED' && isPresent(r.amountCents) ? (
                          <button
                            type="button"
                            onClick={() => setRefundTarget({ paymentId: r.paymentId, amountCents: r.amountCents! })}
                            className="flex items-center gap-1 px-2.5 py-1 text-3xs font-bold uppercase tracking-widest text-orange-400 bg-orange-500/10 border border-orange-500/20 rounded-lg hover:bg-orange-500/20 transition-all"
                          >
                            <RotateCcw className="w-3 h-3" />
                            {t('admin.refund.button')}
                          </button>
                        ) : (
                          <span className="text-zinc-700">—</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </div>
  );
}

function Tile({ label, value, accent }: { label: string; value: number; accent: string }) {
  return (
    <div className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-4">
      <p className={`text-xl font-black ${accent}`}>{value}</p>
      <p className="text-3xs text-zinc-500 uppercase font-bold tracking-widest mt-1">{label}</p>
    </div>
  );
}
