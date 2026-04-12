import React, { useState, useEffect } from 'react';
import { User, Save, AlertCircle, CheckCircle, Eye, EyeOff, HelpCircle, type LucideIcon } from 'lucide-react';
import { motion } from 'motion/react';
import { api } from '../../lib/apiService';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import SecuritySettings from '../shared/SecuritySettings';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';
import { useToast } from '../../hooks/useToast';

/* ─── Reusable sub-components ─── */

function SectionHeader({ icon: Icon, title, desc }: { icon: LucideIcon; title: string; desc: string }) {
  return (
    <div className="flex items-center gap-3 pb-4 border-b border-zinc-800/40">
      <div className="w-9 h-9 bg-zinc-800/80 rounded-xl flex items-center justify-center">
        <Icon className="w-4.5 h-4.5 text-yellow-500" />
      </div>
      <div>
        <h4 className="text-sm font-bold text-white tracking-wide">{title}</h4>
        <p className="text-[10px] text-zinc-500 mt-0.5">{desc}</p>
      </div>
    </div>
  );
}

function InputField({ label, value, onChange, type = 'text', placeholder }: { label: string; value: string; onChange: (v: string) => void; type?: string; placeholder?: string }) {
  const [showPw, setShowPw] = React.useState(false);
  const isPassword = type === 'password';
  return (
    <div className="space-y-1.5">
      <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">{label}</label>
      <div className="relative">
        <input
          type={isPassword ? (showPw ? 'text' : 'password') : type}
          value={value}
          onChange={e => onChange(e.target.value)}
          placeholder={placeholder}
          className={`w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-sm text-white placeholder-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none ${isPassword ? 'pr-11' : ''}`}
        />
        {isPassword && (
          <button type="button" onClick={() => setShowPw(!showPw)} className="absolute right-3 top-1/2 -translate-y-1/2 text-zinc-500 hover:text-zinc-300 transition-colors">
            {showPw ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
          </button>
        )}
      </div>
    </div>
  );
}

export default function AdminProfileTab() {
  const { t } = useLanguage();
  const { user, refreshUser, changePassword } = useAuth();
  const { replayTour, state: onboardingState } = useOnboarding();
  const { showToast, ToastOverlay } = useToast();

  // ─── Account / Profile ───
  const [profileForm, setProfileForm] = useState({ firstName: '', lastName: '' });
  const [profileSaving, setProfileSaving] = useState(false);
  const [pw, setPw] = useState({ current: '', next: '', confirm: '' });
  const [pwSaving, setPwSaving] = useState(false);
  const [pwMsg, setPwMsg] = useState<{ text: string; ok: boolean } | null>(null);

  useEffect(() => {
    if (user) setProfileForm({ firstName: user.firstName || '', lastName: user.lastName || '' });
  }, [user]);

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* ═══ Page Header ═══ */}
      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.4 }}
        className="flex items-center gap-4"
      >
        <div className="w-10 h-10 bg-zinc-800/80 border border-zinc-700/50 rounded-xl flex items-center justify-center">
          <User className="w-5 h-5 text-yellow-500" />
        </div>
        <div>
          <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">{t('admin.profile')}</h3>
          <p className="text-xs text-zinc-500 mt-0.5">{t('admin.settings.profile_desc')}</p>
        </div>
      </motion.div>

      {/* ─── My Account ─── */}
      <motion.div
        initial={{ opacity: 0, y: 8 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.3 }}
        className="space-y-6"
      >
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={User} title="My Account" desc={t('admin.settings.profile_desc')} />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label="First Name" value={profileForm.firstName} onChange={v => setProfileForm(p => ({ ...p, firstName: v }))} placeholder="First name" />
            <InputField label="Last Name" value={profileForm.lastName} onChange={v => setProfileForm(p => ({ ...p, lastName: v }))} placeholder="Last name" />
          </div>
          <div className="space-y-1.5">
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">Email</label>
            <input disabled value={user?.email || ''} className="w-full bg-zinc-800/30 border border-zinc-800/40 rounded-xl px-4 py-2.5 text-sm text-zinc-500 cursor-not-allowed" />
          </div>
          <button
            onClick={async () => {
              setProfileSaving(true);
              try {
                await api.profile.update({ firstName: profileForm.firstName.trim(), lastName: profileForm.lastName.trim() });
                await refreshUser();
                showToast('Profile saved');
              } catch { showToast('Failed to save profile', 'error'); }
              setProfileSaving(false);
            }}
            disabled={profileSaving}
            className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60 shadow-lg shadow-yellow-500/10"
          >
            <Save className="w-3.5 h-3.5" /> {profileSaving ? 'Saving...' : 'Save Profile'}
          </button>

          <div className="border-t border-zinc-800/40 pt-5 space-y-4">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.settings.change_password')}</p>
            <InputField label="Current Password" type="password" value={pw.current} onChange={v => { setPw(p => ({ ...p, current: v })); setPwMsg(null); }} placeholder="Enter current password" />
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <InputField label="New Password" type="password" value={pw.next} onChange={v => { setPw(p => ({ ...p, next: v })); setPwMsg(null); }} placeholder="Min 8 characters" />
              <InputField label="Confirm" type="password" value={pw.confirm} onChange={v => { setPw(p => ({ ...p, confirm: v })); setPwMsg(null); }} placeholder="Re-enter new password" />
            </div>
            {pwMsg && (
              <div className={`flex items-center gap-2 p-3 rounded-xl text-xs ${pwMsg.ok ? 'bg-green-500/10 border border-green-500/20 text-green-400' : 'bg-red-500/10 border border-red-500/20 text-red-400'}`}>
                {pwMsg.ok ? <CheckCircle className="w-4 h-4" /> : <AlertCircle className="w-4 h-4" />} {pwMsg.text}
              </div>
            )}
            <button
              onClick={async () => {
                if (pw.next.length < 8) { setPwMsg({ text: 'At least 8 characters', ok: false }); return; }
                if (pw.next !== pw.confirm) { setPwMsg({ text: 'Passwords do not match', ok: false }); return; }
                setPwSaving(true);
                try {
                  await changePassword(pw.current, pw.next);
                  setPw({ current: '', next: '', confirm: '' });
                  setPwMsg({ text: 'Password updated', ok: true });
                } catch (err: unknown) {
                  setPwMsg({ text: err instanceof Error ? err.message : 'Failed', ok: false });
                }
                setPwSaving(false);
              }}
              disabled={pwSaving}
              className="px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60 shadow-lg shadow-yellow-500/10"
            >
              {pwSaving ? 'Saving...' : 'Update Password'}
            </button>
          </div>
        </section>

        {/* ─── Two-Factor Auth & Passkeys ─── */}
        <SecuritySettings />

        {/* ─── Replay Tutorial ─── */}
        <section className="bg-yellow-500/5 backdrop-blur-sm border border-yellow-500/20 rounded-2xl p-6 space-y-4">
          <SectionHeader icon={HelpCircle} title={t('onboarding.replay')} desc={t('onboarding.replay_desc')} />
          <div className="flex items-center justify-between">
            <div>
              <p className="text-xs text-zinc-400">
                {onboardingState.status === 'completed'
                  ? t('onboarding.completed_msg') || 'You completed the tour. Replay anytime.'
                  : onboardingState.status === 'skipped'
                    ? t('onboarding.skipped_msg') || 'You skipped the tour. Start it anytime.'
                    : t('onboarding.not_started_msg') || 'Take a guided tour of your dashboard.'}
              </p>
            </div>
            <button
              onClick={replayTour}
              className="px-5 py-2.5 bg-yellow-500/10 border border-yellow-500/20 text-yellow-500 text-xs font-black uppercase tracking-widest rounded-xl hover:bg-yellow-500/20 transition-all flex items-center gap-2"
            >
              <HelpCircle className="w-3.5 h-3.5" />
              {t('onboarding.start_tour')}
            </button>
          </div>
        </section>
      </motion.div>
    </div>
  );
}
