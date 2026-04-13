import { UserPlus, AlertTriangle, Check, X } from 'lucide-react';
import type { TeamJoinRequest } from '../../../types';

export interface CoachJoinRequestsTabProps {
  pendingJoins: TeamJoinRequest[];
  isLocked: boolean;
  onApprove: (id: number) => void;
  onReject: (id: number) => void;
}

export function CoachJoinRequestsTab({
  pendingJoins,
  isLocked,
  onApprove,
  onReject,
}: CoachJoinRequestsTabProps) {
  return (
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">
        Join Requests
        {pendingJoins.length > 0 && (
          <span className="ml-2 px-2 py-0.5 bg-blue-500/20 text-blue-400 text-[10px] font-black rounded-full">{pendingJoins.length}</span>
        )}
      </h3>

      {isLocked && (
        <div className="flex items-center gap-2 bg-red-500/5 border border-red-500/20 px-4 py-3 rounded-xl">
          <AlertTriangle className="w-4 h-4 text-red-400 shrink-0" />
          <p className="text-sm text-red-400">Roster is locked. You can review requests but new joins are blocked until you unlock.</p>
        </div>
      )}

      {pendingJoins.length === 0 ? (
        <div className="text-center py-12">
          <UserPlus className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
          <p className="text-zinc-500 text-sm">No pending join requests.</p>
          <p className="text-zinc-600 text-xs mt-1">Players who enter your invite code will appear here.</p>
        </div>
      ) : (
        <div className="space-y-3">
          {pendingJoins.map((r: TeamJoinRequest) => (
            <div key={r.id} className="flex items-center justify-between bg-blue-500/5 border border-blue-500/20 px-5 py-4 rounded-xl">
              <div>
                <p className="text-sm font-bold text-white">
                  {r.player?.firstName || r.player?.firstName || ''} {r.player?.lastName || r.player?.lastName || ''}
                </p>
                <div className="flex items-center gap-2 text-[10px] text-zinc-500 mt-0.5">
                  {r.player?.playerTag && <span className="font-mono">{r.player.playerTag}</span>}
                  {r.player?.position && <span>• {r.player.position}</span>}
                  <span>• {r.requestType === 'TRANSFER' ? 'Transfer' : 'Join Request'}</span>
                  {r.divisions && r.divisions.length > 0 && r.divisions.map((div: string) => (
                    <span key={div} className="text-[9px] font-bold text-blue-400 bg-blue-500/10 border border-blue-500/20 px-1.5 py-0.5 rounded-full">{div}</span>
                  ))}
                </div>
              </div>
              <div className="flex gap-2">
                <button
                  onClick={() => onApprove(r.id)}
                  className="flex items-center gap-1.5 px-4 py-2 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded-full hover:bg-green-500/20 transition-all border border-green-500/20"
                >
                  <Check className="w-3.5 h-3.5" /> Approve
                </button>
                <button
                  onClick={() => onReject(r.id)}
                  className="flex items-center gap-1.5 px-4 py-2 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-full hover:bg-red-500/20 transition-all border border-red-500/20"
                >
                  <X className="w-3.5 h-3.5" /> Reject
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
