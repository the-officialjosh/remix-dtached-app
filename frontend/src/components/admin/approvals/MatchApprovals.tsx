import React, { useState, useEffect } from 'react';
import { Heart, CheckCircle, XCircle, RefreshCw, Users, ArrowRightLeft, UserCheck, AlertTriangle, Sparkles } from 'lucide-react';
import { cn } from '../../../lib/utils';
import { api } from '../../../lib/api';
import { useToast } from '../../../hooks/useToast';
import { useLanguage } from '../../../lib/LanguageContext';

interface MatchItem {
  id: number;
  direction?: string;
  status?: string;
  createdAt?: string;
  playerId?: number;
  playerName?: string;
  playerPosition?: string;
  teamId?: number;
  teamName?: string;
}

export default function MatchApprovals() {
  const { t } = useLanguage();
  const [matches, setMatches] = useState<MatchItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState<number | null>(null);
  const [confirmAction, setConfirmAction] = useState<{ id: number; action: 'approve' | 'reject' } | null>(null);
  const { showToast, ToastOverlay } = useToast();

  const load = () => {
    setLoading(true);
    api.admin.getMatches()
      .then((data: MatchItem[]) => { setMatches(data); setLoading(false); })
      .catch((err) => { console.warn('Failed to load matches:', err.message); setMatches([]); setLoading(false); });
  };

  useEffect(() => { load(); }, []);

  const handleAction = async (id: number, action: 'approve' | 'reject') => {
    setActionLoading(id);
    setConfirmAction(null);
    try {
      await (action === 'approve' ? api.admin.approveMatch(id) : api.admin.rejectMatch(id));
      showToast(action === 'approve' ? t('admin.approvals.toast_player_assigned') : t('admin.approvals.toast_match_rejected'));
      setMatches(matches.filter(m => m.id !== id));
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : `${t('admin.approvals.' + (action === 'approve' ? 'approve' : 'reject'))}`, 'error');
    }
    setActionLoading(null);
  };

  const pendingCount = matches.length;
  const uniqueTeams = new Set(matches.map(m => m.teamId)).size;
  const uniquePlayers = new Set(matches.map(m => m.playerId)).size;

  if (loading) {
    return (
      <div className="flex justify-center py-12">
        <div className="w-8 h-8 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* Confirm Dialog Overlay */}
      {confirmAction && (
        <div className="fixed inset-0 bg-black/70 z-40 flex items-center justify-center p-4">
          <div className="bg-zinc-900 border border-zinc-700 rounded-2xl p-6 max-w-md w-full space-y-4 shadow-2xl">
            <div className="flex items-center gap-3">
              {confirmAction.action === 'approve' ? (
                <div className="w-10 h-10 bg-green-500/10 rounded-xl flex items-center justify-center">
                  <UserCheck className="w-5 h-5 text-green-400" />
                </div>
              ) : (
                <div className="w-10 h-10 bg-red-500/10 rounded-xl flex items-center justify-center">
                  <XCircle className="w-5 h-5 text-red-400" />
                </div>
              )}
              <div>
                <h4 className="text-white font-bold text-sm">{confirmAction.action === 'approve' ? t('admin.approvals.approve_match') : t('admin.approvals.reject_match')}</h4>
                <p className="text-[10px] text-zinc-500">
                  {confirmAction.action === 'approve'
                    ? t('admin.approvals.approve_desc')
                    : t('admin.approvals.reject_desc')}
                </p>
              </div>
            </div>
            {(() => {
              const m = matches.find(x => x.id === confirmAction.id);
              return m ? (
                <div className="bg-zinc-800/50 rounded-xl p-3 text-xs text-zinc-300">
                  <span className="text-white font-bold">{m.playerName || t('admin.roster_log.unknown_player')}</span>
                  <span className="text-zinc-500 mx-1.5">→</span>
                  <span className="text-yellow-500 font-bold">{m.teamName || t('admin.roster_log.unknown_team')}</span>
                </div>
              ) : null;
            })()}
            <div className="flex gap-3">
              <button
                onClick={() => setConfirmAction(null)}
                className="flex-1 px-4 py-2.5 bg-zinc-800 text-zinc-300 text-xs font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all"
              >
                {t('common.cancel')}
              </button>
              <button
                onClick={() => handleAction(confirmAction.id, confirmAction.action)}
                disabled={actionLoading === confirmAction.id}
                className={cn(
                  "flex-1 px-4 py-2.5 text-xs font-bold uppercase rounded-xl transition-all disabled:opacity-50",
                  confirmAction.action === 'approve'
                    ? 'bg-green-500 text-black hover:bg-green-400'
                    : 'bg-red-500 text-white hover:bg-red-400'
                )}
              >
                {actionLoading === confirmAction.id ? t('admin.approvals.processing') : confirmAction.action === 'approve' ? t('admin.approvals.yes_approve') : t('admin.approvals.yes_reject')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 bg-pink-500/10 border border-pink-500/20 rounded-xl flex items-center justify-center">
            <Heart className="w-5 h-5 text-pink-400" />
          </div>
          <div>
            <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">{t('admin.approvals.match_approvals')}</h3>
            <p className="text-[10px] text-zinc-500 mt-0.5">{t('admin.approvals.match_subtitle')}</p>
          </div>
        </div>
        <button onClick={load} className="p-2 text-zinc-500 hover:text-white bg-zinc-800 rounded-xl hover:bg-zinc-700 transition-all">
          <RefreshCw className="w-4 h-4" />
        </button>
      </div>

      {/* Summary Stats */}
      <div className="grid grid-cols-3 gap-3">
        <div className="bg-zinc-800/50 border border-zinc-700 rounded-xl p-4 text-center">
          <p className="text-2xl font-black text-yellow-500">{pendingCount}</p>
          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{t('admin.approvals.pending')}</p>
        </div>
        <div className="bg-zinc-800/50 border border-zinc-700 rounded-xl p-4 text-center">
          <p className="text-2xl font-black text-blue-400">{uniquePlayers}</p>
          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{t('admin.approvals.players')}</p>
        </div>
        <div className="bg-zinc-800/50 border border-zinc-700 rounded-xl p-4 text-center">
          <p className="text-2xl font-black text-green-400">{uniqueTeams}</p>
          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{t('admin.approvals.teams')}</p>
        </div>
      </div>

      {/* Match Cards */}
      {matches.length > 0 ? (
        <div className="space-y-3">
          {matches.map((match: MatchItem) => {
            const playerName = match.playerName || t('admin.roster_log.unknown_player');
            const teamName = match.teamName || t('admin.roster_log.unknown_team');
            const position = match.playerPosition;
            const initials = playerName.split(' ').map(n => n[0]).join('').slice(0, 2) || '?';
            const createdAt = match.createdAt ? new Date(match.createdAt).toLocaleDateString('en-CA', { month: 'short', day: 'numeric', year: 'numeric' }) : '';

            return (
              <div key={match.id} className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-5 hover:border-zinc-600 transition-all">
                <div className="flex items-start justify-between gap-4">
                  {/* Left: Match info */}
                  <div className="flex items-center gap-4 flex-1 min-w-0">
                    {/* Player Initials */}
                    <div className="w-12 h-12 rounded-xl bg-zinc-700 flex items-center justify-center overflow-hidden shrink-0 border border-zinc-600">
                      <span className="text-sm font-black text-zinc-500">
                        {initials}
                      </span>
                    </div>
                    <div className="min-w-0">
                      <div className="flex items-center gap-2 flex-wrap">
                        <p className="text-white font-bold text-sm truncate">{playerName}</p>
                        <ArrowRightLeft className="w-3.5 h-3.5 text-pink-400 shrink-0" />
                        <p className="text-yellow-500 font-bold text-sm truncate">{teamName}</p>
                      </div>
                      <div className="flex items-center gap-2 mt-1.5 flex-wrap">
                        {position && (
                          <span className="px-2 py-0.5 bg-yellow-500/10 text-yellow-500 rounded-lg text-[9px] font-black uppercase tracking-wider">
                            {position}
                          </span>
                        )}
                        <span className="px-2 py-0.5 bg-pink-500/10 text-pink-400 rounded-lg text-[9px] font-bold uppercase tracking-wider">
                          {t('admin.approvals.mutual_interest')}
                        </span>
                        {createdAt && (
                          <span className="text-[9px] text-zinc-600">{createdAt}</span>
                        )}
                      </div>
                    </div>
                  </div>

                  {/* Right: Actions */}
                  <div className="flex gap-2 shrink-0">
                    <button
                      onClick={() => setConfirmAction({ id: match.id, action: 'approve' })}
                      disabled={actionLoading === match.id}
                      className="flex items-center gap-1.5 px-4 py-2 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded-xl hover:bg-green-500/20 border border-green-500/20 transition-all disabled:opacity-50"
                    >
                      <CheckCircle className="w-3.5 h-3.5" /> {t('admin.approvals.approve')}
                    </button>
                    <button
                      onClick={() => setConfirmAction({ id: match.id, action: 'reject' })}
                      disabled={actionLoading === match.id}
                      className="flex items-center gap-1.5 px-4 py-2 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-xl hover:bg-red-500/20 border border-red-500/20 transition-all disabled:opacity-50"
                    >
                      <XCircle className="w-3.5 h-3.5" /> {t('admin.approvals.reject')}
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      ) : (
        <div className="p-16 text-center border border-zinc-800 border-dashed rounded-3xl bg-zinc-900/30">
          <div className="w-16 h-16 bg-zinc-800/50 rounded-2xl flex items-center justify-center mx-auto mb-4">
            <Sparkles className="w-8 h-8 text-zinc-700" />
          </div>
          <h4 className="text-white font-bold text-sm mb-1">{t('admin.approvals.all_clear')}</h4>
          <p className="text-zinc-500 text-xs max-w-sm mx-auto">
            {t('admin.approvals.no_matches_desc')}
          </p>
        </div>
      )}
    </div>
  );
}
