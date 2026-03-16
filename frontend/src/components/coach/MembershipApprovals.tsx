import React, { useState, useEffect } from 'react';
import { CheckCircle, XCircle, Clock, UserPlus, Shield, Users } from 'lucide-react';
import { API_URL as API } from '../../lib/api';
import { useAuth } from '../../lib/AuthContext';

interface PendingMembership {
  id: number;
  type: 'player' | 'coach';
  name: string;
  email: string;
  membershipStatus: string;
  divisionCount?: number;
  role?: string;
}

interface MembershipApprovalsProps {
  teamId: number;
}

/**
 * Displays pending player & coach membership requests for a team.
 * Head coaches can approve or reject from here.
 */
export default function MembershipApprovals({ teamId }: MembershipApprovalsProps) {
  const [pending, setPending] = useState<PendingMembership[]>([]);
  const [loading, setLoading] = useState(true);
  const [processingId, setProcessingId] = useState<number | null>(null);
  const { token } = useAuth();

  useEffect(() => {
    if (!token || !teamId) return;
    loadPending();
  }, [teamId]);

  const loadPending = async () => {
    setLoading(true);
    try {
      // Fetch players and staff for this team, then filter pending
      const [playersRes, staffRes] = await Promise.all([
        fetch(`${API}/teams/${teamId}/players`, { headers: { Authorization: `Bearer ${token}` } }),
        fetch(`${API}/teams/${teamId}/staff`, { headers: { Authorization: `Bearer ${token}` } }),
      ]);
      const players = playersRes.ok ? await playersRes.json() : [];
      const staff = staffRes.ok ? await staffRes.json() : [];

      const pendingList: PendingMembership[] = [];

      players.forEach((p: Record<string, unknown>) => {
        const status = (p.membership_status || p.membershipStatus || '') as string;
        if (status === 'PENDING_APPROVAL') {
          pendingList.push({
            id: p.id as number,
            type: 'player',
            name: `${p.first_name || p.firstName} ${p.last_name || p.lastName}`,
            email: (p.email || '') as string,
            membershipStatus: status,
          });
        }
      });

      staff.forEach((s: Record<string, unknown>) => {
        const status = (s.status || '') as string;
        if (status === 'PENDING_APPROVAL') {
          pendingList.push({
            id: s.id as number,
            type: 'coach',
            name: (s.name || s.userName || 'Unknown') as string,
            email: (s.email || '') as string,
            membershipStatus: status,
            role: (s.role || '') as string,
          });
        }
      });

      setPending(pendingList);
    } catch {
      // Silently handle
    } finally {
      setLoading(false);
    }
  };

  const handleAction = async (item: PendingMembership, action: 'approve' | 'reject') => {
    setProcessingId(item.id);
    try {
      const endpoint = item.type === 'player'
        ? `${API}/membership/player/${item.id}/${action}`
        : `${API}/membership/coach/${item.id}/${action}`;
      const res = await fetch(endpoint, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}` },
      });
      if (res.ok) {
        setPending((prev) => prev.filter((p) => !(p.id === item.id && p.type === item.type)));
      }
    } catch {
      // Silently handle
    } finally {
      setProcessingId(null);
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

  if (pending.length === 0) {
    return (
      <div className="p-6 rounded-2xl border border-dashed border-zinc-800 text-center">
        <CheckCircle className="w-8 h-8 text-green-500/40 mx-auto mb-2" />
        <p className="text-sm text-zinc-500">No pending membership requests</p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center gap-2 mb-2">
        <UserPlus className="w-4 h-4 text-amber-400" />
        <p className="text-xs font-bold text-amber-400 uppercase tracking-widest">
          {pending.length} Pending Approval{pending.length !== 1 ? 's' : ''}
        </p>
      </div>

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
            <p className="text-sm font-bold text-white truncate">{item.name}</p>
            <div className="flex items-center gap-2 mt-0.5">
              <span className={`text-[9px] font-bold uppercase tracking-widest px-1.5 py-0.5 rounded ${
                item.type === 'player' ? 'bg-yellow-500/10 text-yellow-500' : 'bg-blue-500/10 text-blue-400'
              }`}>
                {item.type === 'player' ? 'Player' : item.role || 'Coach'}
              </span>
              <Clock className="w-3 h-3 text-zinc-500" />
              <span className="text-[10px] text-zinc-500">Pending</span>
            </div>
          </div>

          <div className="flex gap-2 shrink-0">
            <button
              onClick={() => handleAction(item, 'approve')}
              disabled={processingId === item.id}
              className="w-9 h-9 flex items-center justify-center rounded-lg bg-green-500/10 border border-green-500/20 text-green-400 hover:bg-green-500/20 transition-all disabled:opacity-50"
              title="Approve"
            >
              <CheckCircle className="w-4 h-4" />
            </button>
            <button
              onClick={() => handleAction(item, 'reject')}
              disabled={processingId === item.id}
              className="w-9 h-9 flex items-center justify-center rounded-lg bg-red-500/10 border border-red-500/20 text-red-400 hover:bg-red-500/20 transition-all disabled:opacity-50"
              title="Reject"
            >
              <XCircle className="w-4 h-4" />
            </button>
          </div>
        </div>
      ))}
    </div>
  );
}
