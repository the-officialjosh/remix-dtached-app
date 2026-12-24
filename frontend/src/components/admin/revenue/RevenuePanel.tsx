import { isPresent } from '../../../lib/utils';
import type { Player, TournamentEvent, EventRegistration } from '../../../types';
import React, { useState, useEffect, useMemo } from 'react';
import { DollarSign, TrendingUp, CreditCard, Users, Filter, Calendar, Download, AlertTriangle, CalendarCheck, CheckCircle2, XCircle, Clock, Scale } from 'lucide-react';
import { motion } from 'motion/react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { useListContainerVariants, useListItemVariants, useListRowVariants } from '../../../lib/motionPresets';
import AdminReconciliationPanel from '../reconciliation/AdminReconciliationPanel';

type RevenueTab = 'player_cards' | 'event_payments';
type RevenueView = 'overview' | 'reconciliation';

interface RevenueSummary {
  totalRevenueCents?: number;
  totalPayments?: number;
  playerCardCount?: number;
  teamEntryCount?: number;
  /** Money Stripe has collected but the webhook hasn't settled yet (#943). */
  pendingRevenueCents?: number;
  /** Stripe-initiated PENDING rows. */
  pendingPayments?: number;
  /** ISO timestamp of the most recently completed payment, or null. */
  lastPaidAt?: string | null;
}

interface PaymentRecord {
  id: number;
  paymentType?: string;
  amountCents?: number;
  status?: string;
  description?: string;
  createdAt?: string;
}

// Animation variants are provided via hooks inside the component so they
// honor the user's prefers-reduced-motion preference. See `lib/motionPresets.ts`.

/* ─── Helpers ─── */

function derivePaymentStatus(reg: EventRegistration, event: TournamentEvent): 'paid' | 'pending' | 'overdue' {
  if (reg.paymentStatus === 'PAID' || reg.paymentStatus === 'COMPLETED') return 'paid';
  // If the registration deadline has passed and not paid, it's overdue
  if (event.registrationDeadline && new Date(event.registrationDeadline) < new Date()) return 'overdue';
  return 'pending';
}

function hasRoster(reg: EventRegistration): boolean {
  return (reg.assignedPlayers?.length ?? 0) > 0;
}

function registrationProgress(paymentDone: boolean, rosterDone: boolean): number {
  let done = 0;
  if (paymentDone) done++;
  if (rosterDone) done++;
  return Math.round((done / 2) * 100);
}

function getEntryAmount(reg: EventRegistration): number {
  if (isPresent(reg.packagePrice)) return reg.packagePrice;
  return 0;
}

/* ─── Main Component ─── */

