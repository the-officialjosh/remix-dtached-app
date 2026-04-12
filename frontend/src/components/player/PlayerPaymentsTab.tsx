import { useState, useEffect, useRef } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import type { Player, Payment, PaymentTier, EventRegistration } from '../../types';
import {
  CreditCard, Receipt, CheckCircle, AlertTriangle, Info, ArrowUpRight,
  ShieldCheck, Clock, Zap, Banknote, CircleDollarSign, TrendingUp,
} from 'lucide-react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API } from '../../lib/api';

// ═══════════════════════════════════════════════════════════════════════════════
// PLAYER PAYMENTS TAB — Premium Athlete Payment Experience
// Fintech hero balance · Receipt-style breakdown · Timeline history
// ═══════════════════════════════════════════════════════════════════════════════

export interface PlayerPaymentsTabProps {
  player: Player;
  token: string | null;
  payments: Payment[];
  pricingTiers: PaymentTier[];
  registrations?: EventRegistration[];
  onRefresh: () => void;
}

// ── Glass utility ─────────────────────────────────────────────────────────────
const glass = 'bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl';

// ── Animated counter ──────────────────────────────────────────────────────────
function AnimatedAmount({ value, className }: { value: number; className?: string }) {
  const [display, setDisplay] = useState(0);
  const ref = useRef<number | null>(null);

  useEffect(() => {
    const start = display;
    const diff = value - start;
    if (diff === 0) return;
    const duration = 800;
    const startTime = performance.now();

    const tick = (now: number) => {
      const elapsed = now - startTime;
      const progress = Math.min(elapsed / duration, 1);
      // ease-out cubic
      const eased = 1 - Math.pow(1 - progress, 3);
      setDisplay(Math.round((start + diff * eased) * 100) / 100);
      if (progress < 1) ref.current = requestAnimationFrame(tick);
    };
    ref.current = requestAnimationFrame(tick);
    return () => { if (ref.current) cancelAnimationFrame(ref.current); };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [value]);

  return (
    <span className={className}>
      ${display.toFixed(2)}
    </span>
  );
}

// ── Status pulse ring ─────────────────────────────────────────────────────────
function StatusPulse({ clear }: { clear: boolean }) {
  return (
    <div className="relative">
      <div className={cn(
        'w-3 h-3 rounded-full',
        clear ? 'bg-emerald-500' : 'bg-amber-500'
      )} />
      <div className={cn(
        'absolute inset-0 w-3 h-3 rounded-full animate-ping',
        clear ? 'bg-emerald-500/40' : 'bg-amber-500/40'
      )} />
    </div>
  );
}

// ── Timeline dot ──────────────────────────────────────────────────────────────
function TimelineDot({ status }: { status: string }) {
  const isCompleted = status.toUpperCase() === 'COMPLETED';
  return (
    <div className={cn(
      'w-2.5 h-2.5 rounded-full ring-[3px] ring-zinc-900/80 shrink-0',
      isCompleted ? 'bg-emerald-500' : 'bg-amber-500'
    )} />
  );
}

// ═════════════════════════════════════════════════════════════════════════════════
// MAIN COMPONENT
// ═════════════════════════════════════════════════════════════════════════════════

export default function PlayerPaymentsTab({
  player, token, payments, pricingTiers, registrations = [], onRefresh,
}: PlayerPaymentsTabProps) {
  const { t } = useLanguage();
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState('');
  const [showAllHistory, setShowAllHistory] = useState(false);

  // ── Derived data ────────────────────────────────────────────────────────────
  const isVerified = player.isVerified;
  const playerCardTier = pricingTiers.find(
    (tier: PaymentTier) => (tier.name || '').toUpperCase() === 'PLAYER_CARD'
  );
  const sortedPayments = [...payments].sort(
    (a: Payment, b: Payment) =>
      new Date(b.createdAt || b.created_at || 0).getTime() -
      new Date(a.createdAt || a.created_at || 0).getTime()
  );
  const hasCompletedCard = sortedPayments.some(
    (p: Payment) =>
      (p.paymentType || p.payment_type) === 'PLAYER_CARD' &&
      (p.status || '').toUpperCase() === 'COMPLETED'
  );
  const totalDueCents = isVerified || hasCompletedCard
    ? 0
    : (playerCardTier?.priceCents || playerCardTier?.price_cents || 0);
  const totalPaidCents = sortedPayments
    .filter((p: Payment) => (p.status || '').toUpperCase() === 'COMPLETED')
    .reduce((sum: number, p: Payment) => sum + (p.amountCents || p.amount_cents || 0), 0);
  const isAllClear = totalDueCents === 0;
  const visiblePayments = showAllHistory ? sortedPayments : sortedPayments.slice(0, 5);

  // ── Checkout handler ────────────────────────────────────────────────────────
  const handleCheckout = async () => {
    if (!token || totalDueCents === 0) return;
    setProcessing(true);
    setError('');
    try {
      const res = await fetch(`${API}/payments/checkout/player-card`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || 'Unable to start checkout');
      if (data.url) { window.location.href = data.url; return; }
      onRefresh();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to start checkout');
    } finally {
      setProcessing(false);
    }
  };

  // ── Animations ──────────────────────────────────────────────────────────────
  const sectionIn = (i: number) => ({
    initial: { opacity: 0, y: 24 },
    animate: { opacity: 1, y: 0 },
    transition: { delay: i * 0.08, duration: 0.5, ease: [0.25, 0.46, 0.45, 0.94] },
  });

  return (
    <div className="space-y-6">

      {/* ═══════════════════════════════════════════════════════════════════════
          1. BALANCE HERO
          Large fintech-style balance display with status glow
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section {...sectionIn(0)} className="relative overflow-hidden">
        {/* Ambient glow behind the card */}
        <div className={cn(
          'absolute -top-20 left-1/2 -translate-x-1/2 w-[400px] h-[200px] rounded-full blur-[100px] opacity-20 pointer-events-none',
          isAllClear ? 'bg-emerald-500' : 'bg-amber-500'
        )} />

        <div className={cn(glass, 'relative p-6 sm:p-8')}>
          {/* Top bar */}
          <div className="flex items-center justify-between mb-8">
            <div className="flex items-center gap-3">
              <div className={cn(
                'w-10 h-10 rounded-xl flex items-center justify-center',
                isAllClear ? 'bg-emerald-500/10 border border-emerald-500/20' : 'bg-amber-500/10 border border-amber-500/20'
              )}>
                {isAllClear
                  ? <ShieldCheck className="w-5 h-5 text-emerald-400" />
                  : <CircleDollarSign className="w-5 h-5 text-amber-400" />
                }
              </div>
              <div>
                <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">
                  {t('player.tab.payments')}
                </h3>
                <p className="text-[10px] text-zinc-500 font-medium mt-0.5">
                  {isAllClear ? 'All dues cleared' : 'Outstanding balance due'}
                </p>
              </div>
            </div>
            <div className="flex items-center gap-2">
              <StatusPulse clear={isAllClear} />
              <span className={cn(
                'text-[10px] font-black uppercase tracking-[0.15em]',
                isAllClear ? 'text-emerald-400' : 'text-amber-400'
              )}>
                {isAllClear ? 'Clear' : 'Due'}
              </span>
            </div>
          </div>

          {/* Giant balance amount */}
          <div className="text-center mb-6">
            <p className="text-[10px] text-zinc-600 uppercase font-bold tracking-[0.25em] mb-2">
              {t('player.total_due') || 'Total Due'}
            </p>
            <motion.div
              initial={{ scale: 0.8, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              transition={{ delay: 0.3, duration: 0.5, type: 'spring', stiffness: 100 }}
            >
              <AnimatedAmount
                value={totalDueCents / 100}
                className={cn(
                  'text-5xl sm:text-6xl font-black tabular-nums tracking-tight',
                  isAllClear ? 'text-white' : 'text-amber-400'
                )}
              />
            </motion.div>
            {totalDueCents > 0 && (
              <motion.p
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ delay: 0.6 }}
                className="text-[10px] text-zinc-600 mt-1"
              >
                + applicable taxes at checkout
              </motion.p>
            )}
          </div>

          {/* Quick stat pills */}
          <div className="flex flex-wrap justify-center gap-2">
            <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-800/60 border border-zinc-700/30">
              <TrendingUp className="w-3 h-3 text-zinc-500" />
              <span className="text-[10px] text-zinc-400 font-bold">
                Total paid: <span className="text-white">${(totalPaidCents / 100).toFixed(2)}</span>
              </span>
            </div>
            <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-800/60 border border-zinc-700/30">
              <Receipt className="w-3 h-3 text-zinc-500" />
              <span className="text-[10px] text-zinc-400 font-bold">
                Transactions: <span className="text-white">{sortedPayments.length}</span>
              </span>
            </div>
            {registrations.length > 0 && (
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-800/60 border border-zinc-700/30">
                <Zap className="w-3 h-3 text-blue-400" />
                <span className="text-[10px] text-zinc-400 font-bold">
                  Events: <span className="text-blue-400">{registrations.length} active</span>
                </span>
              </div>
            )}
          </div>
        </div>
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          2. INVOICE BREAKDOWN
          Receipt-style line items when there's an outstanding balance
          ═══════════════════════════════════════════════════════════════════════ */}
      {totalDueCents > 0 && (
        <motion.section {...sectionIn(1)}>
          <div className={cn(glass, 'overflow-hidden')}>
            {/* Receipt header */}
            <div className="px-5 py-4 border-b border-zinc-800/60 flex items-center gap-3">
              <div className="w-8 h-8 rounded-lg bg-amber-500/10 border border-amber-500/20 flex items-center justify-center">
                <Banknote className="w-4 h-4 text-amber-400" />
              </div>
              <div>
                <p className="text-sm font-black text-white uppercase italic tracking-tighter">Invoice</p>
                <p className="text-[10px] text-zinc-600">Payment required to activate player card</p>
              </div>
            </div>

            {/* Line items */}
            <div className="p-5 space-y-3">
              {/* Player Card line */}
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="w-8 h-8 rounded-lg bg-yellow-500/8 flex items-center justify-center">
                    <CreditCard className="w-4 h-4 text-yellow-500/70" />
                  </div>
                  <div>
                    <p className="text-sm text-white font-bold">
                      {t('player.player_card_annual') || 'Player Card (Annual)'}
                    </p>
                    <p className="text-[10px] text-zinc-600">League membership &middot; Digital ID</p>
                  </div>
                </div>
                <span className="text-sm font-black text-white tabular-nums">
                  ${(totalDueCents / 100).toFixed(2)}
                </span>
              </div>

              {/* Divider */}
              <div className="border-t border-dashed border-zinc-800/80 my-1" />

              {/* Subtotal */}
              <div className="flex items-center justify-between text-sm">
                <span className="text-zinc-500">Subtotal</span>
                <span className="text-zinc-300 font-bold tabular-nums">
                  ${(totalDueCents / 100).toFixed(2)}
                </span>
              </div>
              <div className="flex items-center justify-between text-sm">
                <span className="text-zinc-500">Tax</span>
                <span className="text-zinc-500 font-medium text-xs italic">
                  Calculated at checkout
                </span>
              </div>

              {/* Total */}
              <div className="border-t border-zinc-800/60 pt-3 flex items-center justify-between">
                <span className="text-white font-black uppercase text-sm tracking-wide">
                  {t('player.total_due') || 'Total Due'}
                </span>
                <span className="text-xl font-black text-amber-400 tabular-nums tracking-tight">
                  ${(totalDueCents / 100).toFixed(2)}
                </span>
              </div>
            </div>

            {/* CTA inside the receipt */}
            <div className="px-5 pb-5">
              <button
                type="button"
                onClick={handleCheckout}
                disabled={processing}
                className={cn(
                  'w-full relative py-4 rounded-xl text-sm font-black uppercase tracking-[0.15em] transition-all',
                  'bg-gradient-to-r from-yellow-500 to-amber-500 text-black',
                  'hover:from-yellow-400 hover:to-amber-400',
                  'disabled:opacity-50 disabled:cursor-not-allowed',
                  'shadow-[0_0_30px_rgba(234,179,8,0.2)] hover:shadow-[0_0_40px_rgba(234,179,8,0.3)]',
                  'active:scale-[0.98]'
                )}
              >
                <span className="flex items-center justify-center gap-2">
                  {processing ? (
                    <>
                      <motion.div
                        animate={{ rotate: 360 }}
                        transition={{ duration: 1, repeat: Infinity, ease: 'linear' }}
                        className="w-4 h-4 border-2 border-black/30 border-t-black rounded-full"
                      />
                      {t('player.starting_checkout') || 'Starting Checkout...'}
                    </>
                  ) : (
                    <>
                      {t('player.pay_player_card') || 'Pay Player Card'}
                      <ArrowUpRight className="w-4 h-4" />
                    </>
                  )}
                </span>
              </button>
              <p className="text-[9px] text-zinc-600 text-center mt-2.5 flex items-center justify-center gap-1.5">
                <ShieldCheck className="w-3 h-3" />
                Secure checkout powered by Stripe
              </p>
            </div>
          </div>
        </motion.section>
      )}

      {/* All clear celebration */}
      {isAllClear && sortedPayments.length > 0 && (
        <motion.section {...sectionIn(1)}>
          <div className={cn(glass, 'p-5 border-l-[3px] border-l-emerald-500')}>
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-emerald-500/10 border border-emerald-500/20 flex items-center justify-center shrink-0">
                <CheckCircle className="w-5 h-5 text-emerald-400" />
              </div>
              <div>
                <p className="text-sm font-black text-emerald-400 uppercase italic tracking-tighter">
                  All Dues Cleared
                </p>
                <p className="text-xs text-zinc-500 mt-0.5">
                  Your player card is active. No outstanding payments.
                </p>
              </div>
            </div>
          </div>
        </motion.section>
      )}

      {/* ═══════════════════════════════════════════════════════════════════════
          3. PAYMENT TIMELINE
          Vertical timeline with status dots
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section {...sectionIn(2)}>
        <div className={cn(glass, 'p-5')}>
          {/* Section header */}
          <div className="flex items-center justify-between mb-5">
            <div className="flex items-center gap-2">
              <Clock className="w-4 h-4 text-zinc-500" />
              <h3 className="text-sm font-black uppercase italic tracking-tighter text-white">
                {t('player.payment_history') || 'Payment History'}
              </h3>
            </div>
            <span className="text-[10px] font-bold text-zinc-600 uppercase tracking-wide tabular-nums">
              {sortedPayments.length} {sortedPayments.length === 1 ? 'record' : 'records'}
            </span>
          </div>

          {sortedPayments.length === 0 ? (
            <div className="flex flex-col items-center justify-center py-10 gap-3">
              <div className="w-14 h-14 rounded-2xl bg-zinc-800/60 border border-zinc-700/30 flex items-center justify-center">
                <Receipt className="w-6 h-6 text-zinc-700" />
              </div>
              <p className="text-sm text-zinc-600 font-bold">
                {t('player.no_payments') || 'No payments recorded.'}
              </p>
              <p className="text-[10px] text-zinc-700 max-w-[240px] text-center">
                Payments will appear here once you complete a transaction.
              </p>
            </div>
          ) : (
            <div className="relative">
              {/* Timeline line */}
              <div className="absolute left-[4.5px] top-3 bottom-3 w-px bg-zinc-800/80" />

              <div className="space-y-1">
                <AnimatePresence>
                  {visiblePayments.map((payment: Payment, index: number) => {
                    const isCompleted = (payment.status || '').toUpperCase() === 'COMPLETED';
                    const amount = (payment.amountCents || payment.amount_cents || 0) / 100;
                    const date = payment.createdAt || payment.created_at;
                    const type = payment.description || payment.paymentType || payment.payment_type || 'Payment';

                    return (
                      <motion.div
                        key={payment.id}
                        initial={{ opacity: 0, x: -12 }}
                        animate={{ opacity: 1, x: 0 }}
                        exit={{ opacity: 0, x: -12 }}
                        transition={{ delay: 0.1 + index * 0.04, duration: 0.3 }}
                        className="flex items-start gap-3 py-3 pl-0.5 group"
                      >
                        {/* Timeline dot */}
                        <div className="mt-1.5 relative z-10">
                          <TimelineDot status={payment.status || 'PENDING'} />
                        </div>

                        {/* Content */}
                        <div className="flex-1 min-w-0 flex items-start justify-between gap-3">
                          <div className="min-w-0">
                            <p className="text-sm font-bold text-zinc-200 truncate">
                              {type}
                            </p>
                            <p className="text-[10px] text-zinc-600 mt-0.5">
                              {date ? new Date(date).toLocaleDateString('en-US', {
                                month: 'short', day: 'numeric', year: 'numeric'
                              }) : 'No date'}
                            </p>
                          </div>
                          <div className="text-right shrink-0">
                            <p className="text-sm font-black text-white tabular-nums">
                              ${amount.toFixed(2)}
                            </p>
                            <span className={cn(
                              'inline-flex items-center gap-1 text-[9px] font-black uppercase tracking-wider mt-0.5',
                              isCompleted ? 'text-emerald-400' : 'text-amber-400'
                            )}>
                              <span className={cn(
                                'w-1 h-1 rounded-full',
                                isCompleted ? 'bg-emerald-400' : 'bg-amber-400'
                              )} />
                              {payment.status || 'PENDING'}
                            </span>
                          </div>
                        </div>
                      </motion.div>
                    );
                  })}
                </AnimatePresence>
              </div>

              {/* Show more/less */}
              {sortedPayments.length > 5 && (
                <motion.button
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  transition={{ delay: 0.4 }}
                  onClick={() => setShowAllHistory(!showAllHistory)}
                  className="mt-3 w-full py-2.5 text-[10px] font-black uppercase tracking-[0.15em] text-zinc-500 hover:text-zinc-300 transition-colors rounded-lg hover:bg-zinc-800/40"
                >
                  {showAllHistory
                    ? `Show less`
                    : `View all ${sortedPayments.length} transactions`
                  }
                </motion.button>
              )}
            </div>
          )}
        </div>
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          4. ERROR STATE
          ═══════════════════════════════════════════════════════════════════════ */}
      <AnimatePresence>
        {error && (
          <motion.div
            initial={{ opacity: 0, y: 12, height: 0 }}
            animate={{ opacity: 1, y: 0, height: 'auto' }}
            exit={{ opacity: 0, y: -8, height: 0 }}
            className="flex items-start gap-3 p-4 bg-red-500/8 backdrop-blur-sm rounded-2xl border border-red-500/20"
          >
            <div className="w-8 h-8 rounded-lg bg-red-500/10 flex items-center justify-center shrink-0">
              <AlertTriangle className="w-4 h-4 text-red-400" />
            </div>
            <div className="flex-1 min-w-0">
              <p className="text-xs font-bold text-red-400">Checkout Error</p>
              <p className="text-[11px] text-red-400/70 mt-0.5">{error}</p>
            </div>
            <button
              onClick={() => setError('')}
              className="text-red-400/50 hover:text-red-400 text-xs font-bold shrink-0"
            >
              Dismiss
            </button>
          </motion.div>
        )}
      </AnimatePresence>

      {/* ═══════════════════════════════════════════════════════════════════════
          5. DISCLAIMER FOOTER
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section {...sectionIn(3)}>
        <div className="flex items-start gap-3 p-4 rounded-xl bg-zinc-900/30 border border-zinc-800/30">
          <Info className="w-4 h-4 text-zinc-700 shrink-0 mt-0.5" />
          <p className="text-[10px] text-zinc-600 leading-relaxed">
            {t('player.payment_disclaimer') || 'You are responsible for your own Player Card fee. In some cases, your team may choose to cover it on your behalf. All payments are non-refundable per organizational policy.'}
          </p>
        </div>
      </motion.section>
    </div>
  );
}
