import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import { Ticket, CheckCircle, AlertTriangle, Loader2, Shield, Users, MapPin, UserPlus, Briefcase } from 'lucide-react';

interface InviteInfo {
  teamName: string;
  teamId: number;
  targetAccountType: string;
  targetRole?: string;
  inviteType: string;
  isActive: boolean;
  divisions: { id: number; name: string }[];
  maxUses?: number;
  useCount?: number;
}

interface RedeemResult {
  teamName: string;
  teamId: number;
  type: string;
  status: string;
  message: string;
  playerId?: number;
  teamStaffId?: number;
}

/**
 * Invite Redemption Page — two-step flow:
 * 1. Enter/paste code → preview invite details (team, divisions, role)
 * 2. Confirm → creates pending membership for coach approval
 * URL: /invite?code=XYZ
 */
export default function InviteRedeemPage({ onLogin }: { onLogin: () => void }) {
  const { isAuthenticated, token } = useAuth();
  const { t } = useLanguage();
  const [code, setCode] = useState('');
  const [step, setStep] = useState<'input' | 'preview' | 'confirming' | 'success' | 'error'>('input');
  const [message, setMessage] = useState('');
  const [inviteInfo, setInviteInfo] = useState<InviteInfo | null>(null);
  const [redeemResult, setRedeemResult] = useState<RedeemResult | null>(null);
  const [loading, setLoading] = useState(false);

  // Auto-extract code from URL and auto-preview
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const urlCode = params.get('code') || params.get('invite');
    if (urlCode) {
      const cleanCode = urlCode.toUpperCase().trim();
      setCode(cleanCode);
      fetchInviteInfo(cleanCode);
    }
  }, []);

  const fetchInviteInfo = async (inviteCode: string) => {
    setLoading(true);
    setMessage('');
    try {
      const data = await api.invites.getInfo(inviteCode);
      setInviteInfo(data as InviteInfo);
      setStep('preview');
    } catch (err: unknown) {
      setStep('error');
      const e = err as { data?: { message?: string; error?: string } };
      setMessage(e.data?.message || e.data?.error || (err instanceof Error ? err.message : 'Invalid invite code'));
    } finally {
      setLoading(false);
    }
  };

  const handleLookup = () => {
    if (!code.trim()) return;
    fetchInviteInfo(code.trim().toUpperCase());
  };

  const handleRedeem = async () => {
    if (!code.trim() || !token) return;
    setStep('confirming');
    setMessage('');

    try {
      const data = await api.invites.redeem(code.trim().toUpperCase());
      setRedeemResult(data as RedeemResult);
      setStep('success');
    } catch (err: unknown) {
      setStep('error');
      const e = err as { data?: { message?: string; error?: string } };
      setMessage(e.data?.message || e.data?.error || (err instanceof Error ? err.message : 'Failed to redeem invite'));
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
          <p className="text-zinc-400">{t('auth.invite_login')}</p>
          <button onClick={onLogin} className="rounded-xl bg-yellow-500 px-6 py-3 font-bold text-zinc-950">
            {t('nav.log_in')}
          </button>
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
            {step === 'preview' ? 'Confirm Invite' : 'Redeem Invite'}
          </h1>
          <p className="text-sm text-zinc-400">
            {step === 'preview'
              ? 'Review the invite details below and confirm to request membership.'
              : 'Enter the invite code shared by your team to request membership.'}
          </p>
        </div>

        {/* Step 1: Code Input */}
        {(step === 'input' || step === 'error') && (
          <div className="space-y-4">
            <div className="flex gap-3">
              <input
                value={code}
                onChange={(e) => setCode(e.target.value.toUpperCase())}
                onKeyDown={(e) => e.key === 'Enter' && handleLookup()}
                placeholder={t('form.placeholder.invite_code_example')}
                className="flex-1 bg-zinc-900 border border-zinc-700 px-4 py-3 rounded-xl text-sm text-white font-mono uppercase tracking-widest placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50"
                disabled={loading}
              />
              <button
                onClick={handleLookup}
                disabled={!code.trim() || loading}
                className="px-6 py-3 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center gap-2"
              >
                {loading ? (
                  <><Loader2 className="w-4 h-4 animate-spin" /> Checking...</>
                ) : (
                  'Look Up'
                )}
              </button>
            </div>

            {step === 'error' && (
              <div className="flex items-start gap-3 p-4 bg-red-500/10 border border-red-500/20 rounded-xl">
                <AlertTriangle className="w-4 h-4 text-red-400 shrink-0 mt-0.5" />
                <p className="text-sm text-red-400">{message}</p>
              </div>
            )}
          </div>
        )}

        {/* Step 2: Invite Preview */}
        {step === 'preview' && inviteInfo && (
          <motion.div
            initial={{ opacity: 0, scale: 0.95 }}
            animate={{ opacity: 1, scale: 1 }}
            className="space-y-4"
          >
            <div className="bg-zinc-900 border border-zinc-800 rounded-2xl p-5 space-y-4">
              {/* Team Name */}
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 bg-yellow-500/10 rounded-xl flex items-center justify-center">
                  <Users className="w-5 h-5 text-yellow-500" />
                </div>
                <div>
                  <p className="text-xs text-zinc-500 uppercase tracking-wider">Team</p>
                  <p className="text-lg font-black text-white">{inviteInfo.teamName}</p>
                </div>
              </div>

              {/* Account Type */}
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 bg-blue-500/10 rounded-xl flex items-center justify-center">
                  {inviteInfo.targetAccountType === 'COACH'
                    ? <Briefcase className="w-5 h-5 text-blue-400" />
                    : <UserPlus className="w-5 h-5 text-blue-400" />}
                </div>
                <div>
                  <p className="text-xs text-zinc-500 uppercase tracking-wider">{t('invite.joining_as')}</p>
                  <p className="text-sm font-bold text-white">
                    {inviteInfo.targetAccountType === 'COACH'
                      ? (inviteInfo.targetRole === 'HEAD_COACH' ? t('invite.head_coach') : t('invite.coach'))
                      : t('invite.player')}
                  </p>
                </div>
              </div>

              {/* Divisions */}
              {inviteInfo.divisions && inviteInfo.divisions.length > 0 && (
                <div className="flex items-start gap-3">
                  <div className="w-10 h-10 bg-green-500/10 rounded-xl flex items-center justify-center shrink-0">
                    <MapPin className="w-5 h-5 text-green-400" />
                  </div>
                  <div>
                    <p className="text-xs text-zinc-500 uppercase tracking-wider">{t('invite.divisions')}</p>
                    <div className="flex flex-wrap gap-1.5 mt-1">
                      {inviteInfo.divisions.map((d) => (
                        <span
                          key={d.id}
                          className="px-2.5 py-0.5 bg-green-500/10 border border-green-500/20 rounded-lg text-xs font-bold text-green-400"
                        >
                          {d.name}
                        </span>
                      ))}
                    </div>
                  </div>
                </div>
              )}

              {inviteInfo.maxUses && (
                <div className="text-sm text-zinc-400">
                  {inviteInfo.maxUses - (inviteInfo.useCount || 0)} of {inviteInfo.maxUses} spots remaining
                </div>
              )}

              {!inviteInfo.isActive && (
                <div className="flex items-start gap-3 p-3 bg-red-500/10 border border-red-500/20 rounded-xl">
                  <AlertTriangle className="w-4 h-4 text-red-400 shrink-0 mt-0.5" />
                  <p className="text-xs text-red-400">This invite is no longer active.</p>
                </div>
              )}
            </div>

            <div className="flex gap-3">
              <button
                onClick={() => { setStep('input'); setInviteInfo(null); }}
                className="flex-1 px-4 py-3 bg-zinc-800 text-zinc-300 font-bold text-xs uppercase tracking-widest rounded-xl hover:bg-zinc-700 transition-all"
              >
                Back
              </button>
              <button
                onClick={handleRedeem}
                disabled={!inviteInfo.isActive}
                className="flex-1 px-4 py-3 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50"
              >
                Confirm & Join
              </button>
            </div>
          </motion.div>
        )}

        {/* Confirming */}
        {step === 'confirming' && (
          <div className="text-center py-8">
            <Loader2 className="w-8 h-8 text-yellow-500 animate-spin mx-auto" />
            <p className="text-sm text-zinc-400 mt-3">Submitting your membership request...</p>
          </div>
        )}

        {/* Success */}
        {step === 'success' && redeemResult && (
          <motion.div
            initial={{ opacity: 0, scale: 0.95 }}
            animate={{ opacity: 1, scale: 1 }}
            className="bg-green-500/5 border border-green-500/20 rounded-2xl p-6 text-center space-y-4"
          >
            <CheckCircle className="w-10 h-10 text-green-400 mx-auto" />
            <div>
              <p className="text-sm font-bold text-green-400">{redeemResult.message}</p>
              <p className="text-xs text-zinc-400 mt-2">
                Team: <strong className="text-white">{redeemResult.teamName}</strong>
                {' · '}
                Type: <strong className="text-white">{redeemResult.type}</strong>
              </p>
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
