import type { Player } from '../../types';
import React, { useState, useEffect } from 'react';
import { DollarSign, TrendingUp, CreditCard, Users, Filter, Calendar, Download, AlertTriangle } from 'lucide-react';
import { motion } from 'motion/react';
import { api } from '../../lib/apiService';
import { useLanguage } from '../../lib/LanguageContext';

interface RevenueSummary {
  totalRevenueCents?: number;
  totalPayments?: number;
  playerCardCount?: number;
  teamEntryCount?: number;
}

interface PaymentRecord {
  id: number;
  paymentType?: string;
  amountCents?: number;
  status?: string;
  description?: string;
  createdAt?: string;
}

const containerVariants = {
  hidden: {},
  show: { transition: { staggerChildren: 0.08 } },
};

const cardVariants = {
  hidden: { opacity: 0, y: 16 },
  show: { opacity: 1, y: 0, transition: { duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] } },
};

const rowVariants = {
  hidden: { opacity: 0, x: -8 },
  show: { opacity: 1, x: 0, transition: { duration: 0.3 } },
};

export default function RevenuePanel() {
  const { t } = useLanguage();
  const [summary, setSummary] = useState<RevenueSummary | null>(null);
  const [payments, setPayments] = useState<PaymentRecord[]>([]);
  const [unpaidPlayers, setUnpaidPlayers] = useState<Player[]>([]);
  const [typeFilter, setTypeFilter] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      api.admin.getRevenue().catch((err) => { console.warn('Failed to load revenue:', err.message); return null; }),
      api.admin.getAllPayments().catch((err) => { console.warn('Failed to load payments:', err.message); return []; }),
      api.admin.getPlayers().catch((err) => { console.warn('Failed to load players:', err.message); return []; }),
    ]).then(([rev, pays, allPlayers]: [RevenueSummary | null, PaymentRecord[], Player[]]) => {
      setSummary(rev);
      setPayments(pays);
      setUnpaidPlayers((allPlayers || []).filter((p: Player) => !p.isVerified));
      setLoading(false);
    }).catch((err) => { console.warn('Failed to load revenue data:', err.message); setLoading(false); });
  }, []);

  const filtered = typeFilter
    ? payments.filter(p => p.paymentType === typeFilter)
    : payments;

  const formatCurrency = (cents: number) =>
    `$${(cents / 100).toFixed(2)}`;

  if (loading) {
    return (
      <div className="flex justify-center py-12">
        <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  return (
    <div className="space-y-8">
      {/* Premium Page Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-4">
          <div className="p-2.5 bg-green-500/10 border border-green-500/20 rounded-xl">
            <DollarSign className="w-5 h-5 text-green-400" />
          </div>
          <div>
            <h2 className="text-lg font-bold text-white tracking-tight">Revenue & Payments</h2>
            <p className="text-xs text-zinc-500 mt-0.5">Financial overview, payment history, and outstanding balances</p>
          </div>
        </div>
        <motion.button
          whileHover={{ scale: 1.02 }}
          whileTap={{ scale: 0.98 }}
          onClick={() => api.admin.exportPayments()}
          className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 rounded-xl transition-all duration-200"
        >
          <Download className="w-3.5 h-3.5" />
          Export CSV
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
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">Total Revenue</p>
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
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">Completed</p>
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
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">Player Cards</p>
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
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em] mt-1">Team Entries</p>
          </motion.div>
        </motion.div>
      )}

      {/* Unpaid Player Cards */}
      <motion.div
        className="space-y-3"
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.35, duration: 0.4 }}
      >
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <AlertTriangle className="w-4 h-4 text-amber-400" />
            <h3 className="text-sm font-bold text-white uppercase tracking-wide">
              Unpaid Player Cards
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
                  <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Player</th>
                  <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Position</th>
                  <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Team</th>
                  <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Status</th>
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
                    <td className="py-3 px-4 text-xs text-zinc-400">{p.teamName || 'No Team'}</td>
                    <td className="py-3 px-4">
                      <span className="text-[10px] font-bold uppercase text-amber-400 bg-amber-500/10 border border-amber-500/20 px-2 py-0.5 rounded-md">Unpaid</span>
                    </td>
                  </motion.tr>
                ))}
              </motion.tbody>
            </table>
          </div>
        ) : (
          <div className="bg-green-500/5 border border-green-500/20 rounded-xl px-4 py-3 text-sm text-green-400 font-medium flex items-center gap-2">
            <div className="w-1.5 h-1.5 bg-green-400 rounded-full" />
            All players have paid their Player Card fee.
          </div>
        )}
      </motion.div>

      {/* Payment History */}
      <motion.div
        className="space-y-4"
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.45, duration: 0.4 }}
      >
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold text-white uppercase tracking-wide">Payment History</h3>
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
                    <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">ID</th>
                    <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Type</th>
                    <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Amount</th>
                    <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Status</th>
                    <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Description</th>
                    <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">Date</th>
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
            <p className="text-zinc-500 font-medium text-sm">No payments recorded yet.</p>
            <p className="text-zinc-600 text-xs mt-1">Payments will appear here once transactions are processed.</p>
          </div>
        )}
      </motion.div>
    </div>
  );
}
