import type { Team, Player, TeamStaffMember } from '../../../types';
import React, { useEffect, useMemo, useState } from 'react';
import { AlertCircle, CreditCard, Download, Receipt, CheckSquare, Square } from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import PaymentConfirmModal from '../../shared/PaymentConfirmModal';

type PaymentTab = 'cards' | 'events' | 'history';

export default function PaymentsTab({ team }: { team: Team }) {
  const [subTab, setSubTab] = useState<PaymentTab>('cards');
  const [summary, setSummary] = useState<any>(null);
  const [tiers, setTiers] = useState<any[]>([]);
  const [registrations, setRegistrations] = useState<any[]>([]);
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
      fetch(`${API}/my/team/payment-summary`, {
        headers: { Authorization: `Bearer ${token}` },
      }).then((res) => (res.ok ? res.json() : Promise.reject(new Error('Failed to load payment summary')))),
      fetch(`${API}/payments/tiers`).then((res) => (res.ok ? res.json() : [])),
      fetch(`${API}/events/team/${team.id}/registrations`, {
        headers: { Authorization: `Bearer ${token}` },
      }).then((res) => (res.ok ? res.json() : [])),
    ])
      .then(([summaryData, tiersData, regsData]) => {
        if (cancelled) return;
        setSummary(summaryData);
        setTiers(Array.isArray(tiersData) ? tiersData : []);
        setRegistrations(Array.isArray(regsData) ? regsData : []);
      })
      .catch((err: any) => {
        if (cancelled) return;
        setError(err instanceof Error ? err.message : 'Failed to load payment data');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [team?.id, token]);

  const playerCardTier = useMemo(
    () => tiers.find((tier: any) => (tier.name || '').toUpperCase() === 'PLAYER_CARD'),
    [tiers]
  );

  const roster = team?.roster || [];
  const verifiedPlayerIds = new Set<number>((summary?.verifiedPlayerIds || []).map((id: any) => Number(id)));
  const unverifiedPlayers = roster.filter((player: any) => {
    const playerId = Number(player.id);
    return !verifiedPlayerIds.has(playerId) && !(player.isVerified === 1 || player.isVerified === 1 || player.isVerified === true || player.isVerified === true);
  });
  const sortedPayments = [...(summary?.payments || [])].sort((a: any, b: any) =>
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
      const res = await fetch(`${API}/payments/checkout/player-card-by-coach`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ playerId }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || 'Unable to start checkout');
      if (data.url) { window.location.href = data.url; return; }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to start checkout');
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
      const reg = registrations.find((r: any) => r.id === regId);
      if (reg) {
        const fee = reg.entryFee || 0;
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

      const res = await fetch(`${API}/payments/checkout/coach-bulk`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({
          playerCardPlayerIds: Array.from(selectedCardPlayerIds),
          eventEntries: eventEntries.length > 0 ? eventEntries : null,
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || 'Unable to start checkout');
      if (data.url) { window.location.href = data.url; return; }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to start checkout');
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
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Team Payments</h3>
      </div>

      <div className="flex gap-2 border-b border-zinc-800 pb-2">
        {[
          ['cards', 'Player Cards'],
          ['events', 'Team Entry'],
          ['history', 'Billing History'],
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
                <SummaryCard label="Roster" value={summary?.rosterCount ?? roster.length} />
                <SummaryCard label="Verified" value={summary?.verifiedRosterCount ?? verifiedPlayerIds.size} accent="text-green-400" />
                <SummaryCard label="Needs Card" value={summary?.unverifiedRosterCount ?? unverifiedPlayers.length} accent="text-red-400" />
              </div>

              <div className="flex items-center gap-2 bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl text-zinc-400 text-xs">
                <AlertCircle className="w-4 h-4 shrink-0 text-zinc-500" />
                Select players to cover their card fees. You can pay for multiple at once or individually.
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
                      <th className="px-4 py-3">Player</th>
                      <th className="px-4 py-3">Card Status</th>
                      <th className="px-4 py-3 text-right">Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {roster.map((player: any) => {
                      const playerId = Number(player.id);
                      const verified = verifiedPlayerIds.has(playerId)
                        || player.isVerified === 1
                        || player.isVerified === 1
                        || player.isVerified === true
                        || player.isVerified === true;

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
                            {player.name || [player.firstName, player.lastName].filter(Boolean).join(' ')}
                          </td>
                          <td className="px-4 py-3">
                            <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${
                              verified ? 'text-green-400 bg-green-500/10' : 'text-red-400 bg-red-500/10'
                            }`}>
                              {verified ? 'Verified' : 'Needs Player Card'}
                            </span>
                          </td>
                          <td className="px-4 py-3 text-right text-[10px] uppercase tracking-widest text-zinc-500">
                            {verified ? 'Covered' : (
                              <button
                                onClick={() => setPayModal({ type: 'player-card', playerId })}
                                disabled={checkoutLoading}
                                className="px-3 py-1 bg-zinc-700 text-zinc-300 font-black text-[10px] uppercase rounded-lg hover:bg-zinc-600 disabled:opacity-50 transition-all"
                              >
                                {checkoutLoading ? '...' : `Pay ${playerCardTier ? formatCurrency(playerCardTier.priceCents || playerCardTier.price_cents || 0) : ''}`}
                              </button>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                    {roster.length === 0 && (
                      <tr>
                        <td colSpan={4} className="px-4 py-8 text-center text-sm text-zinc-500">No players on roster</td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {subTab === 'events' && (() => {
            const teamEntryPayments = sortedPayments.filter(( p: Player) => (p.paymentType || p.payment_type) === 'TEAM_ENTRY');

            return (
              <div className="space-y-4">
                {/* Explainer */}
                <div className="flex items-center gap-2 bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl text-zinc-400 text-xs">
                  <AlertCircle className="w-4 h-4 shrink-0 text-zinc-500" />
                  Select events to pay for. You can pay individually or combine with player cards.
                </div>

                {/* Per-Registration Cards */}
                {registrations.length > 0 ? (
                  <div className="space-y-3">
                    {registrations.map((reg: any) => {
                      const purchased = reg.purchasedSlots || 0;
                      const paid = reg.paidSlots || 0;
                      const unpaid = purchased - paid;
                      const fullyPaid = unpaid <= 0;
                      const eventEntryFee = reg.entryFee || 0;
                      const isSelected = selectedEventEntries.has(reg.id);

                      return (
                        <div key={reg.id} className={`border rounded-2xl p-5 space-y-3 ${fullyPaid ? 'bg-green-500/5 border-green-500/20' : 'bg-zinc-800/30 border-zinc-800'}`}>
                          <div className="flex items-start justify-between gap-4">
                            <div className="flex items-start gap-3">
                              {!fullyPaid && (
                                <button onClick={() => toggleEventEntry(reg.id, unpaid)} className="mt-0.5 text-zinc-400 hover:text-white transition-colors">
                                  {isSelected ? (
                                    <CheckSquare className="w-4 h-4 text-yellow-500" />
                                  ) : (
                                    <Square className="w-4 h-4" />
                                  )}
                                </button>
                              )}
                              <div>
                                <p className="text-sm font-bold text-white">{reg.eventName || 'Event'}</p>
                                <p className="text-xs text-zinc-400 mt-0.5">
                                  {purchased} slot{purchased !== 1 ? 's' : ''} purchased · {paid} paid
                                  {fullyPaid ? ' · All paid ✓' : ` · ${unpaid} unpaid`}
                                </p>
                              </div>
                            </div>
                            <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${fullyPaid ? 'text-green-400 bg-green-500/10' : 'text-orange-400 bg-orange-500/10'}`}>
                              {reg.status || 'PENDING'}
                            </span>
                          </div>

                          {unpaid > 0 && !isSelected && (
                            <button
                              onClick={async () => {
                                if (!token || !team?.id) return;
                                setCheckoutLoading(true);
                                setError('');
                                try {
                                  const res = await fetch(`${API}/payments/checkout/team-entry`, {
                                    method: 'POST',
                                    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
                                    body: JSON.stringify({ teamId: team.id, eventRegistrationId: reg.id, slotsToPay: unpaid }),
                                  });
                                  const data = await res.json().catch(() => ({}));
                                  if (!res.ok) throw new Error(data.error || 'Unable to start checkout');
                                  if (data.url) window.location.href = data.url;
                                } catch (err: unknown) {
                                  setError(err instanceof Error ? err.message : 'Unable to start checkout');
                                } finally {
                                  setCheckoutLoading(false);
                                }
                              }}
                              disabled={checkoutLoading}
                              className="w-full py-2.5 bg-zinc-700 text-zinc-300 text-[10px] font-black uppercase tracking-widest rounded-lg hover:bg-zinc-600 disabled:opacity-60"
                            >
                              {checkoutLoading ? 'Starting...' : `Pay Individually ($${(unpaid * eventEntryFee).toFixed(2)})`}
                            </button>
                          )}
                        </div>
                      );
                    })}
                  </div>
                ) : (
                  <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl px-4 py-8 text-center">
                    <CreditCard className="w-8 h-8 text-zinc-600 mx-auto mb-2" />
                    <p className="text-sm text-zinc-500">No event registrations yet.</p>
                    <p className="text-xs text-zinc-600 mt-1">Go to the Events tab to register your team for an event.</p>
                  </div>
                )}

                {/* Payment History */}
                {teamEntryPayments.length > 0 && (
                  <div className="bg-zinc-800/20 rounded-xl overflow-hidden border border-zinc-800">
                    <table className="w-full text-left">
                      <thead>
                        <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
                          <th className="px-4 py-3">Event</th>
                          <th className="px-4 py-3">Amount</th>
                          <th className="px-4 py-3">Status</th>
                          <th className="px-4 py-3">Date</th>
                        </tr>
                      </thead>
                      <tbody>
                        {teamEntryPayments.map((payment: any) => (
                          <tr key={payment.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30">
                            <td className="px-4 py-3 text-sm font-bold text-white">{payment.description || 'Team Entry'}</td>
                            <td className="px-4 py-3 text-sm text-white">{formatCurrency(payment.amountCents || payment.amount_cents || 0)}</td>
                            <td className="px-4 py-3">
                              <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${
                                (payment.status || '').toUpperCase() === 'COMPLETED'
                                  ? 'text-green-400 bg-green-500/10'
                                  : 'text-orange-400 bg-orange-500/10'
                              }`}>
                                {payment.status || 'PENDING'}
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
                Completed and pending payments are read directly from the payments table for this team.
              </div>

              <div className="bg-zinc-800/20 rounded-xl overflow-hidden border border-zinc-800">
                <table className="w-full text-left">
                  <thead>
                    <tr className="bg-zinc-800/80 border-b border-zinc-800 text-[10px] text-zinc-400 uppercase tracking-widest">
                      <th className="px-4 py-3">Date</th>
                      <th className="px-4 py-3">Description</th>
                      <th className="px-4 py-3">Amount</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3 text-right">Receipt</th>
                    </tr>
                  </thead>
                  <tbody>
                    {sortedPayments.map((payment: any) => (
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
                        <td colSpan={5} className="px-4 py-8 text-center text-sm text-zinc-500">No team billing history yet.</td>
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
              {selectedCardPlayerIds.size > 0 && `${selectedCardPlayerIds.size} card${selectedCardPlayerIds.size > 1 ? 's' : ''}`}
              {selectedCardPlayerIds.size > 0 && selectedEventEntries.size > 0 && ' + '}
              {selectedEventEntries.size > 0 && `${selectedEventEntries.size} event${selectedEventEntries.size > 1 ? 's' : ''}`}
            </p>
            <p className="text-[10px] text-zinc-500">Tax calculated at checkout</p>
          </div>
          <button
            onClick={handleBulkCheckout}
            disabled={checkoutLoading || bulkTotal === 0}
            className="px-6 py-3 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 disabled:opacity-60 transition-all flex items-center gap-2"
          >
            <CreditCard className="w-4 h-4" />
            {checkoutLoading ? 'Starting...' : `Pay All — ${formatCurrency(bulkTotal)}`}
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
          title="Player Card Payment"
          description="Covering player card fee for a roster player"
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
