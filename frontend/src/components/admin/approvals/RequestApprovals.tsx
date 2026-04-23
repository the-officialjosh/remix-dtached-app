import React, { useState, useEffect, useMemo, useCallback } from 'react';
import { CheckCircle, XCircle, UserPlus, ArrowRight, ArrowRightLeft, RefreshCw } from 'lucide-react';
import { cn } from '../../../lib/utils';
import { api } from '../../../lib/api';
import { useToast } from '../../../hooks/useToast';
import { useLanguage } from '../../../lib/LanguageContext';

interface RequestItem {
  id: number;
  direction?: string;
  status?: string;
  requestType?: string;
  createdAt?: string;
  playerId?: number;
  playerName?: string;
  playerPosition?: string;
  teamId?: number;
  teamName?: string;
  fromTeamId?: number;
  fromTeamName?: string;
}

type FilterType = 'ALL' | 'JOIN' | 'TRANSFER';

export default function RequestApprovals() {
  const { t } = useLanguage();
  const [requests, setRequests] = useState<RequestItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState<FilterType>('ALL');
  const [actionLoading, setActionLoading] = useState<number | null>(null);
  const { showToast, ToastOverlay } = useToast();

  const load = () => {
    setLoading(true);
    api.admin.getRequests()
      .then((data: RequestItem[]) => { setRequests(data); setLoading(false); })
      .catch((err) => { console.warn('Failed to load requests:', err.message); setRequests([]); setLoading(false); });
  };

  useEffect(() => { load(); }, []);

  const handleAction = useCallback(async (id: number, action: 'approve' | 'reject') => {
    setActionLoading(id);
    try {
      await (action === 'approve' ? api.admin.approveRequest(id) : api.admin.rejectRequest(id));
      showToast(action === 'approve' ? t('admin.approvals.toast_request_approved') : t('admin.approvals.toast_request_rejected'));
      setRequests(prev => prev.filter(r => r.id !== id));
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : (action === 'approve' ? t('admin.approvals.toast_request_failed_approve') : t('admin.approvals.toast_request_failed_reject')), 'error');
    }
    setActionLoading(null);
  }, [showToast, t]);

  const filtered = useMemo(() => requests.filter(r => {
    if (filter === 'ALL') return true;
    const type = r.requestType || '';
    if (filter === 'TRANSFER') return type === 'TRANSFER';
    return type !== 'TRANSFER';
  }), [requests, filter]);

  const joinCount = useMemo(() => requests.filter(r => r.requestType !== 'TRANSFER').length, [requests]);
  const transferCount = useMemo(() => requests.filter(r => r.requestType === 'TRANSFER').length, [requests]);

  if (loading) return <div className="flex justify-center py-8"><div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" /></div>;

  return (
    <div className="space-y-6">
      {ToastOverlay}

      <div className="flex items-center justify-between flex-wrap gap-3">
        <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">{t('admin.approvals.requests_transfers')}</h3>
        <div className="flex items-center gap-2">
          <div className="flex gap-1 bg-zinc-800 p-1 rounded-xl">
            {([
              { key: 'ALL' as FilterType, label: `${t('admin.approvals.filter_all')} (${requests.length})` },
              { key: 'JOIN' as FilterType, label: `${t('admin.approvals.filter_joins')} (${joinCount})` },
              { key: 'TRANSFER' as FilterType, label: `${t('admin.approvals.filter_transfers')} (${transferCount})` },
            ]).map(f => (
              <button
                key={f.key}
                onClick={() => setFilter(f.key)}
                className={cn(
                  "px-3 py-1 text-[9px] font-bold uppercase rounded-lg transition-all",
                  filter === f.key ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white'
                )}
              >
                {f.label}
              </button>
            ))}
          </div>
          <button onClick={load} className="text-zinc-500 hover:text-white p-1"><RefreshCw className="w-4 h-4" /></button>
        </div>
      </div>

      {filtered.length > 0 ? (
        <div className="space-y-3">
          {filtered.map((req: RequestItem) => {
            const isTransfer = req.requestType === 'TRANSFER';
            return (
              <div key={req.id} className="flex items-center justify-between bg-zinc-800/50 p-5 rounded-2xl border border-zinc-700">
                <div className="flex items-center gap-4">
                  <div className={cn("w-10 h-10 rounded-xl flex items-center justify-center",
                    isTransfer ? 'bg-purple-500/10' : 'bg-blue-500/10'
                  )}>
                    {isTransfer ? (
                      <ArrowRightLeft className="w-5 h-5 text-purple-400" />
                    ) : (
                      <UserPlus className="w-5 h-5 text-blue-400" />
                    )}
                  </div>
                  <div>
                    <p className="text-white font-bold">
                      {req.playerName || t('admin.roster_log.unknown_player')}
                    </p>
                    <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">
                      {isTransfer ? (
                        <>{req.fromTeamName || t('admin.approvals.unknown')} → {req.teamName || t('admin.approvals.unknown')}</>
                      ) : (
                        <>{t('admin.approvals.wants_to_join')} {req.teamName || t('admin.approvals.unknown')}</>
                      )}
                    </p>
                    <p className="text-[9px] text-zinc-600 mt-0.5">
                      {isTransfer ? t('admin.approvals.type_transfer') : t('admin.approvals.type_join')} • {req.direction || ''} • {req.createdAt ? new Date(req.createdAt).toLocaleDateString() : ''}
                    </p>
                  </div>
                </div>
                <div className="flex gap-2">
                  <button
                    onClick={() => handleAction(req.id, 'approve')}
                    disabled={actionLoading === req.id}
                    className="flex items-center gap-1 px-4 py-2 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded-lg hover:bg-green-500/20 transition-all disabled:opacity-50"
                  >
                    <CheckCircle className="w-3 h-3" /> {t('admin.approvals.approve')}
                  </button>
                  <button
                    onClick={() => handleAction(req.id, 'reject')}
                    disabled={actionLoading === req.id}
                    className="flex items-center gap-1 px-4 py-2 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-lg hover:bg-red-500/20 transition-all disabled:opacity-50"
                  >
                    <XCircle className="w-3 h-3" /> {t('admin.approvals.reject')}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      ) : (
        <div className="p-12 text-center border border-zinc-800 border-dashed rounded-2xl">
          <UserPlus className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-zinc-500 font-medium italic">
            {filter === 'ALL' ? t('admin.approvals.no_pending_requests') : t('admin.approvals.no_pending_filtered').replace('{type}', filter.toLowerCase())}
          </p>
        </div>
      )}
    </div>
  );
}
