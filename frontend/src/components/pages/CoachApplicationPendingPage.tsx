import React, { useCallback, useEffect, useState } from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import { Clock, ShieldCheck, AlertTriangle, Loader2, LogOut } from 'lucide-react';

/** Subset of the coach application we render here. */
interface CoachApplicationStatus {
  status?: string;
  adminNotes?: string | null;
}

/**
 * Shown to a user who chose the Coach/Staff track but whose role hasn't been
 * granted yet (#964). Coach access is request → admin approval, so we surface
 * the application status here instead of dropping the applicant into a player
 * dashboard (the old auto-PLAYER bug).
 */
export default function CoachApplicationPendingPage() {
  const { user, logout, refreshUser } = useAuth();
  const { t } = useLanguage();
  const [app, setApp] = useState<CoachApplicationStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [reapplying, setReapplying] = useState(false);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      const data = await api.coachApplications.getMyApplication();
      setApp((data as CoachApplicationStatus) ?? null);
    } catch {
      setApp(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const reapply = async () => {
    setReapplying(true);
    setError('');
    try {
      await api.coachApplications.apply({});
      await load();
      await refreshUser();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('coach_pending.error'));
    } finally {
      setReapplying(false);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[60vh]">
        <Loader2 className="w-6 h-6 animate-spin text-yellow-500" />
      </div>
    );
  }

  const rejected = app?.status === 'REJECTED';

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      className="flex items-center justify-center min-h-[60vh] px-4"
    >
      <div className="w-full max-w-md text-center space-y-6">
        <div
          className={`inline-flex items-center justify-center w-16 h-16 rounded-2xl border ${
            rejected ? 'bg-red-500/10 border-red-500/20' : 'bg-blue-500/10 border-blue-500/20'
          }`}
        >
          {rejected ? (
            <AlertTriangle className="w-8 h-8 text-red-400" />
          ) : (
            <Clock className="w-8 h-8 text-blue-400" />
          )}
        </div>

        <div className="space-y-2">
          <h1 className="text-2xl font-black text-white tracking-tight uppercase italic">
            {rejected ? t('coach_pending.rejected_title') : t('coach_pending.title')}
          </h1>
          <p className="text-sm text-zinc-400">
            {rejected ? t('coach_pending.rejected_msg') : t('coach_pending.applied_msg')}
          </p>
        </div>

        {rejected && app?.adminNotes && (
          <div className="p-4 bg-zinc-900/60 border border-zinc-800 rounded-xl text-left">
            <p className="text-xs font-black uppercase tracking-widest text-zinc-500 mb-1">
              {t('coach_pending.admin_notes')}
            </p>
            <p className="text-sm text-zinc-300">{app.adminNotes}</p>
          </div>
        )}

        {!rejected && user?.email && (
          <div className="flex items-center justify-center gap-2 text-zinc-500 text-xs">
            <ShieldCheck className="w-4 h-4" />
            <span>{user.email}</span>
          </div>
        )}

        {error && (
          <div className="p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400">
            {error}
          </div>
        )}

        <div className="flex items-center justify-center gap-3">
          {rejected && (
            <button
              onClick={reapply}
              disabled={reapplying}
              className="px-6 py-3 bg-yellow-500 text-black text-xs font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50"
            >
              {reapplying ? t('coach_pending.reapplying') : t('coach_pending.reapply')}
            </button>
          )}
          <button
            onClick={logout}
            className="inline-flex items-center gap-2 px-6 py-3 bg-zinc-800 text-white text-xs font-bold uppercase tracking-widest rounded-xl hover:bg-zinc-700 transition-all"
          >
            <LogOut className="w-4 h-4" /> {t('coach_pending.logout')}
          </button>
        </div>
      </div>
    </motion.div>
  );
}
