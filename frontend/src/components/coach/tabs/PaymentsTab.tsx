import type { Team, Player, PaymentTier, PaymentSummary, EventRegistration, Payment } from '../../../types';
import React, { useEffect, useMemo, useState } from 'react';

import { AlertCircle, CreditCard, Download, Receipt, CheckSquare, Square } from 'lucide-react';
import { api } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { useLanguage } from '../../../lib/LanguageContext';
import PaymentConfirmModal from '../../shared/PaymentConfirmModal';

type PaymentTab = 'cards' | 'events' | 'history';

export default function PaymentsTab({ team }: { team: Team }) {
  const { t } = useLanguage();
  const [subTab, setSubTab] = useState<PaymentTab>('cards');
  const [summary, setSummary] = useState<PaymentSummary | null>(null);
  const [tiers, setTiers] = useState<PaymentTier[]>([]);
  const [registrations, setRegistrations] = useState<EventRegistration[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [checkoutLoading, setCheckoutLoading] = useState(false);
  const [payModal, setPayModal] = useState<{ type: 'player-card' | 'team-entry'; playerId?: number } | null>(null);
  const { token } = useAuth();

  // Bulk selection state
  const [selectedCardPlayerIds, setSelectedCardPlayerIds] = useState<Set<number>>(new Set());
  const [selectedEventEntries, setSelectedEventEntries] = useState<Map<number, number>>(new Map()); // regId -> slots

  useEffect(() => {
    if (!team?.id || !token) return;

    let cancelled = false;
    setLoading(true);
    setError('');

    Promise.all([
      api.coach.getPaymentSummary(),
      api.payments.getTiers().catch(() => []),
      api.events.getTeamRegistrations(team.id).catch(() => []),
    ])
      .then(([summaryData, tiersData, regsData]) => {
        if (cancelled) return;
        setSummary(summaryData);
        setTiers(Array.isArray(tiersData) ? tiersData : []);
        setRegistrations(Array.isArray(regsData) ? regsData : []);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(err instanceof Error ? err.message : t('coach.payments.err_load'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [team?.id, token]);

  const playerCardTier = useMemo(
    () => tiers.find((tier: PaymentTier) => (tier.name || '').toUpperCase() === 'PLAYER_CARD'),
    [tiers]
  );

  const roster = team?.roster || [];
  const verifiedPlayerIds = new Set<number>((summary?.verifiedPlayerIds || []).map((id: number) => Number(id)));
  const unverifiedPlayers = roster.filter((player: Player) => {
    const playerId = Number(player.id);
    return !verifiedPlayerIds.has(playerId) && !player.isVerified;
  });
  const sortedPayments = [...(summary?.payments || [])].sort((a: Payment, b: Payment) =>
    new Date(b.createdAt || b.created_at || 0).getTime() - new Date(a.createdAt || a.created_at || 0).getTime()
  );

  const formatCurrency = (cents: number) => `$${((cents || 0) / 100).toFixed(2)}`;
  const formatDate = (value: string | null | undefined) => {
    if (!value) return 'N/A';
    return new Date(value).toLocaleDateString();
  };

  const payForPlayer = async (playerId: number) => {
    if (!token || !team?.id) return;
    setCheckoutLoading(true);
    setError('');
    try {
      const data = await api.payments.checkoutPlayerCardByCoach({ playerIds: [playerId] });
      if (data.url) { window.location.href = data.url; return; }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('coach.payments.err_checkout'));
    } finally {
      setCheckoutLoading(false);
    }
  };

  // Bulk checkout
  const bulkTotal = useMemo(() => {
    let total = 0;
    const cardPrice = playerCardTier?.priceCents || playerCardTier?.price_cents || 0;
    total += selectedCardPlayerIds.size * cardPrice;

    for (const [regId, slots] of selectedEventEntries) {
      const reg = registrations.find((r: EventRegistration) => r.id === regId);
      if (reg) {
        const fee = reg.packagePrice || 0;
        total += Math.round(fee * 100) * slots;
      }
    }
    return total;
  }, [selectedCardPlayerIds, selectedEventEntries, playerCardTier, registrations]);

  const handleBulkCheckout = async () => {
    if (!token || bulkTotal === 0) return;
    setCheckoutLoading(true);
    setError('');
    try {
      const eventEntries = Array.from(selectedEventEntries.entries()).map(([regId, slots]) => ({
        eventRegistrationId: regId,
        slots,
      }));

      const data = await api.payments.checkoutCoachBulk({
        playerCardPlayerIds: Array.from(selectedCardPlayerIds),
        eventEntries: eventEntries.length > 0 ? eventEntries : null,
      });
      if (data.url) { window.location.href = data.url; return; }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('coach.payments.err_checkout'));
    } finally {
      setCheckoutLoading(false);
    }
  };

  const toggleCardPlayer = (playerId: number) => {
    setSelectedCardPlayerIds((prev) => {
      const next = new Set(prev);
      if (next.has(playerId)) next.delete(playerId);
      else next.add(playerId);
      return next;
    });
  };

  const toggleAllCards = () => {
    if (selectedCardPlayerIds.size === unverifiedPlayers.length) {
      setSelectedCardPlayerIds(new Set());
    } else {
      setSelectedCardPlayerIds(new Set(unverifiedPlayers.map(( p: Player) => Number(p.id))));
    }
  };

  const toggleEventEntry = (regId: number, unpaidSlots: number) => {
    setSelectedEventEntries((prev) => {
      const next = new Map(prev);
      if (next.has(regId)) next.delete(regId);
      else next.set(regId, unpaidSlots);
      return next;
    });
  };

  if (!team) return null;

  const hasSelections = selectedCardPlayerIds.size > 0 || selectedEventEntries.size > 0;

  return (
    <>
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('coach.payments.title')}</h3>
      </div>

      <div className="flex gap-2 border-b border-zinc-800 pb-2">
        {[
          ['cards', t('coach.payments.tab_cards')],
          ['events', t('coach.payments.tab_events')],
          ['history', t('coach.payments.tab_history')],
        ].map(([key, label]) => (
          <button
            key={key}
            onClick={() => setSubTab(key as PaymentTab)}
            className={`px-4 py-2 text-xs font-bold uppercase rounded-xl transition-all ${
              subTab === key ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white hover:bg-zinc-800'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {loading ? (
        <div className="flex justify-center py-12">
          <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
        </div>
      ) : (
        <>
          {subTab === 'cards' && (
            <div className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <SummaryCard label={t('coach.payments.card_roster')} value={summary?.rosterCount ?? roster.length} />
                <SummaryCard label={t('coach.payments.card_verified')} value={summary?.verifiedRosterCount ?? verifiedPlayerIds.size} accent="text-green-400" />
                <SummaryCard label={t('coach.payments.card_needs')} value={summary?.unverifiedRosterCount ?? unverifiedPlayers.length} accent="text-red-400" />
              </div>

              <div className="flex items-center gap-2 bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl text-zinc-400 text-xs">
                <AlertCircle className="w-4 h-4 shrink-0 text-zinc-500" />
                {t('coach.payments.cards_info')}
              </div>

              <div className="bg-zinc-800/20 rounded-xl overflow-hidden border border-zinc-800">
                <table className="w-full text-left">
                  <thead>
                    <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
                      <th className="px-4 py-3 w-10">
                        {unverifiedPlayers.length > 0 && (
                          <button onClick={toggleAllCards} className="text-zinc-400 hover:text-white transition-colors">
                            {selectedCardPlayerIds.size === unverifiedPlayers.length ? (
                              <CheckSquare className="w-4 h-4 text-yellow-500" />
                            ) : (
                              <Square className="w-4 h-4" />
                            )}
                          </button>
                        )}
                      </th>
                      <th className="px-4 py-3">{t('coach.payments.col_player')}</th>
                      <th className="px-4 py-3">{t('coach.payments.col_card_status')}</th>
                      <th className="px-4 py-3 text-right">{t('coach.payments.col_action')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {roster.map((player: Player) => {
                      const playerId = Number(player.id);
                      const verified = verifiedPlayerIds.has(playerId)
                        || !!player.isVerified;

                      return (
                        <tr key={player.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30">
                          <td className="px-4 py-3">
                            {!verified && (
                              <button onClick={() => toggleCardPlayer(playerId)} className="text-zinc-400 hover:text-white transition-colors">
                                {selectedCardPlayerIds.has(playerId) ? (
                                  <CheckSquare className="w-4 h-4 text-yellow-500" />
                                ) : (
                                  <Square className="w-4 h-4" />
                                )}
                              </button>
                            )}
                          </td>
                          <td className="px-4 py-3 text-sm font-bold text-white">
                            {player.name}
                          </td>
                          <td className="px-4 py-3">
                            <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${
                              verified ? 'text-green-400 bg-green-500/10' : 'text-red-400 bg-red-500/10'
                            }`}>
                              {verified ? t('coach.payments.status_verified') : t('coach.payments.needs_player_card')}
                            </span>
                          </td>
                          <td className="px-4 py-3 text-right text-[10px] uppercase tracking-widest text-zinc-500">
                            {verified ? t('coach.payments.covered') : (
                              <button
                                onClick={() => setPayModal({ type: 'player-card', playerId })}
                                disabled={checkoutLoading}
                                className="px-3 py-1 bg-zinc-700 text-zinc-300 font-black text-[10px] uppercase rounded-lg hover:bg-zinc-600 disabled:opacity-50 transition-all"
                              >
                                {checkoutLoading ? '...' : `${t('coach.payments.pay_prefix')} ${playerCardTier ? formatCurrency(playerCardTier.priceCents || playerCardTier.price_cents || 0) : ''}`}
                              </button>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                    {roster.length === 0 && (
                      <tr>
                        <td colSpan={4} className="px-4 py-8 text-center text-sm text-zinc-500">{t('coach.payments.no_players_roster')}</td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {subTab === 'events' && (() => {
            const teamEntryPayments = sortedPayments.filter((p: Payment) => (p.paymentType || p.payment_type) === 'TEAM_ENTRY');

            return (
              <div className="space-y-4">
                {/* Explainer */}
                <div className="flex items-center gap-2 bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl text-zinc-400 text-xs">
                  <AlertCircle className="w-4 h-4 shrink-0 text-zinc-500" />
                  {t('coach.payments.events_info')}
                </div>

                {/* Per-Registration Cards */}
                {registrations.length > 0 ? (
                  <div className="space-y-3">
                    {registrations.map((reg: EventRegistration) => {
                      const fullyPaid = reg.paymentStatus === 'PAID';
                      const packagePrice = reg.packagePrice || 0;
                      const isSelected = selectedEventEntries.has(reg.id);
                      const canCheckout = !fullyPaid && packagePrice > 0;

                      return (
                        <div key={reg.id} className={`border rounded-2xl p-5 space-y-3 ${fullyPaid ? 'bg-green-500/5 border-green-500/20' : 'bg-zinc-800/30 border-zinc-800'}`}>
                          <div className="flex items-start justify-between gap-4">
                            <div className="flex items-start gap-3">
                              {canCheckout && (
                                <button onClick={() => toggleEventEntry(reg.id, 1)} className="mt-0.5 text-zinc-400 hover:text-white transition-colors">
                                  {isSelected ? (
                                    <CheckSquare className="w-4 h-4 text-yellow-500" />
                                  ) : (
                                    <Square className="w-4 h-4" />
                                  )}
                                </button>
                              )}
                              <div>
                                <p className="text-sm font-bold text-white">{reg.eventName || t('coach.payments.event_fallback')}</p>
                                <p className="text-xs text-zinc-400 mt-0.5">
                                  {reg.packageName ? `${reg.packageName} — $${packagePrice.toFixed(2)}` : `$${packagePrice.toFixed(2)}`}
                                  {fullyPaid ? t('coach.payments.paid_check') : canCheckout ? t('coach.payments.payment_required') : ' · ' + t('coach.payments.contact_organizer')}
                                </p>
                              </div>
                            </div>
                            <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${fullyPaid ? 'text-green-400 bg-green-500/10' : 'text-orange-400 bg-orange-500/10'}`}>
                              {reg.status || t('coach.payments.status_pending')}
                            </span>
                          </div>

                          {canCheckout && !isSelected && (
                            <button
                              onClick={async () => {
                                if (!token || !team?.id) return;
                                setCheckoutLoading(true);
                                setError('');
                                try {
                                  const data = await api.payments.checkoutTeamEntry(team.id, reg.id);
                                  if (data.url) window.location.href = data.url;
                                } catch (err: unknown) {
                                  setError(err instanceof Error ? err.message : t('coach.payments.err_checkout'));
                                } finally {
                                  setCheckoutLoading(false);
                                }
                              }}
                              disabled={checkoutLoading}
                              className="w-full py-2.5 bg-zinc-700 text-zinc-300 text-[10px] font-black uppercase tracking-widest rounded-lg hover:bg-zinc-600 disabled:opacity-60"
                            >
                              {checkoutLoading ? t('coach.payments.starting') : `${t('coach.payments.pay_team_entry')} ($${packagePrice.toFixed(2)})`}
                            </button>
                          )}
                        </div>
                      );
                    })}
                  </div>
                ) : (
                  <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl px-4 py-8 text-center">
                    <CreditCard className="w-8 h-8 text-zinc-600 mx-auto mb-2" />
                    <p className="text-sm text-zinc-500">{t('coach.payments.no_event_reg')}</p>
                    <p className="text-xs text-zinc-600 mt-1">{t('coach.payments.go_events')}</p>
                  </div>
                )}

                {/* Payment History */}
                {teamEntryPayments.length > 0 && (
                  <div className="bg-zinc-800/20 rounded-xl overflow-hidden border border-zinc-800">
                    <table className="w-full text-left">
                      <thead>
                        <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
                          <th className="px-4 py-3">{t('coach.payments.col_event')}</th>
                          <th className="px-4 py-3">{t('coach.payments.col_amount')}</th>
                          <th className="px-4 py-3">{t('coach.payments.col_status')}</th>
                          <th className="px-4 py-3">{t('coach.payments.col_date')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {teamEntryPayments.map((payment: Payment) => (
                          <tr key={payment.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30">
                            <td className="px-4 py-3 text-sm font-bold text-white">{payment.description || t('coach.payments.team_entry_fallback')}</td>
                            <td className="px-4 py-3 text-sm text-white">{formatCurrency(payment.amountCents || payment.amount_cents || 0)}</td>
                            <td className="px-4 py-3">
                              <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${
                                (payment.status || '').toUpperCase() === 'COMPLETED'
                                  ? 'text-green-400 bg-green-500/10'
                                  : 'text-orange-400 bg-orange-500/10'
                              }`}>
                                {payment.status || t('coach.payments.status_pending')}
                              </span>
                            </td>
                            <td className="px-4 py-3 text-sm text-zinc-400">{formatDate(payment.createdAt || payment.created_at)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            );
          })()}

          {subTab === 'history' && (
            <div className="space-y-4">
              <div className="flex items-center gap-2 bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl text-zinc-400 text-xs">
                <AlertCircle className="w-4 h-4 text-zinc-500 shrink-0" />
                {t('coach.payments.history_info')}
              </div>

              <div className="bg-zinc-800/20 rounded-xl overflow-hidden border border-zinc-800">
                <table className="w-full text-left">
                  <thead>
                    <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
                      <th className="px-4 py-3">{t('coach.payments.col_date')}</th>
                      <th className="px-4 py-3">{t('coach.payments.col_description')}</th>
                      <th className="px-4 py-3">{t('coach.payments.col_amount')}</th>
                      <th className="px-4 py-3">{t('coach.payments.col_status')}</th>
                      <th className="px-4 py-3 text-right">{t('coach.payments.col_receipt')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {sortedPayments.map((payment: Payment) => (
                      <tr key={payment.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30">
                        <td className="px-4 py-3 text-sm text-zinc-400">{formatDate(payment.createdAt || payment.created_at)}</td>
                        <td className="px-4 py-3 text-sm font-bold text-white">{payment.description || payment.paymentType || payment.payment_type}</td>
                        <td className="px-4 py-3 text-sm text-zinc-300">{formatCurrency(payment.amountCents || payment.amount_cents || 0)}</td>
                        <td className="px-4 py-3 text-[10px] uppercase font-bold text-zinc-400">{payment.status}</td>
                        <td className="px-4 py-3 text-right">
                          <button type="button" disabled className="text-zinc-600">
                            <Download className="w-4 h-4 ml-auto" />
                          </button>
                        </td>
                      </tr>
                    ))}
                    {sortedPayments.length === 0 && (
                      <tr>
                        <td colSpan={5} className="px-4 py-8 text-center text-sm text-zinc-500">{t('coach.payments.no_billing')}</td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {error && (
            <div className="flex items-center gap-2 bg-red-500/10 border border-red-500/20 px-4 py-3 rounded-xl text-sm text-red-400">
              <Receipt className="w-4 h-4 shrink-0" />
              {error}
            </div>
          )}
        </>
      )}

      {/* Bulk Payment Footer */}
      {hasSelections && (
        <div className="sticky bottom-0 bg-zinc-900/95 backdrop-blur-md border-t border-zinc-800 -mx-6 px-6 py-4 flex items-center justify-between gap-4">
          <div>
            <p className="text-sm text-white font-bold">
              {selectedCardPlayerIds.size > 0 && `${selectedCardPlayerIds.size} ${selectedCardPlayerIds.size > 1 ? t('coach.payments.cards_suffix') : t('coach.payments.card_suffix')}`}
              {selectedCardPlayerIds.size > 0 && selectedEventEntries.size > 0 && ' + '}
              {selectedEventEntries.size > 0 && `${selectedEventEntries.size} ${selectedEventEntries.size > 1 ? t('coach.payments.events_suffix') : t('coach.payments.event_suffix')}`}
            </p>
            <p className="text-[10px] text-zinc-500">{t('coach.payments.tax_note')}</p>
          </div>
          <button
            onClick={handleBulkCheckout}
            disabled={checkoutLoading || bulkTotal === 0}
            className="px-6 py-3 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 disabled:opacity-60 transition-all flex items-center gap-2"
          >
            <CreditCard className="w-4 h-4" />
            {checkoutLoading ? t('coach.payments.starting') : `${t('coach.payments.pay_all')} — ${formatCurrency(bulkTotal)}`}
          </button>
        </div>
      )}
    </div>

      {/* Payment Confirmation Modal */}
      {payModal && (
        <PaymentConfirmModal
          open={!!payModal}
          onClose={() => setPayModal(null)}
          onConfirm={async () => {
            if (payModal.type === 'player-card' && payModal.playerId) {
              await payForPlayer(payModal.playerId);
            }
            setPayModal(null);
          }}
          title={t('coach.payments.modal_title')}
          description={t('coach.payments.modal_desc')}
          priceCents={playerCardTier?.priceCents || playerCardTier?.price_cents || 0}
        />
      )}
    </>
  );
}

function SummaryCard({ label, value, accent = 'text-white' }: { label: string; value: string | number; accent?: string }) {
  return (
    <div className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-4">
      <p className={`text-2xl font-black ${accent}`}>{value}</p>
      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{label}</p>
    </div>
  );
}
