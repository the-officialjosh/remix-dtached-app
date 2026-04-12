import type { Team } from '../../../types';
import React, { useEffect, useState } from 'react';
import { motion } from 'motion/react';
import { User, Save, CheckCircle, AlertTriangle, Eye, EyeOff } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { useAuth } from '../../../lib/AuthContext';
import { API_URL as API } from '../../../lib/api';
import { formatRole } from '../../../lib/utils';
import { useLanguage } from '../../../lib/LanguageContext';

/* ---- Shared UI (same style as SettingsTab) ---- */
const SectionHeader = ({ icon: Icon, title, desc }: { icon: LucideIcon; title: string; desc: string }) => (
  <div className="flex items-center gap-3 pb-3 border-b border-zinc-800/50">
    <div className="w-8 h-8 rounded-xl bg-yellow-500/10 border border-yellow-500/20 flex items-center justify-center">
      <Icon className="w-4 h-4 text-yellow-500" />
    </div>
    <div>
      <h4 className="text-sm font-black text-white uppercase tracking-tighter">{title}</h4>
      <p className="text-[10px] text-zinc-500 mt-0.5">{desc}</p>
    </div>
  </div>
);

const SuccessBanner = ({ message }: { message: string }) => (
  <div className="flex items-center gap-3 p-3 bg-green-500/10 rounded-xl border border-green-500/20 text-xs text-green-400">
    <CheckCircle className="w-4 h-4 shrink-0" /><p>{message}</p>
  </div>
);

const ErrorBanner = ({ message }: { message: string }) => (
  <div className="flex items-center gap-3 p-3 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
    <AlertTriangle className="w-4 h-4 shrink-0" /><p>{message}</p>
  </div>
);

const InputField = ({ label, value, onChange, type = 'text', placeholder, disabled = false }: {
  label: string; value: string; onChange?: (v: string) => void; type?: string; placeholder?: string; disabled?: boolean;
}) => {
  const [showPw, setShowPw] = React.useState(false);
  const isPassword = type === 'password';
  return (
    <div className="space-y-1.5">
      <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest block">{label}</label>
      <div className="relative">
        <input
          type={isPassword ? (showPw ? 'text' : 'password') : type}
          value={value}
          onChange={onChange ? e => onChange(e.target.value) : undefined}
          placeholder={placeholder}
          disabled={disabled}
          className={`w-full border rounded-xl px-4 py-2.5 text-sm focus:outline-none transition-colors ${disabled ? 'bg-zinc-800/50 border-zinc-700/50 text-zinc-500 cursor-not-allowed' : 'bg-zinc-900 border-zinc-800 text-white focus:border-yellow-500/50'} ${isPassword ? 'pr-11' : ''}`}
        />
        {isPassword && !disabled && (
          <button type="button" onClick={() => setShowPw(!showPw)} className="absolute right-3 top-1/2 -translate-y-1/2 text-zinc-500 hover:text-zinc-300 transition-colors">
            {showPw ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
          </button>
        )}
      </div>
    </div>
  );
};

/* ---- Profile Tab (personal info only) ---- */
export default function CoachProfileTab({ team: _team }: { team: Team | null }) {
  const { user, token, refreshUser } = useAuth();
  const { t } = useLanguage();

  const [form, setForm] = useState({ firstName: user?.firstName || '', lastName: user?.lastName || '' });
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    setForm({ firstName: user?.firstName || '', lastName: user?.lastName || '' });
  }, [user]);

  if (!user) return null;

  const dirty = form.firstName !== (user?.firstName || '') || form.lastName !== (user?.lastName || '');

  const saveProfile = async () => {
    if (!token) return;
    setSaving(true); setSaved(false); setError('');
    try {
      const res = await fetch(`${API}/my/profile`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ firstName: form.firstName.trim(), lastName: form.lastName.trim() }),
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || 'Failed to save profile');
      }
      await refreshUser();
      setSaved(true);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save profile');
    } finally {
      setSaving(false);
    }
  };

  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3 }}
      className="space-y-6"
    >
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={User} title={t('coach.settings.profile_title')} desc={t('coach.settings.profile_desc')} />
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <InputField label={t('coach.profile.first_name')} value={form.firstName} onChange={v => { setForm(f => ({ ...f, firstName: v })); setSaved(false); }} placeholder="First name" />
          <InputField label={t('coach.profile.last_name')} value={form.lastName} onChange={v => { setForm(f => ({ ...f, lastName: v })); setSaved(false); }} placeholder="Last name" />
        </div>
        <InputField label={t('coach.profile.email')} value={user?.email || ''} disabled />
        <div className="flex items-center gap-2 text-xs text-zinc-500">
          <span className="text-[9px] font-black uppercase tracking-widest text-zinc-600">{t('coach.profile.role')}</span>
          <span className="text-yellow-500 font-bold">{formatRole(user?.role)}</span>
        </div>
        {error && <ErrorBanner message={error} />}
        {saved && <SuccessBanner message={t('coach.profile.saved')} />}
        {dirty && (
          <button onClick={saveProfile} disabled={saving} className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60">
            <Save className="w-3.5 h-3.5" /> {saving ? t('coach.profile.saving') : t('coach.profile.save')}
          </button>
        )}
      </section>
    </motion.div>
  );
}
