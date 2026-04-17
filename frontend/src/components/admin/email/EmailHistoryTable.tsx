import React from 'react';
import { motion } from 'motion/react';
import { ChevronLeft, ChevronRight, Loader2, Inbox } from 'lucide-react';
import { timeAgo } from '../../../lib/timeAgo';
import { useListContainerVariants, useListRowVariants } from '../../../lib/motionPresets';

export interface HistoryRecord {
  id: number;
  emailType: string;
  recipientEmail: string;
  recipientName: string;
  subject: string;
  status: string;
  createdAt: string;
}

interface EmailHistoryTableProps {
  t: (key: string) => string;
  data: HistoryRecord[];
  loading: boolean;
  page: number;
  totalPages: number;
  onPageChange: (p: number) => void;
}

// Animation variants are pulled from shared, reduced-motion-aware hooks
// inside the component; see `lib/motionPresets.ts`.

// Email type badge colors
const TYPE_COLORS: Record<string, string> = {
  'incomplete-profiles': 'text-blue-400 bg-blue-500/10 border-blue-500/20',
  'coaches-no-players': 'text-emerald-400 bg-emerald-500/10 border-emerald-500/20',
  'free-agent-reminder': 'text-orange-400 bg-orange-500/10 border-orange-500/20',
  'custom': 'text-yellow-500 bg-yellow-500/10 border-yellow-500/20',
  'event-deadline': 'text-red-400 bg-red-500/10 border-red-500/20',
  'payment-reminder': 'text-amber-400 bg-amber-500/10 border-amber-500/20',
};

export function EmailHistoryTable({ t, data, loading, page, totalPages, onPageChange }: EmailHistoryTableProps) {
  const containerVariants = useListContainerVariants(0.06);
  const rowVariants = useListRowVariants();
  if (loading) {
    return (
      <div className="flex items-center justify-center py-16">
        <Loader2 className="w-6 h-6 text-yellow-500/60 animate-spin" />
      </div>
    );
  }

  if (data.length === 0) {
    return (
      <div className="p-12 text-center bg-zinc-900/30 backdrop-blur-sm rounded-2xl border border-zinc-800/50 border-dashed">
        <div className="p-3 bg-zinc-800/30 rounded-xl w-fit mx-auto mb-3">
          <Inbox className="w-8 h-8 text-zinc-700" />
        </div>
        <p className="text-zinc-500 font-medium text-sm">{t('admin.email.no_history')}</p>
        <p className="text-zinc-600 text-xs mt-1">{t('admin.email.no_history_desc')}</p>
      </div>
    );
  }

  return (
    <motion.div
      className="space-y-4"
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.4 }}
    >
      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead>
              <tr className="border-b border-zinc-800/60">
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.type')}
                </th>
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.recipient')}
                </th>
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.subject')}
                </th>
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.status')}
                </th>
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.date')}
                </th>
              </tr>
            </thead>
            <motion.tbody variants={containerVariants} initial="hidden" animate="show">
              {data.map((record, i) => {
                const typeColor = TYPE_COLORS[record.emailType] || 'text-zinc-400 bg-zinc-800/40 border-zinc-700/40';
                const isSent = record.status === 'SENT' || record.status === 'sent';

                return (
                  <motion.tr
                    key={record.id}
                    variants={rowVariants}
                    className={`border-b border-zinc-800/30 hover:bg-zinc-800/20 transition-colors ${
                      i % 2 === 1 ? 'bg-zinc-900/20' : ''
                    }`}
                  >
                    {/* Type badge */}
                    <td className="py-3 px-4">
                      <span className={`px-2 py-0.5 rounded-md text-[9px] font-black uppercase border ${typeColor}`}>
                        {(record.emailType || '').replace(/-/g, ' ')}
                      </span>
                    </td>
                    {/* Recipient */}
                    <td className="py-3 px-4">
                      <div className="min-w-0">
                        <span className="text-sm font-medium text-white block truncate max-w-[160px]">
                          {record.recipientName || '\u2014'}
                        </span>
                        <span className="text-[11px] text-zinc-600 block truncate max-w-[160px]">
                          {record.recipientEmail}
                        </span>
                      </div>
                    </td>
                    {/* Subject */}
                    <td className="py-3 px-4 text-xs text-zinc-400 max-w-[200px] truncate">
                      {record.subject || '\u2014'}
                    </td>
                    {/* Status */}
                    <td className="py-3 px-4">
                      <span className={`text-[10px] font-bold uppercase flex items-center gap-1.5 ${
                        isSent ? 'text-emerald-400' : 'text-red-400'
                      }`}>
                        <span className={`w-1.5 h-1.5 rounded-full ${
                          isSent ? 'bg-emerald-400' : 'bg-red-400'
                        }`} />
                        {isSent ? t('admin.email.sent') : t('admin.email.failed')}
                      </span>
                    </td>
                    {/* Date */}
                    <td className="py-3 px-4 text-[11px] text-zinc-500 whitespace-nowrap">
                      {timeAgo(record.createdAt)}
                    </td>
                  </motion.tr>
                );
              })}
            </motion.tbody>
          </table>
        </div>
      </div>

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-center gap-4">
          <button
            onClick={() => onPageChange(Math.max(0, page - 1))}
            disabled={page === 0}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-zinc-400 hover:text-white hover:bg-zinc-800/60 rounded-lg transition-all disabled:opacity-30 disabled:hover:text-zinc-400 disabled:hover:bg-transparent"
          >
            <ChevronLeft className="w-3.5 h-3.5" />
            {t('admin.email.previous')}
          </button>
          <span className="text-xs text-zinc-500 tabular-nums">
            {t('admin.email.page_info')
              .replace('{current}', String(page + 1))
              .replace('{total}', String(totalPages))}
          </span>
          <button
            onClick={() => onPageChange(Math.min(totalPages - 1, page + 1))}
            disabled={page >= totalPages - 1}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-zinc-400 hover:text-white hover:bg-zinc-800/60 rounded-lg transition-all disabled:opacity-30 disabled:hover:text-zinc-400 disabled:hover:bg-transparent"
          >
            {t('admin.email.next')}
            <ChevronRight className="w-3.5 h-3.5" />
          </button>
        </div>
      )}
    </motion.div>
  );
}
