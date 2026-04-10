import React, { useEffect, useState } from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { Shield, Loader2 } from 'lucide-react';

export default function RoleSelectionPage() {
  const { selectRole, user } = useAuth();
  const { t } = useLanguage();
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  // Auto-assign PLAYER role on mount
  useEffect(() => {
    const assign = async () => {
      try {
        await selectRole('PLAYER');
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : t('role.failed'));
        setLoading(false);
      }
    };
    assign();
  }, []);

  if (error) {
    return (
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        className="flex items-center justify-center min-h-[60vh]"
      >
        <div className="w-full max-w-md text-center space-y-6">
          <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-red-500/10 border border-red-500/20">
            <Shield className="w-8 h-8 text-red-400" />
          </div>
          <p className="text-red-400 text-sm">{error}</p>
          <button
            onClick={() => {
              setLoading(true);
              setError('');
              selectRole('PLAYER').catch((e: unknown) => {
                setError(e instanceof Error ? e.message : t('role.failed'));
                setLoading(false);
              });
            }}
            className="px-8 py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-2xl hover:bg-yellow-400 transition-all"
          >
            {t('common.retry') || 'Retry'}
          </button>
        </div>
      </motion.div>
    );
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      className="flex items-center justify-center min-h-[60vh]"
    >
      <div className="text-center space-y-6">
        <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-yellow-500/10 border border-yellow-500/20">
          <Shield className="w-8 h-8 text-yellow-500" />
        </div>
        <h1 className="text-2xl font-black text-white tracking-tight">
          {t('role.welcome')} {user?.firstName}!
        </h1>
        <div className="flex items-center justify-center gap-3 text-zinc-500">
          <Loader2 className="w-5 h-5 animate-spin" />
          <p className="text-sm font-medium">Setting up your account...</p>
        </div>
      </div>
    </motion.div>
  );
}
