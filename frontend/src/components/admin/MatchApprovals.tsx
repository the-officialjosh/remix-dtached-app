import React, { useState, useEffect } from 'react';
import { Heart, CheckCircle, XCircle, RefreshCw, Users, ArrowRightLeft, UserCheck, AlertTriangle, Sparkles } from 'lucide-react';
import { cn } from '../../lib/utils';
import { API_URL as API } from '../../lib/api';

export default function MatchApprovals() {
  const token = localStorage.getItem('dtached_token');
  const [matches, setMatches] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState<number | null>(null);
  const [confirmAction, setConfirmAction] = useState<{ id: number; action: 'approve' | 'reject' } | null>(null);
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'error' } | null>(null);

  const showToast = (message: string, type: 'success' | 'error' = 'success') => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 3000);
  };

  const load = () => {
    setLoading(true);
    fetch(`${API}/admin/matches`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : [])
      .then(data => { setMatches(data); setLoading(false); })
      .catch(() => { setMatches([]); setLoading(false); });
  };

  useEffect(() => { load(); }, []);

  const handleAction = async (id: number, action: 'approve' | 'reject') => {
    setActionLoading(id);
    setConfirmAction(null);
    try {
      const res = await fetch(`${API}/admin/matches/${id}/${action}`, {
        method: 'PUT',
        headers: { Authorization: `Bearer ${token}` },
      });
      if (!res.ok) throw new Error(`Failed to ${action} match`);
      showToast(action === 'approve' ? 'Player assigned to team!' : 'Match rejected');
      setMatches(matches.filter(m => m.id !== id));
    } catch (e: any) {
      showToast(e.message || `Failed to ${action} match`, 'error');
    }
    setActionLoading(null);
  };

  const pendingCount = matches.length;
  const uniqueTeams = new Set(matches.map(m => m.team?.id)).size;
  const uniquePlayers = new Set(matches.map(m => m.player?.id)).size;

  if (loading) {
    return (
      <div className="flex justify-center py-12">
        <div className="w-8 h-8 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {toast && (
        <div className={cn(
          "fixed top-6 right-6 z-50 px-5 py-3 rounded-xl text-sm font-bold shadow-2xl animate-pulse",
          toast.type === 'success' ? 'bg-green-500 text-black' : 'bg-red-500 text-white'
        )}>
          {toast.message}
        </div>
      )}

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
                <h4 className="text-white font-bold text-sm">{confirmAction.action === 'approve' ? 'Approve Match' : 'Reject Match'}</h4>
                <p className="text-[10px] text-zinc-500">
                  {confirmAction.action === 'approve'
                    ? 'The player will be assigned to this team immediately.'
                    : 'This match will be dismissed.'}
                </p>
              </div>
            </div>
            {(() => {
              const m = matches.find(x => x.id === confirmAction.id);
              return m ? (
                <div className="bg-zinc-800/50 rounded-xl p-3 text-xs text-zinc-300">
                  <span className="text-white font-bold">{m.player?.firstName} {m.player?.lastName}</span>
                  <span className="text-zinc-500 mx-1.5">→</span>
                  <span className="text-yellow-500 font-bold">{m.team?.name}</span>
                </div>
              ) : null;
            })()}
            <div className="flex gap-3">
              <button
                onClick={() => setConfirmAction(null)}
                className="flex-1 px-4 py-2.5 bg-zinc-800 text-zinc-300 text-xs font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all"
              >
                Cancel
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
                {actionLoading === confirmAction.id ? 'Processing...' : confirmAction.action === 'approve' ? 'Yes, Approve' : 'Yes, Reject'}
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
            <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">Match Approvals</h3>
            <p className="text-[10px] text-zinc-500 mt-0.5">Mutual interest matches awaiting your review</p>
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
          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">Pending</p>
        </div>
        <div className="bg-zinc-800/50 border border-zinc-700 rounded-xl p-4 text-center">
          <p className="text-2xl font-black text-blue-400">{uniquePlayers}</p>
          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">Players</p>
        </div>
        <div className="bg-zinc-800/50 border border-zinc-700 rounded-xl p-4 text-center">
          <p className="text-2xl font-black text-green-400">{uniqueTeams}</p>
          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">Teams</p>
        </div>
      </div>

      {/* Match Cards */}
      {matches.length > 0 ? (
        <div className="space-y-3">
          {matches.map((match: any) => {
            const playerName = `${match.player?.firstName || ''} ${match.player?.lastName || ''}`.trim() || 'Unknown Player';
            const teamName = match.team?.name || 'Unknown Team';
            const position = match.player?.position;
            const playerPhoto = match.player?.photoUrl || match.player?.photo_url || match.player?.playerPhotoUrl;
            const createdAt = match.createdAt ? new Date(match.createdAt).toLocaleDateString('en-CA', { month: 'short', day: 'numeric', year: 'numeric' }) : '';

            return (
              <div key={match.id} className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-5 hover:border-zinc-600 transition-all">
                <div className="flex items-start justify-between gap-4">
                  {/* Left: Match info */}
                  <div className="flex items-center gap-4 flex-1 min-w-0">
                    {/* Player Photo */}
                    <div className="w-12 h-12 rounded-xl bg-zinc-700 flex items-center justify-center overflow-hidden shrink-0 border border-zinc-600">
                      {playerPhoto ? (
                        <img src={playerPhoto} alt={playerName} className="w-full h-full object-cover" />
                      ) : (
                        <span className="text-sm font-black text-zinc-500">
                          {(match.player?.firstName?.[0] || '?')}{(match.player?.lastName?.[0] || '')}
                        </span>
                      )}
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
                          Mutual Interest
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
                      <CheckCircle className="w-3.5 h-3.5" /> Approve
                    </button>
                    <button
                      onClick={() => setConfirmAction({ id: match.id, action: 'reject' })}
                      disabled={actionLoading === match.id}
                      className="flex items-center gap-1.5 px-4 py-2 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-xl hover:bg-red-500/20 border border-red-500/20 transition-all disabled:opacity-50"
                    >
                      <XCircle className="w-3.5 h-3.5" /> Reject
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
          <h4 className="text-white font-bold text-sm mb-1">All Clear!</h4>
          <p className="text-zinc-500 text-xs max-w-sm mx-auto">
            No mutual interest matches pending review. When a player and team both express interest, it will appear here for your approval.
          </p>
        </div>
      )}
    </div>
  );
}
