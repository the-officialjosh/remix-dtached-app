import type { Team } from '../../../types';
import React, { useEffect, useRef, useState } from 'react';
import { motion } from 'motion/react';
import { User, Save, CheckCircle, AlertTriangle, Eye, EyeOff, Lock, Camera, Shield, LinkIcon, Shirt } from 'lucide-react';
import { useAuth } from '../../../lib/AuthContext';
import { uploadImage } from '../../../lib/api';
import { api } from '../../../lib/api';
import { uniformsApi, type UniformRequestDto, type UniformStatus } from '../../../lib/api/uniform';
import { formatRole, cn } from '../../../lib/utils';
import { useLanguage } from '../../../lib/LanguageContext';
import { ErrorBanner } from '../../shared/ErrorBanner';

/* ═══════════════════════════════════════════════════════════
 *  Coach Profile Tab — enriched with photo, password, premium feel
 *  Glass-morphism + athletic typography + motion entrance
 * ═══════════════════════════════════════════════════════════ */

/* ── Staggered section wrapper ── */
const Section = ({ children, delay = 0, className = '' }: { children: React.ReactNode; delay?: number; className?: string }) => (
  <motion.section
    initial={{ opacity: 0, y: 16 }}
    animate={{ opacity: 1, y: 0 }}
    transition={{ duration: 0.4, delay, ease: [0.25, 0.46, 0.45, 0.94] }}
    className={cn(
      'relative bg-zinc-900/40 backdrop-blur-xl border border-zinc-800/40 rounded-2xl overflow-hidden',
      className,
    )}
  >
    {/* Subtle top-edge highlight */}
    <div className="absolute inset-x-0 top-0 h-px bg-gradient-to-r from-transparent via-zinc-600/25 to-transparent" />
    {children}
  </motion.section>
);

/* ── Section header — athletic / condensed ── */
const SectionHeader = ({ icon: Icon, title, desc }: { icon: React.ComponentType<{ className?: string }>; title: string; desc: string }) => (
  <div className="flex items-center gap-3 pb-4 border-b border-zinc-800/40">
    <div className="w-9 h-9 rounded-xl bg-yellow-500/10 border border-yellow-500/20 flex items-center justify-center shrink-0">
      <Icon className="w-4 h-4 text-yellow-500" />
    </div>
    <div className="min-w-0">
      <h4 className="text-sm font-black text-white uppercase tracking-tight">{title}</h4>
      <p className="text-[10px] text-zinc-500 mt-0.5 leading-tight">{desc}</p>
    </div>
  </div>
);

/* ── Banners ── */
const SuccessBanner = ({ message }: { message: string }) => (
  <motion.div
    initial={{ opacity: 0, height: 0 }}
    animate={{ opacity: 1, height: 'auto' }}
    className="flex items-center gap-3 p-3 bg-emerald-500/8 rounded-xl border border-emerald-500/15 text-xs text-emerald-400"
  >
    <CheckCircle className="w-4 h-4 shrink-0" /><p>{message}</p>
  </motion.div>
);

/* ── Input field ── */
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
          className={cn(
            'w-full border rounded-xl px-4 py-2.5 text-sm focus:outline-none transition-all duration-200',
            disabled
              ? 'bg-zinc-800/30 border-zinc-700/40 text-zinc-500 cursor-not-allowed'
              : 'bg-zinc-900/60 border-zinc-800/60 text-white focus:border-yellow-500/40 focus:bg-zinc-900/80 focus:ring-1 focus:ring-yellow-500/10',
            isPassword ? 'pr-11' : '',
          )}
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

/* ── Action button ── */
const ActionButton = ({ onClick, disabled, children, type = 'button' }: {
  onClick?: () => void; disabled?: boolean; children: React.ReactNode; type?: 'button' | 'submit';
}) => (
  <button
    type={type}
    onClick={onClick}
    disabled={disabled}
    className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase tracking-wide rounded-xl hover:bg-yellow-400 active:scale-[0.98] transition-all disabled:opacity-50 disabled:pointer-events-none"
  >
    {children}
  </button>
);

