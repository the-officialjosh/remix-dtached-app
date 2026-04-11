import { useState } from 'react';
import type { Player, Payment, PaymentTier, EventRegistration } from '../../types';
import { AlertTriangle, Info } from 'lucide-react';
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
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.tab.payments')}</h3>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="p-5 rounded-2xl border border-zinc-800 bg-zinc-800/30">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-3">{t('player.outstanding')}</p>
          <div className="space-y-3">
            <div className="flex justify-between items-center text-sm">
              <span className="text-zinc-400">{t('player.player_card_annual')}</span>
              {totalDueCents === 0 ? (
                <span className="text-green-400 font-bold max-w-24 text-right">{t('player.covered')}</span>
              ) : (
                <span className="text-red-400 font-bold max-w-24 text-right">${(totalDueCents / 100).toFixed(2)} {t('player.owed')}</span>
              )}
            </div>
            <div className="flex justify-between items-center text-sm">
              <span className="text-zinc-400">{t('player.event_regs')}</span>
              {registrations.length > 0 ? (
                <span className="text-blue-400 font-bold max-w-24 text-right">{registrations.length} {t('common.active').toLowerCase()}</span>
              ) : (
                <span className="text-zinc-600 font-bold max-w-24 text-right">{t('common.none')}</span>
              )}
            </div>
            {totalDueCents > 0 && (
              <p className="text-[9px] text-amber-500/80">Player Card must be paid before event participation.</p>
            )}
            <div className="flex justify-between items-center text-sm">
              <span className="text-zinc-400">{t('player.recorded_payments')}</span>
              <span className="text-blue-400 font-bold max-w-24 text-right">{sortedPayments.length}</span>
            </div>
            <div className="pt-3 border-t border-zinc-800 flex justify-between items-center">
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

        <div className="p-5 rounded-2xl border border-zinc-800 bg-zinc-800/30 space-y-4">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.payment_history')}</p>
          {sortedPayments.length > 0 ? (
            sortedPayments.slice(0, 4).map((payment: Payment) => (
              <div key={payment.id} className="flex items-center justify-between text-sm">
                <div>
                  <p className="text-white font-bold">{payment.description || payment.paymentType || payment.payment_type}</p>
                  <p className="text-[10px] text-zinc-500">{payment.createdAt || payment.created_at ? new Date(payment.createdAt || payment.created_at).toLocaleDateString() : 'No date'}</p>
                </div>
                <div className="text-right">
                  <p className="text-white font-bold text-sm">${((payment.amountCents || payment.amount_cents || 0) / 100).toFixed(2)}</p>
                  <span className={`text-[10px] font-bold uppercase ${(payment.status || '').toUpperCase() === 'COMPLETED' ? 'text-green-400' : 'text-amber-400'}`}>
                    {payment.status || 'PENDING'}
                  </span>
                </div>
              </div>
            ))
          ) : (
            <p className="text-sm text-zinc-500 italic">{t('player.no_payments')}</p>
          )}
        </div>
      </div>

      {totalDueCents > 0 && (
        <div className="space-y-3">
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl p-4 space-y-2 text-sm">
            <div className="flex justify-between text-zinc-400"><span>Player Card</span><span className="text-white font-bold">${(totalDueCents / 100).toFixed(2)}</span></div>
            <p className="text-[9px] text-zinc-600 pt-1">Tax will be calculated at checkout by Stripe.</p>
          </div>
          <button
            type="button"
            onClick={handleCheckout}
            disabled={processing}
            className="px-4 py-3 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60"
          >
            {processing ? t('player.starting_checkout') : t('player.pay_player_card')}
          </button>
        </div>
      )}

      {error && (
        <div className="flex items-start gap-3 p-4 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <p>{error}</p>
        </div>
      )}

      <div className="flex items-start gap-3 p-4 bg-zinc-800/20 rounded-xl border border-zinc-800 text-xs text-zinc-400">
        <Info className="w-4 h-4 text-zinc-500 shrink-0 mt-0.5" />
        <p>{t('player.payment_disclaimer')}</p>
      </div>
    </div>
  );
}
