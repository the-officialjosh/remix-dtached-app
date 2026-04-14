import React, { useState } from 'react';
import {
  Lock, AlertTriangle, CheckCircle, KeyRound, Shield, Eye, EyeOff,
  type LucideIcon,
} from 'lucide-react';
import { cn } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';

import SecuritySettings from '../shared/SecuritySettings';

export default function PlayerSecurityTab() {
  const { changePassword } = useAuth();
  const { t } = useLanguage();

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

      {/* Two-Factor Auth & Passkeys */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={KeyRound} title={t('player.security.two_factor_title')} desc={t('player.security.two_factor_desc')} />
        <SecuritySettings />
      </section>
    </div>
  );
}