/* ── Uniform status label (exhaustive) ── */
function statusLabel(status: UniformStatus, t: (k: string) => string): string {
  switch (status) {
    case 'DRAFT':          return t('uniform.status.draft.title');
    case 'PENDING':        return t('uniform.status.pending.title');
    case 'QUOTED':         return t('uniform.status.quoted.title');
    case 'PAID':           return t('uniform.status.paid.title');
    case 'IN_PRODUCTION':  return t('uniform.status.in_production.title');
    case 'SHIPPED':        return t('uniform.status.shipped.title');
    case 'DELIVERED':      return t('uniform.status.delivered.title');
    case 'CANCELLED':      return t('uniform.status.cancelled.title');
    case 'QUOTE_DECLINED': return t('uniform.status.quote_declined.title');
  }
}

/* ═══════════════════════════════════════════════════════════
 *  Main Component
 * ═══════════════════════════════════════════════════════════ */
export default function CoachProfileTab({ team, onNavigate }: { team: Team | null; onNavigate?: (tab: 'uniforms') => void }) {
  const { user, token, refreshUser, changePassword, linkGoogleAccount } = useAuth();
  const { t } = useLanguage();
  const photoInputRef = useRef<HTMLInputElement>(null);

  /* ── Profile form state ── */
  const [form, setForm] = useState({ firstName: user?.firstName || '', lastName: user?.lastName || '' });
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState('');

  /* ── Photo state ── */
  const [photoPreview, setPhotoPreview] = useState<string | null>(user?.photoUrl || null);
  const [uploading, setUploading] = useState(false);

  /* ── Password state ── */
  const [pw, setPw] = useState({ current: '', new: '', confirm: '' });
  const [pwSaving, setPwSaving] = useState(false);
  const [pwSaved, setPwSaved] = useState(false);
  const [pwError, setPwError] = useState('');

  /* ── Uniform orders state ── */
  const [uniformOrders, setUniformOrders] = useState<UniformRequestDto[] | null>(null);
  const [uniformLoading, setUniformLoading] = useState(false);
  const [ordersError, setOrdersError] = useState(false);

  /* ── OAuth linking state ── */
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
    setForm({ firstName: user?.firstName || '', lastName: user?.lastName || '' });
    setPhotoPreview(user?.photoUrl || null);
  }, [user]);

  useEffect(() => {
    const teamId = team?.id;
    if (!teamId) {
      setUniformOrders(null);
      setOrdersError(false);
      return;
    }
    let cancelled = false;
    setUniformLoading(true);
    setOrdersError(false);
    uniformsApi
      .teamHistory(teamId)
      .then((orders) => {
        if (!cancelled) setUniformOrders(orders);
      })
      .catch((err) => {
        if (cancelled) return;
        console.warn('Failed to load uniform orders:', err instanceof Error ? err.message : err);
        setOrdersError(true);
        setUniformOrders(null);
      })
      .finally(() => {
        if (!cancelled) setUniformLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [team?.id]);

  if (!user) return null;

  const isGoogleUser = user.accountType === 'google';
  const dirty = form.firstName !== (user?.firstName || '') || form.lastName !== (user?.lastName || '') || photoPreview !== (user?.photoUrl || null);

  /* ── Profile save ── */
  const saveProfile = async () => {
    if (!token) return;
    setSaving(true); setSaved(false); setError('');
    try {
      await api.profile.update({
        firstName: form.firstName.trim(),
        lastName: form.lastName.trim(),
        photoUrl: photoPreview || null,
      });
      await refreshUser();
      setSaved(true);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('coach.profile.err_save'));
    } finally {
      setSaving(false);
    }
  };

  /* ── Photo upload ── */
  const handlePhotoUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file || !token) return;
    setUploading(true);
    try {
      const url = await uploadImage(file);
      setPhotoPreview(url);
      setSaved(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : t('coach.profile.err_upload'));
    } finally {
      setUploading(false);
    }
  };

  /* ── Password save ── */
  const savePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setPwSaving(true); setPwSaved(false); setPwError('');
    if (pw.new.length < 8) { setPwSaving(false); setPwError(t('coach.profile.err_min_length')); return; }
    if (pw.new !== pw.confirm) { setPwSaving(false); setPwError(t('coach.profile.err_no_match')); return; }
    try {
      await changePassword(pw.current, pw.new);
      setPw({ current: '', new: '', confirm: '' });
      setPwSaved(true);
    } catch (err: unknown) {
      setPwError(err instanceof Error ? err.message : t('coach.profile.err_update_password'));
    } finally {
      setPwSaving(false);
    }
  };

  const initials = `${(user.firstName || '')[0] || ''}${(user.lastName || '')[0] || ''}`.toUpperCase() || '?';

  const memberSince = user.createdAt
    ? new Date(user.createdAt).toLocaleDateString('en-US', { month: 'long', year: 'numeric' })
    : null;

  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.3 }}
      className="space-y-5 pb-8"
    >
      {/* ════════════════════════ HERO — Photo + Identity ════════════════════════ */}
      <Section delay={0} className="p-0">
        {/* Gradient band behind avatar */}
        <div className="relative h-24 bg-gradient-to-br from-yellow-500/10 via-zinc-900/60 to-zinc-900/80 overflow-hidden">
          <div className="absolute inset-0 bg-[radial-gradient(circle_at_30%_50%,rgba(234,179,8,0.08),transparent_60%)]" />
          {/* Mesh texture */}
          <div className="absolute inset-0 opacity-[0.03]" style={{ backgroundImage: 'url("data:image/svg+xml,%3Csvg width=\'20\' height=\'20\' xmlns=\'http://www.w3.org/2000/svg\'%3E%3Cpath d=\'M0 0h20v20H0z\' fill=\'none\' stroke=\'%23fff\' stroke-width=\'.5\'/%3E%3C/svg%3E")' }} />
        </div>

        <div className="relative px-5 sm:px-6 pb-6 -mt-12">
          <div className="flex flex-col sm:flex-row items-center sm:items-end gap-4">
            {/* Avatar / Photo upload */}
            <button
              type="button"
              onClick={() => photoInputRef.current?.click()}
              disabled={uploading}
              className="group relative w-24 h-24 rounded-2xl border-2 border-zinc-800 bg-zinc-900 overflow-hidden shrink-0 transition-all duration-300 hover:border-yellow-500/40 focus:outline-none focus:ring-2 focus:ring-yellow-500/20 focus:ring-offset-2 focus:ring-offset-zinc-950"
            >
              {photoPreview ? (
                <img src={photoPreview} alt="Profile" className="w-full h-full object-cover" referrerPolicy="no-referrer" />
              ) : (
                <div className="w-full h-full flex items-center justify-center bg-gradient-to-br from-zinc-800 to-zinc-900">
                  <span className="text-2xl font-black text-zinc-500 tracking-tighter">{initials}</span>
                </div>
              )}
              {/* Hover overlay */}
              <div className="absolute inset-0 bg-black/50 opacity-0 group-hover:opacity-100 transition-opacity duration-200 flex items-center justify-center">
                {uploading ? (
                  <div className="w-5 h-5 border-2 border-yellow-500/30 border-t-yellow-500 rounded-full animate-spin" />
                ) : (
                  <Camera className="w-5 h-5 text-white/80" />
                )}
              </div>
            </button>
            <input ref={photoInputRef} type="file" accept="image/*" className="hidden" onChange={handlePhotoUpload} />

            {/* Name + meta */}
            <div className="text-center sm:text-left flex-1 min-w-0 pb-1">
              <h2 className="text-xl font-black text-white tracking-tight leading-tight truncate">
                {user.firstName} {user.lastName}
              </h2>
              <div className="flex flex-wrap items-center justify-center sm:justify-start gap-x-3 gap-y-1 mt-1.5">
                <span className="text-[10px] font-black uppercase tracking-widest text-yellow-500">{formatRole(user.role)}</span>
                {memberSince && (
                  <>
                    <span className="text-zinc-700 text-[8px]">/</span>
                    <span className="text-[10px] text-zinc-500">{t('coach.profile.member_since')} {memberSince}</span>
                  </>
                )}
              </div>
            </div>
          </div>
        </div>
      </Section>

      {/* ════════════════════════ ACCOUNT DETAILS ════════════════════════ */}
      <Section delay={0.08} className="p-5 sm:p-6 space-y-5">
        <SectionHeader icon={User} title={t('coach.profile.account_details')} desc={t('coach.profile.account_details_desc')} />

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <InputField
            label={t('coach.profile.first_name')}
            value={form.firstName}
            onChange={v => { setForm(f => ({ ...f, firstName: v })); setSaved(false); }}
            placeholder={t('coach.profile.first_name_placeholder')}
          />
          <InputField
            label={t('coach.profile.last_name')}
            value={form.lastName}
            onChange={v => { setForm(f => ({ ...f, lastName: v })); setSaved(false); }}
            placeholder={t('coach.profile.last_name_placeholder')}
          />
        </div>

        <InputField label={t('coach.profile.email')} value={user.email || ''} disabled />

        <div className="flex items-center gap-3 px-4 py-3 bg-zinc-800/20 rounded-xl">
          <Shield className="w-4 h-4 text-yellow-500/60 shrink-0" />
          <div className="flex items-center gap-2 text-xs">
            <span className="text-zinc-500 font-medium">{t('coach.profile.role')}</span>
            <span className="text-yellow-500 font-black uppercase tracking-tight text-[11px]">{formatRole(user.role)}</span>
          </div>
        </div>

        {error && <ErrorBanner message={error} />}
        {saved && <SuccessBanner message={t('coach.profile.saved')} />}

        {dirty && (
          <motion.div
            initial={{ opacity: 0, y: 4 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.2 }}
          >
            <ActionButton onClick={saveProfile} disabled={saving}>
              <Save className="w-3.5 h-3.5" />
              {saving ? t('coach.profile.saving') : t('coach.profile.save')}
            </ActionButton>
          </motion.div>
        )}
      </Section>

      {/* ════════════════════════ UNIFORM ORDERS ════════════════════════ */}
      {team?.id && (
        <Section delay={0.12} className="p-5 sm:p-6 space-y-5">
          <SectionHeader icon={Shirt} title={t('uniform.profile.heading')} desc={t('uniform.profile.desc')} />
          {uniformLoading && (
            <div className="flex items-center justify-center py-6">
              <div className="w-5 h-5 border-2 border-yellow-500/30 border-t-yellow-500 rounded-full animate-spin" />
            </div>
          )}
          {!uniformLoading && ordersError && (
            <ErrorBanner message={t('uniform.profile.load_error')} />
          )}
          {!uniformLoading && !ordersError && uniformOrders && uniformOrders.length === 0 && (
            <div className="rounded-xl bg-zinc-800/20 border border-zinc-800/40 px-4 py-5 text-center space-y-3">
              <p className="text-xs text-zinc-400">{t('uniform.profile.empty')}</p>
              {onNavigate && (
                <button
                  type="button"
                  onClick={() => onNavigate('uniforms')}
                  className="inline-flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black text-[11px] font-black uppercase tracking-wide rounded-xl hover:bg-yellow-400 active:scale-[0.98] transition-all"
                >
                  <Shirt className="w-3.5 h-3.5" />
                  {t('uniform.profile.empty_cta')}
                </button>
              )}
            </div>
          )}
          {!uniformLoading && !ordersError && uniformOrders && uniformOrders.length > 0 && (
            <ul className="space-y-2">
              {uniformOrders.map((o) => {
                const amount =
                  o.quoteAmountCents !== null && o.quoteCurrency
                    ? `${(o.quoteAmountCents / 100).toFixed(2)} ${o.quoteCurrency}`
                    : null;
                const submitted = o.submittedAt
                  ? new Date(o.submittedAt).toLocaleDateString()
                  : '\u2013';
                return (
                  <li
                    key={o.id}
                    className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 px-4 py-3 bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl"
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      <span className="text-[10px] font-bold uppercase tracking-widest text-yellow-500 whitespace-nowrap">
                        {statusLabel(o.status, t)}
                      </span>
                      <div className="min-w-0 text-xs">
                        <div className="text-zinc-300 truncate">
                          <span className="text-zinc-500">{t('uniform.profile.row.submitted')}: </span>
                          {submitted}
                        </div>
                      </div>
                    </div>
                    {amount && (
                      <div className="text-xs text-zinc-300 sm:text-right whitespace-nowrap">
                        <span className="text-zinc-500">{t('uniform.profile.row.quote')}: </span>
                        <span className="font-black">{amount}</span>
                      </div>
                    )}
                  </li>
                );
              })}
            </ul>
          )}
        </Section>
      )}

      {/* ════════════════════════ PASSWORD ════════════════════════ */}
      <Section delay={0.16} className="p-5 sm:p-6 space-y-5">
        <SectionHeader icon={Lock} title={t('coach.profile.password_title')} desc={t('coach.profile.password_desc')} />

        {isGoogleUser ? (
          /* Google OAuth users don't have a local password */
          <div className="flex items-center gap-3 px-4 py-4 bg-blue-500/5 border border-blue-500/15 rounded-xl">
            <div className="w-8 h-8 rounded-lg bg-blue-500/10 flex items-center justify-center shrink-0">
              <svg className="w-4 h-4" viewBox="0 0 24 24"><path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92a5.06 5.06 0 0 1-2.2 3.32v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.1z" fill="#4285F4"/><path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/><path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" fill="#FBBC05"/><path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/></svg>
            </div>
            <p className="text-xs text-blue-400/80 leading-relaxed">{t('coach.profile.google_password_note')}</p>
          </div>
        ) : (
          <form onSubmit={savePassword} className="space-y-4">
            <InputField
              label={t('coach.profile.current_password')}
              type="password"
              value={pw.current}
              onChange={v => { setPw(p => ({ ...p, current: v })); setPwSaved(false); }}
              placeholder={t('coach.profile.current_placeholder')}
            />
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <InputField
                label={t('coach.profile.new_password')}
                type="password"
                value={pw.new}
                onChange={v => { setPw(p => ({ ...p, new: v })); setPwSaved(false); }}
                placeholder={t('coach.profile.new_placeholder')}
              />
              <InputField
                label={t('coach.profile.confirm_password')}
                type="password"
                value={pw.confirm}
                onChange={v => { setPw(p => ({ ...p, confirm: v })); setPwSaved(false); }}
                placeholder={t('coach.profile.confirm_placeholder')}
              />
            </div>

            {pwError && <ErrorBanner message={pwError} />}
            {pwSaved && <SuccessBanner message={t('coach.profile.password_updated')} />}

            <ActionButton type="submit" disabled={pwSaving || !pw.current || !pw.new || !pw.confirm}>
              <Lock className="w-3.5 h-3.5" />
              {pwSaving ? t('coach.profile.saving') : t('coach.profile.update_password')}
            </ActionButton>
          </form>
        )}
      </Section>

      {/* ════════════════════════ GOOGLE ACCOUNT LINKING ════════════════════════ */}
      {!user.oauthLinked && (
        <Section delay={0.24} className="p-5 sm:p-6 space-y-5">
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
        </Section>
      )}
    </motion.div>
  );
}
