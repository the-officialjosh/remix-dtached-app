import type { PaymentTier } from "../../../types";
import React, { useState, useEffect } from 'react';
import { Settings, Shield, UserPlus, Eye, EyeOff, Lock, Globe, Server, Save, AlertCircle, type LucideIcon } from 'lucide-react';
import { motion } from 'motion/react';
import { api } from '../../../lib/api';

import { useLanguage } from '../../../lib/LanguageContext';
import { useToast } from '../../../hooks/useToast';

/* ─── Reusable sub-components (top-level to avoid re-mount on parent re-render) ─── */

function ToggleRow({ label, desc, value, onToggle }: { label: string; desc?: string; value: boolean; onToggle: () => void }) {
  return (
    <div className="flex items-center justify-between py-3.5 border-b border-zinc-800/30 last:border-b-0">
      <div>
        <span className="text-sm text-zinc-200 font-medium">{label}</span>
        {desc && <p className="text-[10px] text-zinc-500 mt-0.5">{desc}</p>}
      </div>
      <button
        onClick={onToggle}
        className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors duration-200 focus:outline-none ${value ? 'bg-yellow-500' : 'bg-zinc-700'}`}
      >
        <span
          className={`inline-block h-4 w-4 transform rounded-full bg-white shadow-sm transition-transform duration-200 ${value ? 'translate-x-6' : 'translate-x-1'}`}
        />
      </button>
    </div>
  );
}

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

export default function AdminSettings() {
  const { t } = useLanguage();
  const { showToast, ToastOverlay } = useToast();

  // ─── Admin Invite State ───
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState('STAFF');
  const [inviting, setInviting] = useState(false);

  // ─── Feature Toggles (controls data vs "coming soon") ───
  const [toggles, setToggles] = useState({
    leaderboard: true, standings: true, schedule: true,
    mediaGallery: false, livestream: false, events: true,
    tournamentToggle: false,
  });

  // ─── Nav Visibility (controls hide from nav entirely) ───
  const [navToggles, setNavToggles] = useState({
    leaderboard: true, standings: true, schedule: true,
    media: true, livestream: true, events: true,
  });

  // ─── Platform Config ───
  const [platformConfig, setPlatformConfig] = useState({
    name: 'Dtached Football',
    contactEmail: '',
    timezone: 'America/Toronto',
    currency: 'CAD',
  });

  // ─── Registration Controls ───
  const [regControls, setRegControls] = useState({
    open: true,
    playerSelfSignup: true,
    coachApprovalRequired: true,
  });

  // ─── Stripe Status ───
  const [stripeStatus, setStripeStatus] = useState<'loading' | 'configured' | 'not_configured'>('loading');

  // ─── Saving States ───
  const [savingPlatform, setSavingPlatform] = useState(false);
  const [savingReg, setSavingReg] = useState(false);


  // ─── Load all settings on mount ───
  useEffect(() => {
    // Settings
    api.admin.getSettings()
      .then((data: Record<string, string>) => {
        // Feature toggles
        setToggles(prev => ({
          leaderboard: 'feature.leaderboard' in data ? data['feature.leaderboard'] === 'true' : prev.leaderboard,
          standings: 'feature.standings' in data ? data['feature.standings'] === 'true' : prev.standings,
          schedule: 'feature.schedule' in data ? data['feature.schedule'] === 'true' : prev.schedule,
          mediaGallery: 'feature.mediaGallery' in data ? data['feature.mediaGallery'] === 'true' : prev.mediaGallery,
          livestream: 'feature.livestream' in data ? data['feature.livestream'] === 'true' : prev.livestream,
          events: 'feature.events' in data ? data['feature.events'] === 'true' : prev.events,
          tournamentToggle: 'feature.tournamentToggle' in data ? data['feature.tournamentToggle'] === 'true' : prev.tournamentToggle,
        }));
        // Nav visibility toggles
        setNavToggles(prev => ({
          leaderboard: 'nav.leaderboard' in data ? data['nav.leaderboard'] === 'true' : prev.leaderboard,
          standings: 'nav.standings' in data ? data['nav.standings'] === 'true' : prev.standings,
          schedule: 'nav.schedule' in data ? data['nav.schedule'] === 'true' : prev.schedule,
          media: 'nav.media' in data ? data['nav.media'] === 'true' : prev.media,
          livestream: 'nav.livestream' in data ? data['nav.livestream'] === 'true' : prev.livestream,
          events: 'nav.events' in data ? data['nav.events'] === 'true' : prev.events,
        }));
        // Platform config
        setPlatformConfig(prev => ({
          name: data['platform.name'] || prev.name,
          contactEmail: data['platform.contactEmail'] || prev.contactEmail,
          timezone: data['platform.timezone'] || prev.timezone,
          currency: data['platform.currency'] || prev.currency,
        }));
        // Registration controls
        setRegControls(prev => ({
          open: 'registration.open' in data ? data['registration.open'] === 'true' : prev.open,
          playerSelfSignup: 'registration.playerSelfSignup' in data ? data['registration.playerSelfSignup'] === 'true' : prev.playerSelfSignup,
          coachApprovalRequired: 'registration.coachApprovalRequired' in data ? data['registration.coachApprovalRequired'] === 'true' : prev.coachApprovalRequired,
        }));
      }).catch((err) => { console.warn('Failed to load settings:', err.message); });

    // Stripe status
    api.payments.getTiers()
      .then((data: PaymentTier[]) => setStripeStatus(data && Array.isArray(data) && data.length > 0 ? 'configured' : 'not_configured'))
      .catch((err) => { console.warn('Failed to load Stripe tiers:', err.message); setStripeStatus('not_configured'); });
  }, []);

  // ─── Helpers ───
  const saveSettings = async (updates: Record<string, string>) => {
    try {
      await api.admin.updateSettings(updates);
      return true;
    } catch {
      return false;
    }
  };

  const toggleFeature = async (key: keyof typeof toggles) => {
    const newVal = !toggles[key];
    setToggles(prev => ({ ...prev, [key]: newVal }));
    const ok = await saveSettings({ [`feature.${String(key)}`]: String(newVal) });
    if (ok) showToast(`${String(key)} ${newVal ? t('admin.settings.toast_feature_enabled') : t('admin.settings.toast_feature_coming_soon')}`);
    else showToast(t('admin.settings.toast_failed_save'), 'error');
  };

  const toggleNav = async (key: keyof typeof navToggles) => {
    const newVal = !navToggles[key];
    setNavToggles(prev => ({ ...prev, [key]: newVal }));
    const ok = await saveSettings({ [`nav.${String(key)}`]: String(newVal) });
    if (ok) showToast(`${String(key)} ${newVal ? t('admin.settings.toast_nav_shown') : t('admin.settings.toast_nav_hidden')}`);
    else showToast(t('admin.settings.toast_failed_save'), 'error');
  };

  const savePlatformConfig = async () => {
    setSavingPlatform(true);
    const ok = await saveSettings({
      'platform.name': platformConfig.name,
      'platform.contactEmail': platformConfig.contactEmail,
      'platform.timezone': platformConfig.timezone,
      'platform.currency': platformConfig.currency,
    });
    if (ok) showToast(t('admin.settings.toast_platform_saved'));
    else showToast(t('admin.settings.toast_failed_save'), 'error');
    setSavingPlatform(false);
  };

  const toggleRegControl = async (key: keyof typeof regControls) => {
    const newVal = !regControls[key];
    setRegControls(prev => ({ ...prev, [key]: newVal }));
    const ok = await saveSettings({ [`registration.${String(key)}`]: String(newVal) });
    if (ok) showToast(`${String(key)} ${newVal ? t('admin.settings.toast_feature_enabled') : t('admin.settings.toast_feature_disabled')}`);
    else showToast(t('admin.settings.toast_failed_save'), 'error');
  };

  const inviteAdmin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!inviteEmail.trim()) return;
    setInviting(true);
    try {
      const users: Array<{ email?: string; id?: number }> = await api.admin.getUsers({ search: inviteEmail });
      const match = users.find((u: { email?: string; id?: number }) => u.email?.toLowerCase() === inviteEmail.toLowerCase().trim());
      if (!match) { showToast(t('admin.settings.toast_user_not_found'), 'error'); setInviting(false); return; }
      await api.admin.changeUserRole(match.id!, { role: inviteRole });
      showToast(`${inviteEmail} ${t('admin.settings.toast_promoted')} ${inviteRole}`);
      setInviteEmail('');
    } catch { showToast(t('admin.settings.toast_failed_promote'), 'error'); }
    setInviting(false);
  };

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
          <Settings className="w-5 h-5 text-yellow-500" />
        </div>
        <div>
          <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">{t('admin.settings.header')}</h3>
          <p className="text-xs text-zinc-500 mt-0.5">{t('admin.settings.header_desc')}</p>
        </div>
      </motion.div>

      <motion.div
        initial={{ opacity: 0, y: 8 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.3 }}
        className="space-y-6"
      >
          {/* ─── Section 1: Platform Configuration ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Globe} title={t('admin.settings.platform_config')} desc={t('admin.settings.platform_config_desc')} />
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <InputField label={t('admin.settings.platform_name')} value={platformConfig.name} onChange={v => setPlatformConfig(p => ({ ...p, name: v }))} placeholder={t('admin.settings.platform_name_placeholder')} />
              <InputField label={t('admin.settings.contact_email')} value={platformConfig.contactEmail} onChange={v => setPlatformConfig(p => ({ ...p, contactEmail: v }))} type="email" placeholder={t('admin.settings.contact_email_placeholder')} />
              <div className="space-y-1.5">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.settings.timezone')}</label>
                <select value={platformConfig.timezone} onChange={e => setPlatformConfig(p => ({ ...p, timezone: e.target.value }))} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none">
                  <option value="America/Toronto">{t('admin.settings.timezone_eastern_toronto')}</option>
                  <option value="America/New_York">{t('admin.settings.timezone_eastern_newyork')}</option>
                  <option value="America/Chicago">{t('admin.settings.timezone_central')}</option>
                  <option value="America/Denver">{t('admin.settings.timezone_mountain')}</option>
                  <option value="America/Los_Angeles">{t('admin.settings.timezone_pacific')}</option>
                  <option value="UTC">UTC</option>
                </select>
              </div>
              <div className="space-y-1.5">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.settings.currency')}</label>
                <select value={platformConfig.currency} onChange={e => setPlatformConfig(p => ({ ...p, currency: e.target.value }))} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none">
                  <option value="CAD">{t('admin.settings.currency_cad')}</option>
                  <option value="USD">{t('admin.settings.currency_usd')}</option>
                </select>
              </div>
            </div>
            <button onClick={savePlatformConfig} disabled={savingPlatform} className="px-6 py-2.5 bg-yellow-500 text-black font-bold text-xs uppercase rounded-xl hover:bg-yellow-400 disabled:opacity-50 transition-all flex items-center gap-2 shadow-lg shadow-yellow-500/10">
              <Save className="w-3.5 h-3.5" /> {savingPlatform ? t('admin.settings.saving') : t('admin.settings.save_platform')}
            </button>
          </section>

          {/* ─── Section 2: Registration Controls ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Shield} title={t('admin.settings.reg_access')} desc={t('admin.settings.reg_access_desc')} />
            <div className="space-y-0">
              <ToggleRow label={t('admin.settings.reg_open_label')} desc={t('admin.settings.reg_open_desc')} value={regControls.open} onToggle={() => toggleRegControl('open')} />
              <ToggleRow label={t('admin.settings.reg_player_label')} desc={t('admin.settings.reg_player_desc')} value={regControls.playerSelfSignup} onToggle={() => toggleRegControl('playerSelfSignup')} />
              <ToggleRow label={t('admin.settings.reg_coach_label')} desc={t('admin.settings.reg_coach_desc')} value={regControls.coachApprovalRequired} onToggle={() => toggleRegControl('coachApprovalRequired')} />
            </div>
          </section>

          {/* ─── Section 3: Feature Visibility ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Eye} title={t('admin.settings.feature_visibility')} desc={t('admin.settings.feature_visibility_desc')} />

            {/* Column headers */}
            <div className="flex items-center gap-4 px-0 pb-2 border-b border-zinc-800/40">
              <span className="flex-1 text-[9px] font-black text-zinc-500 uppercase tracking-widest">{t('admin.settings.col_feature')}</span>
              <span className="w-28 text-center text-[9px] font-black text-zinc-500 uppercase tracking-widest">{t('admin.settings.col_show_nav')}</span>
              <span className="w-28 text-center text-[9px] font-black text-zinc-500 uppercase tracking-widest">{t('admin.settings.col_enable_data')}</span>
            </div>

            {/* Feature rows with dual toggles */}
            <div className="space-y-0">
              {[
                { label: t('admin.settings.feature_leaderboard'), featureKey: 'leaderboard' as keyof typeof toggles, navKey: 'leaderboard' as keyof typeof navToggles },
                { label: t('admin.settings.feature_standings'), featureKey: 'standings' as keyof typeof toggles, navKey: 'standings' as keyof typeof navToggles },
                { label: t('admin.settings.feature_schedule'), featureKey: 'schedule' as keyof typeof toggles, navKey: 'schedule' as keyof typeof navToggles },
                { label: t('admin.settings.feature_media'), featureKey: 'mediaGallery' as keyof typeof toggles, navKey: 'media' as keyof typeof navToggles },
                { label: t('admin.settings.feature_livestream'), featureKey: 'livestream' as keyof typeof toggles, navKey: 'livestream' as keyof typeof navToggles },
                { label: t('admin.settings.feature_events'), featureKey: 'events' as keyof typeof toggles, navKey: 'events' as keyof typeof navToggles },
              ].map(row => (
                <div key={row.label} className="flex items-center gap-4 py-3.5 border-b border-zinc-800/30 last:border-b-0">
                  <span className="flex-1 text-sm text-zinc-200 font-medium">{row.label}</span>
                  <div className="w-28 flex justify-center">
                    <button onClick={() => toggleNav(row.navKey)} className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${navToggles[row.navKey] ? 'bg-green-500/10 text-green-400 border border-green-500/20' : 'bg-red-500/10 text-red-400 border border-red-500/20'}`}>
                      {navToggles[row.navKey] ? <><Eye className="w-3 h-3" /> {t('admin.settings.visible')}</> : <><EyeOff className="w-3 h-3" /> {t('admin.settings.hidden')}</>}
                    </button>
                  </div>
                  <div className="w-28 flex justify-center">
                    <button onClick={() => toggleFeature(row.featureKey)} className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${toggles[row.featureKey] ? 'bg-blue-500/10 text-blue-400 border border-blue-500/20' : 'bg-amber-500/10 text-amber-400 border border-amber-500/20'}`}>
                      {toggles[row.featureKey] ? t('admin.settings.live') : t('admin.settings.coming_soon')}
                    </button>
                  </div>
                </div>
              ))}
            </div>

            {/* Tournament toggle -- standalone */}
            <div className="pt-3 border-t border-zinc-800/40">
              <ToggleRow label={t('admin.settings.tournament_toggle')} desc={t('admin.settings.tournament_toggle_desc')} value={toggles.tournamentToggle} onToggle={() => toggleFeature('tournamentToggle')} />
            </div>
          </section>

          {/* ─── Section 4: Admin / Staff Invites ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={UserPlus} title={t('admin.settings.invite_admin')} desc={t('admin.settings.invite_admin_desc')} />
            <form onSubmit={inviteAdmin} className="flex items-end gap-3">
              <div className="flex-1 space-y-1.5">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.settings.invite_email')}</label>
                <input type="email" required value={inviteEmail} onChange={e => setInviteEmail(e.target.value)} placeholder={t('admin.settings.invite_email_placeholder')} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-3 text-sm text-white placeholder-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" />
              </div>
              <div className="space-y-1.5">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.settings.invite_role')}</label>
                <select value={inviteRole} onChange={e => setInviteRole(e.target.value)} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none">
                  <option value="ADMIN">{t('admin.settings.role_admin')}</option>
                  <option value="STAFF">{t('admin.settings.role_staff')}</option>
                </select>
              </div>
              <button type="submit" disabled={inviting} className="px-6 py-3 bg-yellow-500 text-black font-bold text-xs uppercase rounded-xl hover:bg-yellow-400 disabled:opacity-50 transition-all shadow-lg shadow-yellow-500/10">
                {inviting ? t('admin.settings.invite_promoting') : t('admin.settings.invite_promote')}
              </button>
            </form>
            <p className="text-[10px] text-zinc-600 italic">{t('admin.settings.invite_hint')}</p>
          </section>

          {/* ─── Section 5: Player Card Pricing ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Lock} title={t('admin.settings.card_pricing')} desc={t('admin.settings.card_pricing_desc')} />
            <PlayerCardPriceEditor showToast={showToast} t={t} />
          </section>

          {/* ─── Section 6: System Status ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Server} title={t('admin.settings.system_status')} desc={t('admin.settings.system_status_desc')} />
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <div className="bg-zinc-900/60 border border-zinc-800/40 rounded-xl p-4 space-y-2">
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.settings.stripe_payments')}</p>
                <div className="flex items-center gap-2">
                  <div className={`w-2.5 h-2.5 rounded-full ring-2 ${stripeStatus === 'configured' ? 'bg-green-500 ring-green-500/20' : stripeStatus === 'not_configured' ? 'bg-red-500 ring-red-500/20' : 'bg-yellow-500 ring-yellow-500/20 animate-pulse'}`} />
                  <p className={`text-sm font-bold ${stripeStatus === 'configured' ? 'text-green-400' : stripeStatus === 'not_configured' ? 'text-red-400' : 'text-yellow-500'}`}>
                    {stripeStatus === 'configured' ? t('admin.settings.stripe_connected') : stripeStatus === 'not_configured' ? t('admin.settings.stripe_not_configured') : t('admin.settings.stripe_checking')}
                  </p>
                </div>
              </div>
              <div className="bg-zinc-900/60 border border-zinc-800/40 rounded-xl p-4 space-y-2">
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.settings.environment')}</p>
                <div className="flex items-center gap-2">
                  <div className="w-2.5 h-2.5 rounded-full bg-green-500 ring-2 ring-green-500/20" />
                  <p className="text-sm font-bold text-green-400">{t('admin.settings.production')}</p>
                </div>
              </div>
              <div className="bg-zinc-900/60 border border-zinc-800/40 rounded-xl p-4 space-y-2">
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.settings.roles_label')}</p>
                <div className="flex flex-wrap gap-1.5">
                  {['ADMIN', 'STAFF', 'COACH', 'TEAM_MANAGER', 'PLAYER'].map(r => (
                    <span key={r} className="px-2 py-0.5 bg-zinc-800/60 border border-zinc-700/40 rounded-full text-[9px] text-zinc-400 font-bold">{r}</span>
                  ))}
                </div>
              </div>
            </div>
          </section>
      </motion.div>
    </div>
  );
}

// ─── Player Card Price Editor (simplified — only PLAYER_CARD tier remains) ───
function PlayerCardPriceEditor({ showToast, t }: { showToast: (msg: string, type?: 'success' | 'error') => void; t: (key: string) => string }) {
  const [tier, setTier] = useState<PaymentTier | null>(null);
  const [editPrice, setEditPrice] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    api.payments.getTiers()
      .then((data: PaymentTier[]) => {
        const pc = data.find((tier: PaymentTier) => (tier.name || '').toUpperCase() === 'PLAYER_CARD');
        if (pc) setTier(pc);
      })
      .catch((err) => { console.warn('Failed to load payment tiers:', err.message); });
  }, []);

  const save = async () => {
    if (!tier) return;
    const dollars = parseFloat(editPrice ?? (tier.priceCents / 100).toFixed(2));
    if (isNaN(dollars) || dollars < 0) { showToast(t('admin.settings.invalid_price'), 'error'); return; }
    const priceCents = Math.round(dollars * 100);
    setSaving(true);
    try {
      const updated: PaymentTier = await api.admin.updatePricingTier(tier.id, { priceCents });
      setTier(updated);
      setEditPrice(null);
      showToast(`${t('admin.settings.toast_card_updated')} $${(priceCents / 100).toFixed(2)}`);
    } catch { showToast(t('admin.settings.toast_failed_save'), 'error'); }
    setSaving(false);
  };

  if (!tier) return <p className="text-sm text-zinc-500 italic">{t('admin.settings.card_none')}</p>;

  const displayPrice = editPrice ?? (tier.priceCents / 100).toFixed(2);
  const isEditing = editPrice !== null;

  return (
    <div className="flex items-center justify-between gap-4 py-3.5 px-4 rounded-xl border border-transparent hover:border-zinc-800/40 hover:bg-zinc-800/20 transition-all">
      <div className="flex-1">
        <p className="text-sm text-white font-bold">{t('admin.settings.card_name')}</p>
        <p className="text-[10px] text-zinc-500">{tier.description}</p>
      </div>
      <div className="flex items-center gap-2">
        <span className="text-zinc-500 text-sm">$</span>
        <input type="number" step="0.01" min="0" value={displayPrice} onChange={e => setEditPrice(e.target.value)} className="w-24 bg-zinc-900/60 border border-zinc-800/60 rounded-lg px-3 py-2 text-sm text-white text-right focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" />
        {isEditing && (
          <button onClick={save} disabled={saving} className="px-3 py-2 bg-yellow-500 text-black text-[10px] font-bold uppercase rounded-lg hover:bg-yellow-400 disabled:opacity-50 transition-all shadow-lg shadow-yellow-500/10">
            {saving ? '...' : t('admin.settings.save')}
          </button>
        )}
      </div>
    </div>
  );
}
