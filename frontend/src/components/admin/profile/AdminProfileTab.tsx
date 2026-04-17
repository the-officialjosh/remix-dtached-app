import React, { useState, useEffect } from 'react';
import { User, Save, AlertCircle, AlertTriangle, CheckCircle, Eye, EyeOff, HelpCircle, LinkIcon, type LucideIcon } from 'lucide-react';
import { motion } from 'motion/react';
import { api } from '../../../lib/apiService';
import { useAuth } from '../../../lib/AuthContext';
import { useLanguage } from '../../../lib/LanguageContext';
import SecuritySettings from '../../shared/SecuritySettings';
import { useOnboarding } from '../../../lib/onboarding/useOnboarding';
import { useToast } from '../../../hooks/useToast';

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
  const { user, refreshUser, changePassword, linkGoogleAccount } = useAuth();
  const { replayTour, state: onboardingState } = useOnboarding();
  const { showToast, ToastOverlay } = useToast();

  // ─── Account / Profile ───
  const [profileForm, setProfileForm] = useState({ firstName: '', lastName: '' });
  const [profileSaving, setProfileSaving] = useState(false);
  const [pw, setPw] = useState({ current: '', next: '', confirm: '' });
  const [pwSaving, setPwSaving] = useState(false);
  const [pwMsg, setPwMsg] = useState<{ text: string; ok: boolean } | null>(null);

  // ─── OAuth linking ───
  const [oauthLinking, setOauthLinking] = useState(false);
  const [oauthSuccess, setOauthSuccess] = useState(false);
  const [oauthError, setOauthError] = useState('');

  const handleLinkGoogle = async () => {
    setOauthLinking(true);
    setOauthSuccess(false);
    setOauthError('');
    try {
      await linkGoogleAccount();
      setOauthSuccess(true);
    } catch (err: unknown) {
      setOauthError(err instanceof Error ? err.message : t('auth.oauth.link.generic-error'));
    } finally {
      setOauthLinking(false);
    }
  };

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
          <SectionHeader icon={User} title={t('admin.profile.my_account')} desc={t('admin.settings.profile_desc')} />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label={t('admin.profile.first_name')} value={profileForm.firstName} onChange={v => setProfileForm(p => ({ ...p, firstName: v }))} placeholder={t('admin.profile.first_name_placeholder')} />
            <InputField label={t('admin.profile.last_name')} value={profileForm.lastName} onChange={v => setProfileForm(p => ({ ...p, lastName: v }))} placeholder={t('admin.profile.last_name_placeholder')} />
          </div>
          <div className="space-y-1.5">
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.profile.email')}</label>
            <input disabled value={user?.email || ''} className="w-full bg-zinc-800/30 border border-zinc-800/40 rounded-xl px-4 py-2.5 text-sm text-zinc-500 cursor-not-allowed" />
          </div>
          <button
            onClick={async () => {
              setProfileSaving(true);
              try {
                await api.profile.update({ firstName: profileForm.firstName.trim(), lastName: profileForm.lastName.trim() });
                await refreshUser();
                showToast(t('admin.profile.toast_saved'));
              } catch { showToast(t('admin.profile.toast_save_failed'), 'error'); }
              setProfileSaving(false);
            }}
            disabled={profileSaving}
            className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60 shadow-lg shadow-yellow-500/10"
          >
            <Save className="w-3.5 h-3.5" /> {profileSaving ? t('admin.profile.saving') : t('admin.profile.save_profile')}
          </button>

          <div className="border-t border-zinc-800/40 pt-5 space-y-4">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.settings.change_password')}</p>
            <InputField label={t('admin.profile.current_password')} type="password" value={pw.current} onChange={v => { setPw(p => ({ ...p, current: v })); setPwMsg(null); }} placeholder={t('admin.profile.current_placeholder')} />
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <InputField label={t('admin.profile.new_password')} type="password" value={pw.next} onChange={v => { setPw(p => ({ ...p, next: v })); setPwMsg(null); }} placeholder={t('admin.profile.new_placeholder')} />
              <InputField label={t('admin.profile.confirm_password')} type="password" value={pw.confirm} onChange={v => { setPw(p => ({ ...p, confirm: v })); setPwMsg(null); }} placeholder={t('admin.profile.confirm_placeholder')} />
            </div>
            {pwMsg && (
              <div className={`flex items-center gap-2 p-3 rounded-xl text-xs ${pwMsg.ok ? 'bg-green-500/10 border border-green-500/20 text-green-400' : 'bg-red-500/10 border border-red-500/20 text-red-400'}`}>
                {pwMsg.ok ? <CheckCircle className="w-4 h-4" /> : <AlertCircle className="w-4 h-4" />} {pwMsg.text}
              </div>
            )}
            <button
              onClick={async () => {
                if (pw.next.length < 8) { setPwMsg({ text: t('admin.profile.err_min_length'), ok: false }); return; }
                if (pw.next !== pw.confirm) { setPwMsg({ text: t('admin.profile.err_no_match'), ok: false }); return; }
                setPwSaving(true);
                try {
                  await changePassword(pw.current, pw.next);
                  setPw({ current: '', next: '', confirm: '' });
                  setPwMsg({ text: t('admin.profile.password_updated'), ok: true });
                } catch (err: unknown) {
                  setPwMsg({ text: err instanceof Error ? err.message : t('admin.profile.password_failed'), ok: false });
                }
                setPwSaving(false);
              }}
              disabled={pwSaving}
              className="px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60 shadow-lg shadow-yellow-500/10"
            >
              {pwSaving ? t('admin.profile.saving') : t('admin.profile.update_password')}
            </button>
          </div>
        </section>

        {/* ─── Google Account Linking — only shown when no OAuth link exists yet ─── */}
        {!user?.oauthLinked && (
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader
              icon={LinkIcon}
              title={t('auth.oauth.link.button')}
              desc={t('auth.oauth.link-required')}
            />
            <div className="space-y-3">
              {oauthError && (
                <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-xs">
                  <AlertTriangle className="w-4 h-4 flex-shrink-0" /> {oauthError}
                </div>
              )}
              {oauthSuccess && (
                <div className="flex items-center gap-2 p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-green-400 text-xs">
                  <CheckCircle className="w-4 h-4 flex-shrink-0" /> {t('auth.oauth.link.success')}
                </div>
              )}
              <button
                type="button"
                onClick={handleLinkGoogle}
                disabled={oauthLinking}
                className="flex items-center gap-3 px-5 py-2.5 bg-zinc-100 text-zinc-900 text-[10px] font-black uppercase tracking-widest rounded-xl hover:bg-zinc-200 hover:shadow-lg disabled:opacity-50 transition-all border border-zinc-300"
              >
                <svg className="w-4 h-4 flex-shrink-0" viewBox="0 0 24 24">
                  <path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92a5.06 5.06 0 0 1-2.2 3.32v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.1z" fill="#4285F4"/>
                  <path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/>
                  <path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" fill="#FBBC05"/>
                  <path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/>
                </svg>
                {oauthLinking ? t('auth.oauth.link.linking') : t('auth.oauth.link.button')}
              </button>
            </div>
          </section>
        )}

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
