import { useState } from 'react';
import { motion } from 'motion/react';
import type { Player, Payment, PaymentTier, EventRegistration } from '../../types';
import { AlertTriangle, Info, DollarSign } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API } from '../../lib/api';

export interface PlayerPaymentsTabProps {
  player: Player;
  token: string | null;
  payments: Payment[];
  pricingTiers: PaymentTier[];
  registrations?: EventRegistration[];
  onRefresh: () => void;
}

export default function PlayerPaymentsTab({ player, token, payments, pricingTiers, registrations = [], onRefresh }: PlayerPaymentsTabProps) {
  const { t } = useLanguage();
  const isVerified = player.isVerified;
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState('');
  const playerCardTier = pricingTiers.find((tier: PaymentTier) => (tier.name || '').toUpperCase() === 'PLAYER_CARD');
  const sortedPayments = [...payments].sort((a: Payment, b: Payment) =>
    new Date(b.createdAt || b.created_at || 0).getTime() - new Date(a.createdAt || a.created_at || 0).getTime()
  );
  const hasCompletedCard = sortedPayments.some((payment: Payment) =>
    (payment.paymentType || payment.payment_type) === 'PLAYER_CARD' && (payment.status || '').toUpperCase() === 'COMPLETED'
  );
  const totalDueCents = isVerified || hasCompletedCard ? 0 : (playerCardTier?.priceCents || playerCardTier?.price_cents || 0);

  const handleCheckout = async () => {
    if (!token || totalDueCents === 0) return;

    setProcessing(true);
    setError('');
    try {
      const res = await fetch(`${API}/payments/checkout/player-card`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        throw new Error(data.error || 'Unable to start checkout');
      }
      if (data.url) {
        window.location.href = data.url;
        return;
      }
      onRefresh();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to start checkout');
    } finally {
      setProcessing(false);
    }
  };

  return (
    <div className="space-y-8">
      {/* Page Header */}
      <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="flex items-center gap-4">
        <div className="w-11 h-11 rounded-2xl bg-green-500/10 border border-green-500/20 flex items-center justify-center">
          <DollarSign className="w-5 h-5 text-green-400" />
        </div>
        <div>
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.tab.payments')}</h3>
          <p className="text-xs text-zinc-500">Manage your dues and view payment history.</p>
        </div>
      </motion.div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {/* Outstanding Balance Card */}
        <motion.div initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.06 }}>
          <div className={`p-5 rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 border-l-[3px] ${
            totalDueCents > 0 ? 'border-l-amber-500' : 'border-l-green-500'
          }`}>
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-4">{t('player.outstanding')}</p>
            <div className="space-y-3">
              <div className="flex justify-between items-center text-sm">
                <span className="text-zinc-400">{t('player.player_card_annual')}</span>
                {totalDueCents === 0 ? (
                  <span className="flex items-center gap-1.5 text-green-400 font-bold max-w-28 text-right">
                    <span className="w-1.5 h-1.5 rounded-full bg-green-400" />
                    {t('player.covered')}
                  </span>
                ) : (
                  <span className="flex items-center gap-1.5 text-red-400 font-bold max-w-28 text-right">
                    <span className="w-1.5 h-1.5 rounded-full bg-red-400" />
                    ${(totalDueCents / 100).toFixed(2)} {t('player.owed')}
                  </span>
                )}
              </div>
              <div className="flex justify-between items-center text-sm">
                <span className="text-zinc-400">{t('player.event_regs')}</span>
                {registrations.length > 0 ? (
                  <span className="flex items-center gap-1.5 text-blue-400 font-bold max-w-28 text-right">
                    <span className="w-1.5 h-1.5 rounded-full bg-blue-400" />
                    {registrations.length} {t('common.active').toLowerCase()}
                  </span>
                ) : (
                  <span className="text-zinc-600 font-bold max-w-28 text-right">{t('common.none')}</span>
                )}
              </div>
              {totalDueCents > 0 && (
                <p className="text-[9px] text-amber-500/80">Player Card must be paid before event participation.</p>
              )}
              <div className="flex justify-between items-center text-sm">
                <span className="text-zinc-400">{t('player.recorded_payments')}</span>
                <span className="text-blue-400 font-bold max-w-28 text-right">{sortedPayments.length}</span>
              </div>
              <div className="pt-3 border-t border-zinc-800/60 flex justify-between items-center">
                <span className="font-bold text-white">{t('player.total_due')}</span>
                {totalDueCents === 0 ? (
                  <span className="font-black tracking-tighter text-xl text-white">$0.00</span>
                ) : (
                  <div className="text-right">
                    <span className="font-black tracking-tighter text-xl text-red-400">${(totalDueCents / 100).toFixed(2)}</span>
                    <p className="text-[9px] text-zinc-600">+ tax at checkout</p>
                  </div>
                )}
              </div>
            </div>
          </div>
        </motion.div>

        {/* Payment History Card */}
        <motion.div initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.12 }}>
          <div className="p-5 rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 space-y-4">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.payment_history')}</p>
            {sortedPayments.length > 0 ? (
              sortedPayments.slice(0, 4).map((payment: Payment, index: number) => (
                <motion.div
                  key={payment.id}
                  initial={{ opacity: 0, x: -8 }}
                  animate={{ opacity: 1, x: 0 }}
                  transition={{ delay: 0.15 + index * 0.05 }}
                  className="flex items-center justify-between text-sm"
                >
                  <div>
                    <p className="text-white font-bold">{payment.description || payment.paymentType || payment.payment_type}</p>
                    <p className="text-[10px] text-zinc-500">{payment.createdAt || payment.created_at ? new Date(payment.createdAt || payment.created_at).toLocaleDateString() : 'No date'}</p>
                  </div>
                  <div className="text-right">
                    <p className="text-white font-bold text-sm">${((payment.amountCents || payment.amount_cents || 0) / 100).toFixed(2)}</p>
                    <span className={`inline-flex items-center gap-1 text-[10px] font-bold uppercase ${(payment.status || '').toUpperCase() === 'COMPLETED' ? 'text-green-400' : 'text-amber-400'}`}>
                      <span className={`w-1.5 h-1.5 rounded-full ${(payment.status || '').toUpperCase() === 'COMPLETED' ? 'bg-green-400' : 'bg-amber-400'}`} />
                      {payment.status || 'PENDING'}
                    </span>
                  </div>
                </motion.div>
              ))
            ) : (
              <p className="text-sm text-zinc-500 italic">{t('player.no_payments')}</p>
            )}
          </div>
        </motion.div>
      </div>

      {totalDueCents > 0 && (
        <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.18 }} className="space-y-3">
          <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 space-y-2 text-sm">
            <div className="flex justify-between text-zinc-400"><span>Player Card</span><span className="text-white font-bold">${(totalDueCents / 100).toFixed(2)}</span></div>
            <p className="text-[9px] text-zinc-600 pt-1">Tax will be calculated at checkout by Stripe.</p>
          </div>
          <button
            type="button"
            onClick={handleCheckout}
            disabled={processing}
            className="px-6 py-3.5 bg-yellow-500 text-black text-xs font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60 shadow-[0_0_20px_rgba(234,179,8,0.15)]"
          >
            {processing ? t('player.starting_checkout') : t('player.pay_player_card')}
          </button>
        </motion.div>
      )}

      {error && (
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} className="flex items-start gap-3 p-4 bg-red-500/10 backdrop-blur-sm rounded-2xl border border-red-500/20 text-xs text-red-400">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <p>{error}</p>
        </motion.div>
      )}

      <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ delay: 0.24 }} className="flex items-start gap-3 p-4 bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 text-xs text-zinc-400">
        <Info className="w-4 h-4 text-zinc-500 shrink-0 mt-0.5" />
        <p>{t('player.payment_disclaimer')}</p>
      </motion.div>
    </div>
  );
}
