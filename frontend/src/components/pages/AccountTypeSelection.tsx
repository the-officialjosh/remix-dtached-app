import React, { useState } from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import { Users, Trophy, ArrowRight, Shield, AlertTriangle } from 'lucide-react';

/**
 * Account Type Selection — shown once when a user has no accountType set.
 * This is irreversible: PLAYER or COACH, locked forever.
 */
export default function AccountTypeSelection() {
  const { user, refreshUser, selectRole } = useAuth();
  const { t } = useLanguage();
  const [selected, setSelected] = useState<'PLAYER' | 'COACH' | null>(null);
  const [confirming, setConfirming] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const handleConfirm = async () => {
    if (!selected) return;
    setSaving(true);
    setError('');
    try {
      if (selected === 'PLAYER') {
        // Player access is immediate: grant the role (this creates the player
        // profile), then lock in the permanent account type.
        if (user?.needsRole) await selectRole('PLAYER');
        await api.me.setAccountType({ accountType: 'PLAYER' });
      } else {
        // Coach/Staff is request → admin approval (#964). Submit the application
        // first, then lock in the account type — the role is granted on approval.
        await submitCoachApplication();
        await api.me.setAccountType({ accountType: 'COACH' });
      }
      await refreshUser();
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : 'Something went wrong';
      setError(message);
      setSaving(false);
    }
  };

  // Tolerate an existing application (re-entry after a partial failure) so the
  // user still lands on the pending screen instead of a duplicate-submit error.
  const submitCoachApplication = async () => {
    try {
      await api.coachApplications.apply({});
    } catch (err: unknown) {
      const msg = (err instanceof Error ? err.message : '').toLowerCase();
      if (!msg.includes('already') && !msg.includes('pending') && !msg.includes('approved')) {
        throw err;
      }
    }
  };

  const options = [
    {
      type: 'PLAYER' as const,
      title: 'Player Account',
      titleFr: 'Compte Joueur',
      desc: 'Join teams, get player cards, register for events and divisions.',
      descFr: 'Rejoignez des équipes, obtenez des cartes de joueur, inscrivez-vous aux événements.',
      icon: Trophy,
      color: 'yellow',
      features: [
        'Join multiple teams',
        'Digital player card per team',
        'Division assignments',
        'Event registration',
      ],
    },
    {
      type: 'COACH' as const,
      title: 'Coach / Staff Account',
      titleFr: 'Compte Coach / Staff',
      desc: 'Manage teams, rosters, divisions, and approve player memberships.',
      descFr: 'Gérez les équipes, les rosters, les divisions et approuvez les joueurs.',
      icon: Users,
      color: 'blue',
      features: [
        'Manage multiple teams',
        'Division-scoped access',
        'Approve players & staff',
        'Event management',
      ],
    },
  ];

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      className="flex items-center justify-center min-h-[60vh]"
    >
      <div className="w-full max-w-2xl space-y-8">
        {/* Header */}
        <div className="text-center space-y-3">
          <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-yellow-500/10 border border-yellow-500/20">
            <Shield className="w-8 h-8 text-yellow-500" />
          </div>
          <h1 className="text-3xl font-black text-white tracking-tighter italic uppercase">
            Choose Your Account Type
          </h1>
          <p className="text-sm text-zinc-400 max-w-md mx-auto">
            This determines how you'll use Dtached. This choice is <strong className="text-white">permanent</strong> and cannot be changed later.
          </p>
        </div>

        {/* Options */}
        {!confirming ? (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {options.map((opt) => {
              const isSelected = selected === opt.type;
              const borderColor = opt.color === 'yellow'
                ? (isSelected ? 'border-yellow-500 bg-yellow-500/5' : 'border-zinc-800 hover:border-yellow-500/40')
                : (isSelected ? 'border-blue-500 bg-blue-500/5' : 'border-zinc-800 hover:border-blue-500/40');
              const iconColor = opt.color === 'yellow' ? 'text-yellow-500' : 'text-blue-400';

              return (
                <button
                  key={opt.type}
                  onClick={() => setSelected(opt.type)}
                  className={`text-left p-6 rounded-2xl border-2 transition-all duration-200 space-y-4 ${borderColor}`}
                >
                  <div className="flex items-center gap-3">
                    <div className={`w-10 h-10 rounded-xl flex items-center justify-center ${
                      opt.color === 'yellow' ? 'bg-yellow-500/10' : 'bg-blue-500/10'
                    }`}>
                      <opt.icon className={`w-5 h-5 ${iconColor}`} />
                    </div>
                    <div>
                      <p className="text-sm font-black text-white uppercase tracking-wide">{opt.title}</p>
                      <p className="text-xs text-zinc-500">{opt.desc}</p>
                    </div>
                  </div>
                  <ul className="space-y-1.5">
                    {opt.features.map((f, i) => (
                      <li key={i} className="text-xs text-zinc-400 flex items-center gap-2">
                        <span className={`w-1 h-1 rounded-full ${opt.color === 'yellow' ? 'bg-yellow-500' : 'bg-blue-400'}`} />
                        {f}
                      </li>
                    ))}
                  </ul>
                  {isSelected && (
                    <motion.div
                      initial={{ opacity: 0, scale: 0.9 }}
                      animate={{ opacity: 1, scale: 1 }}
                      className={`text-center text-[10px] font-black uppercase tracking-widest py-1.5 rounded-lg ${
                        opt.color === 'yellow' ? 'bg-yellow-500/10 text-yellow-500' : 'bg-blue-500/10 text-blue-400'
                      }`}
                    >
                      Selected
                    </motion.div>
                  )}
                </button>
              );
            })}
          </div>
        ) : (
          /* Confirmation */
          <motion.div
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            className="bg-zinc-900 border border-zinc-800 rounded-2xl p-8 text-center space-y-5"
          >
            <div className="flex items-start gap-3 p-4 bg-amber-500/10 border border-amber-500/20 rounded-xl text-left">
              <AlertTriangle className="w-5 h-5 text-amber-400 shrink-0 mt-0.5" />
              <div>
                <p className="text-sm font-bold text-amber-400">{t('account_type.permanent')}</p>
                <p className="text-xs text-zinc-400 mt-1">
                  You are about to set your account as a <strong className="text-white">{selected === 'PLAYER' ? 'Player' : 'Coach / Staff'}</strong>. 
                  This cannot be changed later. A {selected === 'PLAYER' ? 'player' : 'coach'} account cannot act as a {selected === 'PLAYER' ? 'coach' : 'player'}.
                </p>
                {selected === 'COACH' && (
                  <p className="text-xs text-blue-300 mt-2">{t('account_type.coach_approval')}</p>
                )}
              </div>
            </div>

            {error && (
              <div className="p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400">
                {error}
              </div>
            )}

            <div className="flex gap-3 justify-center">
              <button
                onClick={() => { setConfirming(false); setError(''); }}
                className="px-6 py-3 bg-zinc-800 text-white text-xs font-bold uppercase tracking-widest rounded-xl hover:bg-zinc-700 transition-all"
              >
                Go Back
              </button>
              <button
                onClick={handleConfirm}
                disabled={saving}
                className="px-8 py-3 bg-yellow-500 text-black text-xs font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50"
              >
                {saving ? t('account_type.submitting') : (selected === 'COACH' ? t('account_type.submit_request') : 'Confirm')}
              </button>
            </div>
          </motion.div>
        )}

        {/* Continue button */}
        {!confirming && selected && (
          <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="text-center">
            <button
              onClick={() => setConfirming(true)}
              className="inline-flex items-center gap-2 px-8 py-3 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-2xl hover:bg-yellow-400 transition-all"
            >
              Continue <ArrowRight className="w-4 h-4" />
            </button>
          </motion.div>
        )}
      </div>
    </motion.div>
  );
}
