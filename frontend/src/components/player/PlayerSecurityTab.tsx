import React, { useState } from 'react';
import {
  Lock, AlertTriangle, CheckCircle, KeyRound, Shield, Eye, EyeOff, LinkIcon,
  type LucideIcon,
} from 'lucide-react';
import { cn } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';

import SecuritySettings from '../shared/SecuritySettings';

export default function PlayerSecurityTab() {
  const { changePassword, linkGoogleAccount, linkAppleAccount, user } = useAuth();
  const { t } = useLanguage();

  const appleEnabled = !!import.meta.env.VITE_APPLE_CLIENT_ID;

  const [oauthLinking, setOauthLinking] = useState(false);
  const [oauthSuccess, setOauthSuccess] = useState(false);
  const [oauthError, setOauthError] = useState('');

  const [appleLinking, setAppleLinking] = useState(false);
  const [appleSuccess, setAppleSuccess] = useState(false);
  const [appleError, setAppleError] = useState('');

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

  const handleLinkApple = async () => {
    setAppleLinking(true);
    setAppleSuccess(false);
    setAppleError('');
    try {
      await linkAppleAccount();
      setAppleSuccess(true);
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : String(err);
      // User cancelled — stay silent.
      if (message === 'APPLE_CANCELLED') {
        setAppleLinking(false);
        return;
      }
      const upper = message.toUpperCase();
      const lower = message.toLowerCase();
      // Surface an authentication-level error (e.g. the backend returned 401
      // and AuthContext wiped the session) — treat as session expired.
      if (upper.includes('OAUTH_LINK_EMAIL_MISMATCH') || lower.includes('email')) {
        setAppleError(t('auth.apple.errors.emailMismatch'));
      } else if (upper.includes('OAUTH_LINK_SUBJECT_CONFLICT')) {
        setAppleError(t('auth.apple.errors.subjectConflict'));
      } else if (upper.includes('OAUTH_LINK_ANOTHER_PROVIDER_BOUND') || message.includes('409')) {
        setAppleError(t('auth.apple.errors.providerAlreadyLinked'));
      } else {
        setAppleError(t('auth.apple.errors.generic'));
      }
    } finally {
      setAppleLinking(false);
    }
  };

  const [passwordForm, setPasswordForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordSaved, setPasswordSaved] = useState(false);
  const [passwordError, setPasswordError] = useState('');

  const handlePasswordSave = async () => {
    setPasswordSaving(true);
    setPasswordSaved(false);
    setPasswordError('');

    if (passwordForm.newPassword.length < 8) {
      setPasswordSaving(false);
      setPasswordError(t('player.security.err_min_length'));
      return;
    }
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setPasswordSaving(false);
      setPasswordError(t('player.security.err_no_match'));
      return;
    }

    try {
      await changePassword(passwordForm.currentPassword, passwordForm.newPassword);
      setPasswordForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
      setPasswordSaved(true);
    } catch (err: unknown) {
      setPasswordError(err instanceof Error ? err.message : t('player.security.err_update'));
    } finally {
      setPasswordSaving(false);
    }
  };

  const SectionHeader = ({ icon: Icon, title, desc }: { icon: LucideIcon; title: string; desc: string }) => (
    <div className="flex items-center gap-3 pb-4 border-b border-zinc-800/50">
      <div className="p-2 rounded-xl bg-yellow-500/10 border border-yellow-500/20">
        <Icon className="w-4 h-4 text-yellow-500" />
      </div>
      <div>
        <h4 className="text-sm font-bold text-white uppercase tracking-widest">{title}</h4>
        <p className="text-[10px] text-zinc-500 mt-0.5">{desc}</p>
      </div>
    </div>
  );

  const InputField = ({ label, value, onChange, type = 'text', placeholder }: {
    label: string; value: string; onChange: (v: string) => void; type?: string; placeholder?: string;
  }) => {
    const [showPw, setShowPw] = React.useState(false);
    const isPassword = type === 'password';
    return (
      <div className="space-y-1">
        <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{label}</label>
        <div className="relative">
          <input
            type={isPassword ? (showPw ? 'text' : 'password') : type}
            value={value}
            onChange={e => onChange(e.target.value)}
            placeholder={placeholder}
            className={`w-full bg-zinc-900 border border-zinc-800 rounded-xl py-2.5 px-4 text-sm text-white focus:border-yellow-500 transition-colors ${isPassword ? 'pr-11' : ''}`}
          />
          {isPassword && (
            <button type="button" onClick={() => setShowPw(!showPw)} className="absolute right-3 top-1/2 -translate-y-1/2 text-zinc-500 hover:text-zinc-300 transition-colors">
              {showPw ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>
          )}
        </div>
      </div>
    );
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center gap-3">
        <div className="p-2 rounded-xl bg-yellow-500/10 border border-yellow-500/20">
          <Shield className="w-5 h-5 text-yellow-500" />
        </div>
        <div>
          <h3 className="text-xl font-black text-white uppercase tracking-tighter">{t('player.tab.security')}</h3>
          <p className="text-[10px] text-zinc-600 uppercase tracking-widest font-bold">{t('player.security.subtitle')}</p>
        </div>
      </div>

      {/* Password Change */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={Lock} title={t('player.security.password_title')} desc={t('player.security.password_desc')} />
        <div className="space-y-4">
          <InputField
            label={t('player.security.current_password')}
            type="password"
            value={passwordForm.currentPassword}
            onChange={v => { setPasswordForm(p => ({ ...p, currentPassword: v })); setPasswordSaved(false); }}
            placeholder={t('player.security.current_placeholder')}
          />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField
              label={t('player.security.new_password')}
              type="password"
              value={passwordForm.newPassword}
              onChange={v => { setPasswordForm(p => ({ ...p, newPassword: v })); setPasswordSaved(false); }}
              placeholder={t('player.security.new_placeholder')}
            />
            <InputField
              label={t('player.security.confirm')}
              type="password"
              value={passwordForm.confirmPassword}
              onChange={v => { setPasswordForm(p => ({ ...p, confirmPassword: v })); setPasswordSaved(false); }}
              placeholder={t('player.security.confirm_placeholder')}
            />
          </div>

          {passwordError && (
            <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-xs">
              <AlertTriangle className="w-4 h-4 flex-shrink-0" /> {passwordError}
            </div>
          )}
          {passwordSaved && (
            <div className="flex items-center gap-2 p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-green-400 text-xs">
              <CheckCircle className="w-4 h-4 flex-shrink-0" /> {t('player.security.updated')}
            </div>
          )}

          <button
            type="button"
            onClick={handlePasswordSave}
            disabled={passwordSaving}
            className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-[10px] font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 disabled:opacity-50 transition-all"
          >
            <Lock className="w-3.5 h-3.5" />
            {passwordSaving ? t('player.security.saving') : t('player.security.update_btn')}
          </button>
        </div>
      </section>

      {/* Google Account Linking — only shown when no OAuth link exists yet */}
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

            {appleEnabled && (
              <>
                {appleError && (
                  <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-xs">
                    <AlertTriangle className="w-4 h-4 flex-shrink-0" /> {appleError}
                  </div>
                )}
                {appleSuccess && (
                  <div className="flex items-center gap-2 p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-green-400 text-xs">
                    <CheckCircle className="w-4 h-4 flex-shrink-0" /> {t('auth.apple.link.success')}
                  </div>
                )}
                <button
                  type="button"
                  onClick={handleLinkApple}
                  disabled={appleLinking}
                  className="flex items-center gap-3 px-5 py-2.5 bg-black text-white text-[10px] font-black uppercase tracking-widest rounded-xl hover:bg-zinc-900 hover:shadow-lg disabled:opacity-50 transition-all border border-zinc-700"
                >
                  <svg className="w-4 h-4 flex-shrink-0" viewBox="0 0 384 512" aria-hidden="true" fill="currentColor">
                    <path d="M318.7 268.7c-.2-36.7 16.4-64.4 50-84.8-18.8-26.9-47.2-41.7-84.7-44.6-35.5-2.8-74.3 20.7-88.5 20.7-15 0-49.4-19.7-76.4-19.7C63.3 141.2 4 184.8 4 273.5q0 39.3 14.4 81.2c12.8 36.7 59 126.7 107.2 125.2 25.2-.6 43-17.9 75.8-17.9 31.8 0 48.3 17.9 76.4 17.9 48.6-.7 90.4-82.5 102.6-119.3-65.2-30.7-61.7-90-61.7-91.9zM256.5 110.4c22.3-26.5 20.3-50.6 19.7-59.3-19.8 1.1-42.7 13.4-55.7 28.6-14.3 16.3-22.8 36.4-21 58.9 21.4 1.7 40.9-9.4 57-28.2z" />
                  </svg>
                  {appleLinking ? t('auth.apple.link.linking') : t('auth.apple.link.button')}
                </button>
              </>
            )}
          </div>
        </section>
      )}

      {/* Two-Factor Auth & Passkeys */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={KeyRound} title={t('player.security.two_factor_title')} desc={t('player.security.two_factor_desc')} />
        <SecuritySettings />
      </section>
    </div>
  );
}
