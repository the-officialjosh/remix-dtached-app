import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import { Ticket, Check, X, Loader2, Users, MapPin, AlertTriangle } from 'lucide-react';
import { api } from '../../lib/apiService';
import { useAuth } from '../../lib/AuthContext';

interface PendingInvite {
  inviteId: number;
  teamName: string;
  teamId: number;
  targetAccountType: string;
  createdAt: string;
  invitedBy: string;
  divisions: string[];
}

/**
 * Shows pending direct invites for the current user.
 * Displayed on the player/coach dashboard home tab.
 */
export default function PendingInvites() {
  const { token } = useAuth();
  const [invites, setInvites] = useState<PendingInvite[]>([]);
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState<number | null>(null);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    if (!token) return;
    loadInvites();
  }, [token]);

  const loadInvites = async () => {
    try {
      const data = await api.me.pendingInvites();
      setInvites(data);
    } catch {
      // Silently handle
    } finally {
      setLoading(false);
    }
  };

  const handleAccept = async (inviteId: number) => {
    setActionLoading(inviteId);
    setMessage('');
    setError('');
    try {
      const data = await api.invites.playerAccept(inviteId);
      setMessage(data.message || 'Invite accepted! Pending coach approval.');
      setInvites((prev) => prev.filter((i) => i.inviteId !== inviteId));
    } catch (err: unknown) {
      const e = err as { data?: { message?: string; error?: string } };
      setError(e.data?.message || e.data?.error || (err instanceof Error ? err.message : 'Failed to accept invite'));
    } finally {
      setActionLoading(null);
    }
  };

  const handleDecline = async (inviteId: number) => {
    setActionLoading(inviteId);
    setMessage('');
    setError('');
    try {
      await api.invites.decline(inviteId);
      setInvites((prev) => prev.filter((i) => i.inviteId !== inviteId));
      setMessage('Invite declined.');
    } catch (err: unknown) {
      const e = err as { data?: { message?: string } };
      setError(e.data?.message || (err instanceof Error ? err.message : 'Failed to decline'));
    } finally {
      setActionLoading(null);
    }
  };

  if (loading) return null; // Don't show skeleton — just hide until loaded
  if (invites.length === 0 && !message && !error) return null; // Nothing to show

  return (
    <div className="space-y-3">
      <div className="flex items-center gap-2">
        <Ticket className="w-4 h-4 text-yellow-500" />
        <h3 className="text-xs font-black text-white uppercase tracking-tight">
          Pending Invites
        </h3>
      </div>

      {message && (
        <motion.div
          initial={{ opacity: 0, y: -8 }}
          animate={{ opacity: 1, y: 0 }}
          className="flex items-center gap-2 p-3 bg-green-500/10 border border-green-500/20 rounded-xl"
        >
          <Check className="w-4 h-4 text-green-400" />
          <p className="text-xs text-green-400 font-bold">{message}</p>
        </motion.div>
      )}

      {error && (
        <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl">
          <AlertTriangle className="w-4 h-4 text-red-400" />
          <p className="text-xs text-red-400">{error}</p>
        </div>
      )}

      {invites.map((invite) => (
        <motion.div
          key={invite.inviteId}
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          className="bg-zinc-800/40 border border-zinc-800 rounded-2xl p-4 space-y-3"
        >
          <div className="flex items-start justify-between gap-3">
            <div className="space-y-1.5">
              <div className="flex items-center gap-2">
                <Users className="w-4 h-4 text-yellow-500" />
                <span className="text-sm font-black text-white">{invite.teamName}</span>
              </div>
              <p className="text-[10px] text-zinc-500">
                Invited by <strong className="text-zinc-400">{invite.invitedBy}</strong>
                {' · '}
                as <strong className="text-zinc-400">{invite.targetAccountType.toLowerCase()}</strong>
              </p>
              {invite.divisions.length > 0 && (
                <div className="flex items-center gap-1.5 mt-1">
                  <MapPin className="w-3 h-3 text-green-400" />
                  <div className="flex gap-1">
                    {invite.divisions.map((d, i) => (
                      <span
                        key={i}
                        className="px-2 py-0.5 bg-green-500/10 border border-green-500/20 rounded-md text-[10px] font-bold text-green-400"
                      >
                        {d}
                      </span>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </div>

          <div className="flex gap-2">
            <button
              onClick={() => handleAccept(invite.inviteId)}
              disabled={actionLoading === invite.inviteId}
              className="flex-1 px-3 py-2.5 bg-yellow-500 text-black font-black text-[10px] uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center justify-center gap-1.5"
            >
              {actionLoading === invite.inviteId
                ? <Loader2 className="w-3.5 h-3.5 animate-spin" />
                : <Check className="w-3.5 h-3.5" />}
              Accept
            </button>
            <button
              onClick={() => handleDecline(invite.inviteId)}
              disabled={actionLoading === invite.inviteId}
              className="px-3 py-2.5 bg-zinc-800 text-zinc-400 font-bold text-[10px] uppercase tracking-widest rounded-xl hover:bg-zinc-700 hover:text-white transition-all disabled:opacity-50 flex items-center justify-center gap-1.5"
            >
              <X className="w-3.5 h-3.5" />
              Decline
            </button>
          </div>
        </motion.div>
      ))}
    </div>
  );
}
