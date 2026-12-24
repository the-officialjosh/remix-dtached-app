import React, { useState, useEffect } from 'react';
import { CheckCircle, XCircle, Clock, UserPlus, Shield, Users } from 'lucide-react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import type { PendingMembership } from '../../../lib/api/player';
import { ErrorBanner } from '../../shared/ErrorBanner';

interface MembershipApprovalsProps {
  teamId: number;
  onUpdate: () => void;
}

/**
 * Displays pending player & coach membership requests for a team.
 * Head coaches can approve or reject from here.
 */
export default function MembershipApprovals({ teamId, onUpdate }: MembershipApprovalsProps) {
  const { t } = useLanguage();
  const [pending, setPending] = useState<PendingMembership[]>([]);
  const [loading, setLoading] = useState(true);
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');
    api.membership.pending(teamId)
      .then(items => { if (!cancelled) setPending(items); })
      .catch(() => { if (!cancelled) setError('coach.approvals.error'); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [teamId]);

  const handleAction = async (item: PendingMembership, action: 'approve' | 'reject') => {
    setProcessing(true);
    setError('');
    try {
      if (item.type === 'player') {
        action === 'approve' ? await api.membership.approvePlayer(item.id) : await api.membership.rejectPlayer(item.id);
      } else {
        action === 'approve' ? await api.membership.approveCoach(item.id) : await api.membership.rejectCoach(item.id);
      }
      setPending((prev) => prev.filter((p) => !(p.id === item.id && p.type === item.type)));
      onUpdate();
    } catch {
      setError('coach.approvals.save_error');
    } finally {
      setProcessing(false);
    }
  };

  if (loading) {
    return (
      <div className="space-y-3">
        <div className="h-16 bg-zinc-800 rounded-xl animate-pulse" />
        <div className="h-16 bg-zinc-800 rounded-xl animate-pulse" />
      </div>
    );
  }

  if (error === 'coach.approvals.error') return <ErrorBanner message={t(error)} />;

  if (pending.length === 0) {
    return (
      <div className="p-6 rounded-2xl border border-dashed border-zinc-800 text-center">
        <CheckCircle className="w-8 h-8 text-green-500/40 mx-auto mb-2" />
        <p className="text-sm text-zinc-500">{t('coach.approvals.empty')}</p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center gap-2 mb-2">
        <UserPlus className="w-4 h-4 text-amber-400" />
        <p className="text-xs font-bold text-amber-400 uppercase tracking-widest">
          {t('coach.approvals')} ({pending.length})
        </p>
      </div>

      {error && <ErrorBanner message={t(error)} />}
      {pending.map((item) => (
        <div
          key={`${item.type}-${item.id}`}
          className="flex items-center gap-4 p-4 bg-zinc-800/30 border border-zinc-800 rounded-xl"
        >
          <div className={`w-10 h-10 rounded-xl flex items-center justify-center ${
            item.type === 'player' ? 'bg-yellow-500/10' : 'bg-blue-500/10'
          }`}>
            {item.type === 'player' ? (
              <Users className="w-5 h-5 text-yellow-500" />
            ) : (
              <Shield className="w-5 h-5 text-blue-400" />
            )}
          </div>

          <div className="flex-1 min-w-0">
            <p className="text-sm font-bold text-white truncate">{item.firstName} {item.lastName}</p>
            <div className="flex items-center gap-2 mt-0.5">
              <span className={`text-[9px] font-bold uppercase tracking-widest px-1.5 py-0.5 rounded ${
                item.type === 'player' ? 'bg-yellow-500/10 text-yellow-500' : 'bg-blue-500/10 text-blue-400'
              }`}>
                {item.type === 'player' ? t('invite.player') : t('invite.coach')}
              </span>
              <Clock className="w-3 h-3 text-zinc-500" />
              <span className="text-[10px] text-zinc-500">{t('common.pending')}</span>
            </div>
          </div>

          <div className="flex gap-2 shrink-0">
            <button
              onClick={() => handleAction(item, 'approve')}
              disabled={processing}
              className="w-9 h-9 flex items-center justify-center rounded-lg bg-green-500/10 border border-green-500/20 text-green-400 hover:bg-green-500/20 transition-all disabled:opacity-50"
              title={t('common.approve')}
            >
              <CheckCircle className="w-4 h-4" />
            </button>
            <button
              onClick={() => handleAction(item, 'reject')}
              disabled={processing}
              className="w-9 h-9 flex items-center justify-center rounded-lg bg-red-500/10 border border-red-500/20 text-red-400 hover:bg-red-500/20 transition-all disabled:opacity-50"
              title={t('common.reject')}
            >
              <XCircle className="w-4 h-4" />
            </button>
          </div>
        </div>
      ))}
    </div>
  );
}