export default function RevenuePanel() {
  const { t } = useLanguage();
  // Reduced-motion-aware list/grid/row variants
  const containerVariants = useListContainerVariants(0.08);
  const cardVariants = useListItemVariants();
  const rowVariants = useListRowVariants();
  const [tab, setTab] = useState<RevenueTab>('player_cards');
  const [view, setView] = useState<RevenueView>('overview');
  const [summary, setSummary] = useState<RevenueSummary | null>(null);
  const [payments, setPayments] = useState<PaymentRecord[]>([]);
  const [unpaidPlayers, setUnpaidPlayers] = useState<Player[]>([]);
  const [events, setEvents] = useState<TournamentEvent[]>([]);
  const [typeFilter, setTypeFilter] = useState('');
  const [eventStatusFilter, setEventStatusFilter] = useState<'all' | 'paid' | 'pending' | 'overdue'>('all');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      api.admin.getRevenue().catch((err) => { console.warn('Failed to load revenue:', err.message); return null; }),
      api.admin.getAllPayments().catch((err) => { console.warn('Failed to load payments:', err.message); return []; }),
      api.admin.getPlayers().catch((err) => { console.warn('Failed to load players:', err.message); return []; }),
      api.admin.getEvents().catch((err) => { console.warn('Failed to load events:', err.message); return []; }),
    ]).then(([rev, pays, allPlayers, allEvents]: [RevenueSummary | null, PaymentRecord[], Player[], TournamentEvent[]]) => {
      setSummary(rev);
      setPayments(pays);
      setUnpaidPlayers((allPlayers || []).filter((p: Player) => !p.isVerified));
      setEvents(allEvents || []);
      setLoading(false);
    }).catch((err) => { console.warn('Failed to load revenue data:', err.message); setLoading(false); });
  }, []);

  /* Flatten all registrations across events */
  const eventRegistrations = useMemo(() => {
    const result: { reg: EventRegistration; event: TournamentEvent }[] = [];
    for (const event of events) {
      for (const reg of event.registrations || []) {
        result.push({ reg, event });
      }
    }
    return result;
  }, [events]);

  /* Filtered event registrations */
  const filteredEventRegs = useMemo(() => {
    if (eventStatusFilter === 'all') return eventRegistrations;
    return eventRegistrations.filter(({ reg, event }) =>
      derivePaymentStatus(reg, event) === eventStatusFilter
    );
  }, [eventRegistrations, eventStatusFilter]);

  /* Stats for event payments */
  const eventPaymentStats = useMemo(() => {
    let paid = 0, pending = 0, overdue = 0;
    for (const { reg, event } of eventRegistrations) {
      const s = derivePaymentStatus(reg, event);
      if (s === 'paid') paid++;
      else if (s === 'overdue') overdue++;
      else pending++;
    }
    return { paid, pending, overdue, total: eventRegistrations.length };
  }, [eventRegistrations]);

  const filtered = typeFilter
    ? payments.filter(p => p.paymentType === typeFilter)
    : payments;

  const formatCurrency = (cents: number) =>
    `$${(cents / 100).toFixed(2)}`;

  const formatAmount = (amount: number) =>
    amount >= 100 ? `$${(amount / 100).toFixed(2)}` : `$${amount.toFixed(2)}`;

  if (loading) {
    return (
      <div className="flex justify-center py-12">
        <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          onClick={() => setView('overview')}
          className={`flex items-center gap-1.5 px-3 py-1.5 text-[10px] font-bold uppercase tracking-widest rounded-lg transition-all ${
            view === 'overview'
              ? 'bg-yellow-500 text-black'
              : 'bg-zinc-800/60 text-zinc-400 hover:bg-zinc-700/60'
          }`}
        >
          <DollarSign className="w-3.5 h-3.5" />
          {t('revenue.view.overview')}
        </button>
        <button
          type="button"
          onClick={() => setView('reconciliation')}
          className={`flex items-center gap-1.5 px-3 py-1.5 text-[10px] font-bold uppercase tracking-widest rounded-lg transition-all ${
            view === 'reconciliation'
              ? 'bg-yellow-500 text-black'
              : 'bg-zinc-800/60 text-zinc-400 hover:bg-zinc-700/60'
          }`}
        >
          <Scale className="w-3.5 h-3.5" />
          {t('revenue.view.reconciliation')}
        </button>
      </div>

      {view === 'reconciliation' ? <AdminReconciliationPanel /> : (
        <>
      {/* Premium Page Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-4">
          <div className="p-2.5 bg-green-500/10 border border-green-500/20 rounded-xl">
            <DollarSign className="w-5 h-5 text-green-400" />
          </div>
          <div>
            <h2 className="text-lg font-bold text-white tracking-tight">{t('revenue.title')}</h2>
            <p className="text-xs text-zinc-500 mt-0.5">{t('revenue.subtitle')}</p>
          </div>
        </div>
        <motion.button
          whileHover={{ scale: 1.02 }}
          whileTap={{ scale: 0.98 }}
          onClick={() => api.admin.exportPayments()}
          className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 rounded-xl transition-all duration-200"
        >
          <Download className="w-3.5 h-3.5" />
          {t('revenue.export_csv')}
        </motion.button>
      </div>

      {/* Revenue Stats Cards */}
      {summary && (
        <motion.div
          className="grid grid-cols-2 md:grid-cols-4 gap-4"
          variants={containerVariants}
          initial="hidden"
          animate="show"
        >
          <motion.div
            variants={cardVariants}
            className="bg-gradient-to-br from-green-500/10 to-green-600/5 border border-green-500/20 rounded-2xl p-5 backdrop-blur-sm"
          >
            <div className="flex items-center gap-2 mb-3">
              <div className="p-1.5 bg-green-500/10 rounded-lg">
                <DollarSign className="w-4 h-4 text-green-400" />
              </div>
            </div>
            <p className="text-2xl font-black text-white tracking-tight">{formatCurrency(summary.totalRevenueCents || 0)}</p>
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">{t('revenue.total_revenue')}</p>
            {(summary.pendingRevenueCents || 0) > 0 && (
              <p className="text-[10px] text-amber-400 font-bold mt-2 flex items-center gap-1">
                <AlertTriangle className="w-3 h-3" />
                {formatCurrency(summary.pendingRevenueCents || 0)} {t('revenue.pending_settlement')}
              </p>
            )}
            {summary.lastPaidAt && (
              <p className="text-[9px] text-zinc-600 mt-1 uppercase tracking-wider">
                {t('revenue.last_paid')}: {new Date(summary.lastPaidAt).toLocaleString()}
              </p>
            )}
          </motion.div>
          <motion.div
            variants={cardVariants}
            className="bg-gradient-to-br from-yellow-500/10 to-yellow-600/5 border border-yellow-500/20 rounded-2xl p-5 backdrop-blur-sm"
          >
            <div className="flex items-center gap-2 mb-3">
              <div className="p-1.5 bg-yellow-500/10 rounded-lg">
                <CreditCard className="w-4 h-4 text-yellow-500" />
              </div>
            </div>
            <p className="text-2xl font-black text-white tracking-tight">{summary.totalPayments || 0}</p>
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">{t('revenue.completed')}</p>
          </motion.div>
          <motion.div
            variants={cardVariants}
            className="bg-gradient-to-br from-blue-500/10 to-blue-600/5 border border-blue-500/20 rounded-2xl p-5 backdrop-blur-sm"
          >
            <div className="flex items-center gap-2 mb-3">
              <div className="p-1.5 bg-blue-500/10 rounded-lg">
                <TrendingUp className="w-4 h-4 text-blue-400" />
              </div>
            </div>
            <p className="text-2xl font-black text-white tracking-tight">{summary.playerCardCount || 0}</p>
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">{t('revenue.player_cards_stat')}</p>
          </motion.div>
          <motion.div
            variants={cardVariants}
            className="bg-gradient-to-br from-purple-500/10 to-purple-600/5 border border-purple-500/20 rounded-2xl p-5 backdrop-blur-sm"
          >
            <div className="flex items-center gap-2 mb-3">
              <div className="p-1.5 bg-purple-500/10 rounded-lg">
                <Users className="w-4 h-4 text-purple-400" />
              </div>
            </div>
            <p className="text-2xl font-black text-white tracking-tight">{summary.teamEntryCount || 0}</p>
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">{t('revenue.team_entries')}</p>
          </motion.div>
        </motion.div>
      )}

      {/* Sub-tab bar */}
      <div className="overflow-x-auto scrollbar-none">
        <div className="flex gap-1.5 bg-zinc-900/60 backdrop-blur-sm p-1.5 rounded-2xl border border-zinc-800/50 flex-nowrap whitespace-nowrap">
          {([
            { key: 'player_cards' as RevenueTab, label: t('revenue.player_cards_tab'), icon: CreditCard, badge: unpaidPlayers.length },
            { key: 'event_payments' as RevenueTab, label: t('revenue.event_payments_tab'), icon: CalendarCheck, badge: eventPaymentStats.pending + eventPaymentStats.overdue },
          ]).map(s => (
            <button
              key={s.key}
              onClick={() => setTab(s.key)}
              className={
                "relative flex items-center gap-2 px-4 py-2.5 text-[10px] font-bold uppercase tracking-wider rounded-xl transition-all duration-200 " +
                (tab === s.key
                  ? 'bg-yellow-500 text-black shadow-lg shadow-yellow-500/20'
                  : 'text-zinc-500 hover:text-white hover:bg-zinc-800/60')
              }
            >
              <s.icon className="w-3.5 h-3.5" />
              {s.label}
              {s.badge > 0 && (
                <span className={
                  "min-w-[18px] h-[18px] flex items-center justify-center rounded-full text-[9px] font-black " +
                  (tab === s.key ? 'bg-black/20 text-black' : 'bg-yellow-500/15 text-yellow-500')
                }>
                  {s.badge}
                </span>
              )}
            </button>
          ))}
        </div>
      </div>

      {/* ──────── TAB: Player Cards ──────── */}
      {tab === 'player_cards' && (
        <>
          {/* Unpaid Player Cards */}
          <motion.div
            className="space-y-3"
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.1, duration: 0.4 }}
          >
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <AlertTriangle className="w-4 h-4 text-amber-400" />
                <h3 className="text-sm font-bold text-white uppercase tracking-wide">
                  {t('revenue.unpaid_player_cards')}
                </h3>
                {unpaidPlayers.length > 0 && (
                  <span className="px-2 py-0.5 bg-amber-500/15 text-amber-400 text-[10px] font-black rounded-full border border-amber-500/20">
                    {unpaidPlayers.length}
                  </span>
                )}
              </div>
            </div>
            {unpaidPlayers.length > 0 ? (
              <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
                <table className="w-full">
                  <thead>
                    <tr className="border-b border-zinc-800/60">
                      <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.player_header')}</th>
                      <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.position')}</th>
                      <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.team_header')}</th>
                      <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.status_header')}</th>
                    </tr>
                  </thead>
                  <motion.tbody variants={containerVariants} initial="hidden" animate="show">
                    {unpaidPlayers.map((p: Player, i: number) => (
                      <motion.tr
                        key={p.id}
                        variants={rowVariants}
                        className={`border-b border-zinc-800/30 hover:bg-zinc-800/20 transition-colors ${i % 2 === 1 ? 'bg-zinc-900/20' : ''}`}
                      >
                        <td className="py-3 px-4 text-sm font-bold text-white">
                          {p.name || `${p.firstName || ''} ${p.lastName || ''}`.trim() || '\u2014'}
                        </td>
                        <td className="py-3 px-4 text-xs text-zinc-400">{p.position || '\u2014'}</td>
                        <td className="py-3 px-4 text-xs text-zinc-400">{p.teamName || t('revenue.no_team')}</td>
                        <td className="py-3 px-4">
                          <span className="text-[10px] font-bold uppercase text-amber-400 bg-amber-500/10 border border-amber-500/20 px-2 py-0.5 rounded-md">{t('revenue.unpaid')}</span>
                        </td>
                      </motion.tr>
                    ))}
                  </motion.tbody>
                </table>
              </div>
            ) : (
              <div className="bg-green-500/5 border border-green-500/20 rounded-xl px-4 py-3 text-sm text-green-400 font-medium flex items-center gap-2">
                <div className="w-1.5 h-1.5 bg-green-400 rounded-full" />
                {t('revenue.all_paid')}
              </div>
            )}
          </motion.div>

          {/* Payment History */}
          <motion.div
            className="space-y-4"
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.2, duration: 0.4 }}
          >
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-bold text-white uppercase tracking-wide">{t('revenue.payment_history')}</h3>
              <div className="flex items-center gap-2">
                <Filter className="w-3.5 h-3.5 text-zinc-600" />
                <select
                  value={typeFilter}
                  onChange={e => setTypeFilter(e.target.value)}
                  className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl px-3 py-1.5 text-xs text-zinc-300 focus:outline-none focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all"
                >
                  <option value="">{t('filter.all_types')}</option>
                  <option value="PLAYER_CARD">{t('revenue.player_card')}</option>
                  <option value="TEAM_ENTRY">{t('revenue.team_entry')}</option>
                </select>
              </div>
            </div>

            {filtered.length > 0 ? (
              <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
                <div className="overflow-x-auto">
                  <table className="w-full">
                    <thead>
                      <tr className="border-b border-zinc-800/60">
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.id')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.type_header')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.amount_header')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.status_header')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.description')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.date')}</th>
                      </tr>
                    </thead>
                    <motion.tbody variants={containerVariants} initial="hidden" animate="show">
                      {filtered.map((p: PaymentRecord, i: number) => (
                        <motion.tr
                          key={p.id}
                          variants={rowVariants}
                          className={`border-b border-zinc-800/30 hover:bg-zinc-800/20 transition-colors ${i % 2 === 1 ? 'bg-zinc-900/20' : ''}`}
                        >
                          <td className="py-3 px-4 text-xs text-zinc-500 font-mono">#{p.id}</td>
                          <td className="py-3 px-4">
                            <span className={`px-2 py-0.5 rounded-md text-[9px] font-black uppercase border ${
                              p.paymentType === 'PLAYER_CARD'
                                ? 'text-blue-400 bg-blue-500/10 border-blue-500/20'
                                : 'text-purple-400 bg-purple-500/10 border-purple-500/20'
                            }`}>
                              {(p.paymentType || '').replace('_', ' ')}
                            </span>
                          </td>
                          <td className="py-3 px-4 text-sm font-bold text-white">
                            {formatCurrency(p.amountCents || 0)}
                          </td>
                          <td className="py-3 px-4">
                            <span className={`text-[10px] font-bold uppercase flex items-center gap-1.5 ${
                              p.status === 'COMPLETED' ? 'text-green-400' :
                              p.status === 'PENDING' ? 'text-yellow-500' : 'text-red-400'
                            }`}>
                              <span className={`w-1.5 h-1.5 rounded-full ${
                                p.status === 'COMPLETED' ? 'bg-green-400' :
                                p.status === 'PENDING' ? 'bg-yellow-500' : 'bg-red-400'
                              }`} />
                              {p.status}
                            </span>
                          </td>
                          <td className="py-3 px-4 text-xs text-zinc-400 max-w-[200px] truncate">
                            {p.description}
                          </td>
                          <td className="py-3 px-4 text-[10px] text-zinc-500">
                            {p.createdAt
                              ? new Date(p.createdAt).toLocaleDateString()
                              : '\u2014'}
                          </td>
                        </motion.tr>
                      ))}
                    </motion.tbody>
                  </table>
                </div>
              </div>
            ) : (
              <div className="p-12 text-center bg-zinc-900/30 backdrop-blur-sm rounded-2xl border border-zinc-800/50 border-dashed">
                <div className="p-3 bg-zinc-800/30 rounded-xl w-fit mx-auto mb-3">
                  <DollarSign className="w-8 h-8 text-zinc-700" />
                </div>
                <p className="text-zinc-500 font-medium text-sm">{t('revenue.no_payments')}</p>
                <p className="text-zinc-600 text-xs mt-1">{t('revenue.no_payments_desc')}</p>
              </div>
            )}
          </motion.div>
        </>
      )}

      {/* ──────── TAB: Event Payments ──────── */}
      {tab === 'event_payments' && (
        <>
          {/* Event Payment Mini-Stats */}
          <motion.div
            className="grid grid-cols-3 gap-4"
            variants={containerVariants}
            initial="hidden"
            animate="show"
          >
            <motion.div
              variants={cardVariants}
              className="bg-gradient-to-br from-green-500/10 to-green-600/5 border border-green-500/20 rounded-2xl p-4 backdrop-blur-sm"
            >
              <div className="flex items-center gap-2 mb-2">
                <CheckCircle2 className="w-4 h-4 text-green-400" />
              </div>
              <p className="text-2xl font-black text-white tracking-tight">{eventPaymentStats.paid}</p>
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">{t('revenue.paid')}</p>
            </motion.div>
            <motion.div
              variants={cardVariants}
              className="bg-gradient-to-br from-yellow-500/10 to-yellow-600/5 border border-yellow-500/20 rounded-2xl p-4 backdrop-blur-sm"
            >
              <div className="flex items-center gap-2 mb-2">
                <Clock className="w-4 h-4 text-yellow-500" />
              </div>
              <p className="text-2xl font-black text-white tracking-tight">{eventPaymentStats.pending}</p>
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">{t('revenue.pending')}</p>
            </motion.div>
            <motion.div
              variants={cardVariants}
              className="bg-gradient-to-br from-red-500/10 to-red-600/5 border border-red-500/20 rounded-2xl p-4 backdrop-blur-sm"
            >
              <div className="flex items-center gap-2 mb-2">
                <AlertTriangle className="w-4 h-4 text-red-400" />
              </div>
              <p className="text-2xl font-black text-white tracking-tight">{eventPaymentStats.overdue}</p>
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">{t('revenue.overdue')}</p>
            </motion.div>
          </motion.div>

          {/* Event Payments Table */}
          <motion.div
            className="space-y-4"
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.1, duration: 0.4 }}
          >
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <CalendarCheck className="w-4 h-4 text-purple-400" />
                <h3 className="text-sm font-bold text-white uppercase tracking-wide">
                  {t('revenue.event_payments')}
                </h3>
                {eventRegistrations.length > 0 && (
                  <span className="px-2 py-0.5 bg-purple-500/15 text-purple-400 text-[10px] font-black rounded-full border border-purple-500/20">
                    {eventRegistrations.length}
                  </span>
                )}
              </div>
              <div className="flex items-center gap-2">
                <Filter className="w-3.5 h-3.5 text-zinc-600" />
                <select
                  value={eventStatusFilter}
                  onChange={e => setEventStatusFilter(e.target.value as typeof eventStatusFilter)}
                  className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl px-3 py-1.5 text-xs text-zinc-300 focus:outline-none focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all"
                >
                  <option value="all">{t('filter.all_types')}</option>
                  <option value="paid">{t('revenue.paid')}</option>
                  <option value="pending">{t('revenue.pending')}</option>
                  <option value="overdue">{t('revenue.overdue')}</option>
                </select>
              </div>
            </div>

            {filteredEventRegs.length > 0 ? (
              <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
                <div className="overflow-x-auto">
                  <table className="w-full">
                    <thead>
                      <tr className="border-b border-zinc-800/60">
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.team')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.event')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.package')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.amount')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.payment_status')}</th>
                      </tr>
                    </thead>
                    <motion.tbody variants={containerVariants} initial="hidden" animate="show">
                      {filteredEventRegs.map(({ reg, event }, i) => {
                        const payStatus = derivePaymentStatus(reg, event);
                        const amount = getEntryAmount(reg);
                        return (
                          <motion.tr
                            key={reg.id}
                            variants={rowVariants}
                            className={`border-b border-zinc-800/30 hover:bg-zinc-800/20 transition-colors ${i % 2 === 1 ? 'bg-zinc-900/20' : ''}`}
                          >
                            <td className="py-3 px-4 text-sm font-bold text-white">{reg.teamName || '\u2014'}</td>
                            <td className="py-3 px-4 text-xs text-zinc-300">{reg.eventName || event.name}</td>
                            <td className="py-3 px-4 text-xs text-zinc-400">{reg.packageName || '\u2014'}</td>
                            <td className="py-3 px-4 text-sm font-bold text-white">
                              {amount > 0 ? formatAmount(amount) : '\u2014'}
                            </td>
                            <td className="py-3 px-4">
                              <span className={`text-[10px] font-bold uppercase flex items-center gap-1.5 ${
                                payStatus === 'paid' ? 'text-green-400' :
                                payStatus === 'pending' ? 'text-yellow-500' : 'text-red-400'
                              }`}>
                                <span className={`w-1.5 h-1.5 rounded-full ${
                                  payStatus === 'paid' ? 'bg-green-400' :
                                  payStatus === 'pending' ? 'bg-yellow-500' : 'bg-red-400'
                                }`} />
                                {t(`revenue.${payStatus}`)}
                              </span>
                            </td>
                          </motion.tr>
                        );
                      })}
                    </motion.tbody>
                  </table>
                </div>
              </div>
            ) : (
              <div className="p-12 text-center bg-zinc-900/30 backdrop-blur-sm rounded-2xl border border-zinc-800/50 border-dashed">
                <div className="p-3 bg-zinc-800/30 rounded-xl w-fit mx-auto mb-3">
                  <Calendar className="w-8 h-8 text-zinc-700" />
                </div>
                <p className="text-zinc-500 font-medium text-sm">{t('revenue.no_event_registrations')}</p>
                <p className="text-zinc-600 text-xs mt-1">{t('revenue.no_event_registrations_desc')}</p>
              </div>
            )}
          </motion.div>

          {/* Registration Completion Status */}
          {eventRegistrations.length > 0 && (
            <motion.div
              className="space-y-4"
              initial={{ opacity: 0, y: 12 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.2, duration: 0.4 }}
            >
              <div className="flex items-center gap-2.5">
                <Users className="w-4 h-4 text-cyan-400" />
                <h3 className="text-sm font-bold text-white uppercase tracking-wide">
                  {t('revenue.registration_status')}
                </h3>
              </div>

              <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
                <div className="overflow-x-auto">
                  <table className="w-full">
                    <thead>
                      <tr className="border-b border-zinc-800/60">
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.team')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.event')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.payment_done')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.roster_submitted')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">{t('revenue.progress')}</th>
                      </tr>
                    </thead>
                    <motion.tbody variants={containerVariants} initial="hidden" animate="show">
                      {eventRegistrations.map(({ reg, event }, i) => {
                        const isPaid = derivePaymentStatus(reg, event) === 'paid';
                        const rosterDone = hasRoster(reg);
                        const pct = registrationProgress(isPaid, rosterDone);
                        return (
                          <motion.tr
                            key={`status-${reg.id}`}
                            variants={rowVariants}
                            className={`border-b border-zinc-800/30 hover:bg-zinc-800/20 transition-colors ${i % 2 === 1 ? 'bg-zinc-900/20' : ''}`}
                          >
                            <td className="py-3 px-4 text-sm font-bold text-white">{reg.teamName || '\u2014'}</td>
                            <td className="py-3 px-4 text-xs text-zinc-300">{reg.eventName || event.name}</td>
                            <td className="py-3 px-4">
                              {isPaid
                                ? <CheckCircle2 className="w-4 h-4 text-green-400" />
                                : <XCircle className="w-4 h-4 text-red-400" />}
                            </td>
                            <td className="py-3 px-4">
                              {rosterDone
                                ? <CheckCircle2 className="w-4 h-4 text-green-400" />
                                : <XCircle className="w-4 h-4 text-red-400" />}
                            </td>
                            <td className="py-3 px-4">
                              <div className="flex items-center gap-2.5">
                                <div className="flex-1 h-1.5 bg-zinc-800/60 rounded-full overflow-hidden max-w-[80px]">
                                  <div
                                    className={`h-full rounded-full transition-all duration-500 ${
                                      pct === 100 ? 'bg-green-400' :
                                      pct >= 50 ? 'bg-yellow-500' : 'bg-red-400'
                                    }`}
                                    style={{ width: `${pct}%` }}
                                  />
                                </div>
                                <span className={`text-[10px] font-bold ${
                                  pct === 100 ? 'text-green-400' :
                                  pct >= 50 ? 'text-yellow-500' : 'text-red-400'
                                }`}>
                                  {pct}%
                                </span>
                              </div>
                            </td>
                          </motion.tr>
                        );
                      })}
                    </motion.tbody>
                  </table>
                </div>
              </div>
            </motion.div>
          )}
        </>
      )}
        </>
      )}
    </div>
  );
}
