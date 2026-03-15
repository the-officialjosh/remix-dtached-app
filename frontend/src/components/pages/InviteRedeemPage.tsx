import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { API_URL as API } from '../../lib/api';
import { Ticket, CheckCircle, AlertTriangle, Loader2, Shield, Users } from 'lucide-react';

/**
 * Invite Redemption Page — user pastes an invite code/link to join a team.
 * Creates a pending membership for coach approval.
 * URL: /invite?code=XYZ
 */
export default function InviteRedeemPage() {
  const { user, isAuthenticated } = useAuth();
  const token = localStorage.getItem('dtached_token');
  const [code, setCode] = useState('');
  const [status, setStatus] = useState<'idle' | 'loading' | 'success' | 'error'>('idle');
  const [message, setMessage] = useState('');
  const [inviteInfo, setInviteInfo] = useState<{
    teamName?: string;
    targetAccountType?: string;
    targetRole?: string;
  } | null>(null);

  // Auto-extract code from URL
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const urlCode = params.get('code') || params.get('invite');
    if (urlCode) {
      setCode(urlCode.toUpperCase());
    }
  }, []);

  const handleRedeem = async () => {
    if (!code.trim() || !token) return;
    setStatus('loading');
    setMessage('');
    setInviteInfo(null);

    try {
      const res = await fetch(`${API}/invites/${encodeURIComponent(code.trim().toUpperCase())}/accept`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      const data = await res.json().catch(() => ({}));

      if (!res.ok) {
        throw new Error(data.message || data.error || 'Invalid or expired invite code');
      }

      setStatus('success');
      setMessage(data.message || 'Your membership request has been submitted!');
      setInviteInfo({
        teamName: data.teamName || data.team_name,
        targetAccountType: data.targetAccountType || data.target_account_type,
        targetRole: data.targetRole || data.target_role,
      });
    } catch (err: unknown) {
      setStatus('error');
      setMessage(err instanceof Error ? err.message : 'Failed to redeem invite');
    }
  };

  if (!isAuthenticated) {
    return (
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        className="flex items-center justify-center min-h-[50vh]"
      >
        <div className="text-center space-y-4">
          <Shield className="w-12 h-12 text-zinc-600 mx-auto" />
          <p className="text-zinc-400">Please log in to redeem an invite.</p>
        </div>
      </motion.div>
    );
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      className="flex items-center justify-center min-h-[50vh]"
    >
      <div className="w-full max-w-md space-y-6">
        {/* Header */}
        <div className="text-center space-y-3">
          <div className="inline-flex items-center justify-center w-14 h-14 rounded-2xl bg-yellow-500/10 border border-yellow-500/20">
            <Ticket className="w-7 h-7 text-yellow-500" />
          </div>
          <h1 className="text-2xl font-black text-white tracking-tighter italic uppercase">
            Redeem Invite
          </h1>
          <p className="text-sm text-zinc-400">
            Enter the invite code shared by your team to request membership.
          </p>
        </div>

        {/* Input */}
        {status !== 'success' && (
          <div className="space-y-4">
            <div className="flex gap-3">
              <input
                value={code}
                onChange={(e) => setCode(e.target.value.toUpperCase())}
                onKeyDown={(e) => e.key === 'Enter' && handleRedeem()}
                placeholder="e.g. DTX-A1B2C3"
                className="flex-1 bg-zinc-900 border border-zinc-700 px-4 py-3 rounded-xl text-sm text-white font-mono uppercase tracking-widest placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50"
                disabled={status === 'loading'}
              />
              <button
                onClick={handleRedeem}
                disabled={!code.trim() || status === 'loading'}
                className="px-6 py-3 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center gap-2"
              >
                {status === 'loading' ? (
                  <>
                    <Loader2 className="w-4 h-4 animate-spin" /> Joining...
                  </>
                ) : (
                  'Join'
                )}
              </button>
            </div>

            {status === 'error' && (
              <div className="flex items-start gap-3 p-4 bg-red-500/10 border border-red-500/20 rounded-xl">
                <AlertTriangle className="w-4 h-4 text-red-400 shrink-0 mt-0.5" />
                <p className="text-sm text-red-400">{message}</p>
              </div>
            )}
          </div>
        )}

        {/* Success */}
        {status === 'success' && (
          <motion.div
            initial={{ opacity: 0, scale: 0.95 }}
            animate={{ opacity: 1, scale: 1 }}
            className="bg-green-500/5 border border-green-500/20 rounded-2xl p-6 text-center space-y-4"
          >
            <CheckCircle className="w-10 h-10 text-green-400 mx-auto" />
            <div>
              <p className="text-sm font-bold text-green-400">{message}</p>
              {inviteInfo?.teamName && (
                <p className="text-xs text-zinc-400 mt-2">
                  Team: <strong className="text-white">{inviteInfo.teamName}</strong>
                </p>
              )}
              <p className="text-xs text-zinc-500 mt-3">
                Your request is <strong className="text-amber-400">pending approval</strong> by the team's head coach. You'll be notified once approved.
              </p>
            </div>
          </motion.div>
        )}

        {/* Info footer */}
        <div className="flex items-start gap-3 p-3 bg-zinc-900 border border-zinc-800 rounded-xl">
          <Users className="w-4 h-4 text-zinc-500 shrink-0 mt-0.5" />
          <p className="text-[10px] text-zinc-500 leading-relaxed">
            Invite codes are team-specific. Once redeemed, your membership will be
            <strong className="text-zinc-400"> pending approval</strong> until the head coach accepts your request.
          </p>
        </div>
      </div>
    </motion.div>
  );
}
