import type { PaymentTier } from "../../types";
import React, { useState, useEffect, useCallback } from 'react';
import { Settings, Shield, UserPlus, Eye, EyeOff, Lock, Globe, Server, Save, AlertCircle, User, CheckCircle, HelpCircle, History, Wrench, type LucideIcon } from 'lucide-react';
import { motion } from 'motion/react';
import { api } from '../../lib/apiService';

import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import SecuritySettings from '../shared/SecuritySettings';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';
import { useToast } from '../../hooks/useToast';
import AuditLogPanel from './AuditLogPanel';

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
        className="relative inline-flex h-6 w-11 items-center rounded-full transition-colors duration-200 focus:outline-none"
        style={{ backgroundColor: value ? '#eab308' : '#3f3f46' }}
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

type SettingsSubTab = 'profile' | 'settings' | 'audit';

export default function AdminSettings() {
  const { t } = useLanguage();
  const { user, token, refreshUser, changePassword } = useAuth();
  const { replayTour, state: onboardingState } = useOnboarding();
  const { showToast, ToastOverlay } = useToast();

  // ─── Sub-tab state ───
  const [subTab, setSubTab] = useState<SettingsSubTab>('profile');

  // ─── Account / Profile ───
  const [profileForm, setProfileForm] = useState({ firstName: '', lastName: '' });
  const [profileSaving, setProfileSaving] = useState(false);
  const [pw, setPw] = useState({ current: '', next: '', confirm: '' });
  const [pwSaving, setPwSaving] = useState(false);
  const [pwMsg, setPwMsg] = useState<{ text: string; ok: boolean } | null>(null);

  useEffect(() => {
    if (user) setProfileForm({ firstName: user.firstName || '', lastName: user.lastName || '' });
  }, [user]);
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
    if (ok) showToast(`${String(key)} ${newVal ? 'enabled' : 'coming soon'}`);
    else showToast('Failed to save', 'error');
  };

  const toggleNav = async (key: keyof typeof navToggles) => {
    const newVal = !navToggles[key];
    setNavToggles(prev => ({ ...prev, [key]: newVal }));
    const ok = await saveSettings({ [`nav.${String(key)}`]: String(newVal) });
    if (ok) showToast(`${String(key)} ${newVal ? 'shown in nav' : 'hidden from nav'}`);
    else showToast('Failed to save', 'error');
  };

  const savePlatformConfig = async () => {
    setSavingPlatform(true);
    const ok = await saveSettings({
      'platform.name': platformConfig.name,
      'platform.contactEmail': platformConfig.contactEmail,
      'platform.timezone': platformConfig.timezone,
      'platform.currency': platformConfig.currency,
    });
    if (ok) showToast('Platform settings saved');
    else showToast('Failed to save', 'error');
    setSavingPlatform(false);
  };

  const toggleRegControl = async (key: keyof typeof regControls) => {
    const newVal = !regControls[key];
    setRegControls(prev => ({ ...prev, [key]: newVal }));
    const ok = await saveSettings({ [`registration.${String(key)}`]: String(newVal) });
    if (ok) showToast(`${String(key)} ${newVal ? 'enabled' : 'disabled'}`);
    else showToast('Failed to save', 'error');
  };

  const inviteAdmin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!inviteEmail.trim()) return;
    setInviting(true);
    try {
      const users: Array<{ email?: string; id?: number }> = await api.admin.getUsers({ search: inviteEmail });
      const match = users.find((u: { email?: string; id?: number }) => u.email?.toLowerCase() === inviteEmail.toLowerCase().trim());
      if (!match) { showToast('User not found — they must register first', 'error'); setInviting(false); return; }
      await api.admin.changeUserRole(match.id!, { role: inviteRole });
      showToast(`${inviteEmail} promoted to ${inviteRole}`);
      setInviteEmail('');
    } catch { showToast('Failed to promote user', 'error'); }
    setInviting(false);
  };

  const SUB_TABS: { key: SettingsSubTab; label: string; icon: LucideIcon }[] = [
    { key: 'profile', label: t('admin.settings.tab_profile'), icon: User },
    { key: 'settings', label: t('admin.settings.tab_settings'), icon: Wrench },
    { key: 'audit', label: t('admin.settings.tab_audit_log'), icon: History },
  ];

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* ═══ Premium Page Header ═══ */}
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
          <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">Platform Settings</h3>
          <p className="text-xs text-zinc-500 mt-0.5">Configure platform behavior, features, and integrations</p>
        </div>
      </motion.div>

      {/* ═══ Sub-tab Bar ═══ */}
      <div className="flex gap-1 bg-zinc-900/60 backdrop-blur-sm p-1.5 rounded-2xl border border-zinc-800/50">
        {SUB_TABS.map(t => (
          <button
            key={t.key}
            onClick={() => setSubTab(t.key)}
            className={`flex items-center gap-1.5 px-4 py-2 rounded-xl text-[10px] font-black uppercase tracking-widest transition-all whitespace-nowrap ${
              subTab === t.key ? 'bg-yellow-500 text-black shadow-lg shadow-yellow-500/20' : 'text-zinc-500 hover:text-white hover:bg-zinc-800/40'
            }`}
          >
            <t.icon className="w-3.5 h-3.5" />
            {t.label}
          </button>
        ))}
      </div>

      {/* ═══ Profile Sub-tab ═══ */}
      {subTab === 'profile' && (
        <motion.div
          key="profile"
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.3 }}
          className="space-y-6"
        >
          {/* ─── My Account ─── */}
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
      )}

      {/* ═══ Configuration Sub-tab ═══ */}
      {subTab === 'settings' && (
        <motion.div
          key="config"
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.3 }}
          className="space-y-6"
        >
          {/* ─── Section 1: Platform Configuration ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Globe} title="Platform Configuration" desc="Core platform identity and preferences" />
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <InputField label="Platform Name" value={platformConfig.name} onChange={v => setPlatformConfig(p => ({ ...p, name: v }))} placeholder="Dtached Football" />
              <InputField label="Contact Email" value={platformConfig.contactEmail} onChange={v => setPlatformConfig(p => ({ ...p, contactEmail: v }))} type="email" placeholder="admin@dtached.com" />
              <div className="space-y-1.5">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">Timezone</label>
                <select value={platformConfig.timezone} onChange={e => setPlatformConfig(p => ({ ...p, timezone: e.target.value }))} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none">
                  <option value="America/Toronto">Eastern (America/Toronto)</option>
                  <option value="America/New_York">Eastern (America/New_York)</option>
                  <option value="America/Chicago">Central (America/Chicago)</option>
                  <option value="America/Denver">Mountain (America/Denver)</option>
                  <option value="America/Los_Angeles">Pacific (America/Los_Angeles)</option>
                  <option value="UTC">UTC</option>
                </select>
              </div>
              <div className="space-y-1.5">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">Currency</label>
                <select value={platformConfig.currency} onChange={e => setPlatformConfig(p => ({ ...p, currency: e.target.value }))} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none">
                  <option value="CAD">CAD -- Canadian Dollar</option>
                  <option value="USD">USD -- US Dollar</option>
                </select>
              </div>
            </div>
            <button onClick={savePlatformConfig} disabled={savingPlatform} className="px-6 py-2.5 bg-yellow-500 text-black font-bold text-xs uppercase rounded-xl hover:bg-yellow-400 disabled:opacity-50 transition-all flex items-center gap-2 shadow-lg shadow-yellow-500/10">
              <Save className="w-3.5 h-3.5" /> {savingPlatform ? 'Saving...' : 'Save Platform Settings'}
            </button>
          </section>

          {/* ─── Section 2: Registration Controls ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Shield} title="Registration & Access" desc="Control who can register and how" />
            <div className="space-y-0">
              <ToggleRow label="Registration Open" desc="Master switch -- disables all new signups when off" value={regControls.open} onToggle={() => toggleRegControl('open')} />
              <ToggleRow label="Player Self-Signup" desc="Allow players to register accounts without an invitation" value={regControls.playerSelfSignup} onToggle={() => toggleRegControl('playerSelfSignup')} />
              <ToggleRow label="Coach Approval Required" desc="New coach applications require admin approval before activation" value={regControls.coachApprovalRequired} onToggle={() => toggleRegControl('coachApprovalRequired')} />
            </div>
          </section>

          {/* ─── Section 3: Feature Visibility ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Eye} title="Feature Visibility" desc="Control which sections are publicly visible" />

            {/* Column headers */}
            <div className="flex items-center gap-4 px-0 pb-2 border-b border-zinc-800/40">
              <span className="flex-1 text-[9px] font-black text-zinc-500 uppercase tracking-widest">Feature</span>
              <span className="w-28 text-center text-[9px] font-black text-zinc-500 uppercase tracking-widest">Show in Nav</span>
              <span className="w-28 text-center text-[9px] font-black text-zinc-500 uppercase tracking-widest">Enable Data</span>
            </div>

            {/* Feature rows with dual toggles */}
            <div className="space-y-0">
              {[
                { label: 'Leaderboard', featureKey: 'leaderboard' as keyof typeof toggles, navKey: 'leaderboard' as keyof typeof navToggles },
                { label: 'Standings', featureKey: 'standings' as keyof typeof toggles, navKey: 'standings' as keyof typeof navToggles },
                { label: 'Schedule', featureKey: 'schedule' as keyof typeof toggles, navKey: 'schedule' as keyof typeof navToggles },
                { label: 'Media Gallery', featureKey: 'mediaGallery' as keyof typeof toggles, navKey: 'media' as keyof typeof navToggles },
                { label: 'Livestream', featureKey: 'livestream' as keyof typeof toggles, navKey: 'livestream' as keyof typeof navToggles },
                { label: 'Events', featureKey: 'events' as keyof typeof toggles, navKey: 'events' as keyof typeof navToggles },
              ].map(row => (
                <div key={row.label} className="flex items-center gap-4 py-3.5 border-b border-zinc-800/30 last:border-b-0">
                  <span className="flex-1 text-sm text-zinc-200 font-medium">{row.label}</span>
                  <div className="w-28 flex justify-center">
                    <button onClick={() => toggleNav(row.navKey)} className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${navToggles[row.navKey] ? 'bg-green-500/10 text-green-400 border border-green-500/20' : 'bg-red-500/10 text-red-400 border border-red-500/20'}`}>
                      {navToggles[row.navKey] ? <><Eye className="w-3 h-3" /> Visible</> : <><EyeOff className="w-3 h-3" /> Hidden</>}
                    </button>
                  </div>
                  <div className="w-28 flex justify-center">
                    <button onClick={() => toggleFeature(row.featureKey)} className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${toggles[row.featureKey] ? 'bg-blue-500/10 text-blue-400 border border-blue-500/20' : 'bg-amber-500/10 text-amber-400 border border-amber-500/20'}`}>
                      {toggles[row.featureKey] ? 'Live' : 'Coming Soon'}
                    </button>
                  </div>
                </div>
              ))}
            </div>

            {/* Tournament toggle -- standalone */}
            <div className="pt-3 border-t border-zinc-800/40">
              <ToggleRow label="7v7 / Flag Toggle" desc="Show the 7v7 / Flag tournament type toggle in the header" value={toggles.tournamentToggle} onToggle={() => toggleFeature('tournamentToggle')} />
            </div>
          </section>

          {/* ─── Section 4: Admin / Staff Invites ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={UserPlus} title="Invite Admin / Staff" desc="Promote existing users to admin or staff roles" />
            <form onSubmit={inviteAdmin} className="flex items-end gap-3">
              <div className="flex-1 space-y-1.5">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">Email</label>
                <input type="email" required value={inviteEmail} onChange={e => setInviteEmail(e.target.value)} placeholder="user@example.com" className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-3 text-sm text-white placeholder-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" />
              </div>
              <div className="space-y-1.5">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider">Role</label>
                <select value={inviteRole} onChange={e => setInviteRole(e.target.value)} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none">
                  <option value="ADMIN">Admin</option>
                  <option value="STAFF">Staff</option>
                </select>
              </div>
              <button type="submit" disabled={inviting} className="px-6 py-3 bg-yellow-500 text-black font-bold text-xs uppercase rounded-xl hover:bg-yellow-400 disabled:opacity-50 transition-all shadow-lg shadow-yellow-500/10">
                {inviting ? 'Promoting...' : 'Promote'}
              </button>
            </form>
            <p className="text-[10px] text-zinc-600 italic">The user must already have an account. Use the Users tab to find and inspect them first.</p>
          </section>

          {/* ─── Section 5: Pricing Tiers ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Lock} title="Pricing Tiers" desc="Set prices for Player Cards (event entry fees are set per-event)" />
            <div className="flex items-center gap-2 bg-blue-500/5 border border-blue-500/20 px-4 py-2.5 rounded-xl text-xs text-blue-400">
              <AlertCircle className="w-4 h-4 shrink-0" />
              Team entry fees are now set per-event in the Events tab. The TEAM_ENTRY tier here only affects legacy payments.
            </div>
            <PricingTiersEditor showToast={showToast} />
          </section>

          {/* ─── Section 6: System Status ─── */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Server} title="System Status" desc="Platform health and integration status" />
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <div className="bg-zinc-900/60 border border-zinc-800/40 rounded-xl p-4 space-y-2">
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">Stripe Payments</p>
                <div className="flex items-center gap-2">
                  <div className={`w-2.5 h-2.5 rounded-full ring-2 ${stripeStatus === 'configured' ? 'bg-green-500 ring-green-500/20' : stripeStatus === 'not_configured' ? 'bg-red-500 ring-red-500/20' : 'bg-yellow-500 ring-yellow-500/20 animate-pulse'}`} />
                  <p className={`text-sm font-bold ${stripeStatus === 'configured' ? 'text-green-400' : stripeStatus === 'not_configured' ? 'text-red-400' : 'text-yellow-500'}`}>
                    {stripeStatus === 'configured' ? 'Connected' : stripeStatus === 'not_configured' ? 'Not Configured' : 'Checking...'}
                  </p>
                </div>
              </div>
              <div className="bg-zinc-900/60 border border-zinc-800/40 rounded-xl p-4 space-y-2">
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">Environment</p>
                <div className="flex items-center gap-2">
                  <div className="w-2.5 h-2.5 rounded-full bg-green-500 ring-2 ring-green-500/20" />
                  <p className="text-sm font-bold text-green-400">Production</p>
                </div>
              </div>
              <div className="bg-zinc-900/60 border border-zinc-800/40 rounded-xl p-4 space-y-2">
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">Roles</p>
                <div className="flex flex-wrap gap-1.5">
                  {['ADMIN', 'STAFF', 'COACH', 'TEAM_MANAGER', 'PLAYER'].map(r => (
                    <span key={r} className="px-2 py-0.5 bg-zinc-800/60 border border-zinc-700/40 rounded-full text-[9px] text-zinc-400 font-bold">{r}</span>
                  ))}
                </div>
              </div>
            </div>
          </section>
        </motion.div>
      )}

      {/* ═══ Audit Log Sub-tab ═══ */}
      {subTab === 'audit' && (
        <motion.div
          key="audit"
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.3 }}
        >
          <AuditLogPanel />
        </motion.div>
      )}
    </div>
  );
}

// ─── Pricing Tiers Editor (extracted component) ───
function PricingTiersEditor({ showToast }: { showToast: (msg: string, type?: 'success' | 'error') => void }) {
  const [tiers, setTiers] = useState<PaymentTier[]>([]);
  const [editing, setEditing] = useState<Record<number, string>>({});
  const [saving, setSaving] = useState<number | null>(null);

  useEffect(() => {
    api.payments.getTiers()
      .then((data: PaymentTier[]) => setTiers(data))
      .catch((err) => { console.warn('Failed to load payment tiers:', err.message); });
  }, []);

  const saveTier = async (tier: PaymentTier) => {
    const dollars = parseFloat(editing[tier.id] ?? (tier.priceCents / 100).toFixed(2));
    if (isNaN(dollars) || dollars < 0) { showToast('Invalid price', 'error'); return; }
    const priceCents = Math.round(dollars * 100);
    setSaving(tier.id);
    try {
      const updated: PaymentTier = await api.admin.updatePricingTier(tier.id, { priceCents });
      setTiers(prev => prev.map(t => t.id === updated.id ? updated : t));
      setEditing(prev => { const n = { ...prev }; delete n[tier.id]; return n; });
      showToast(`${tier.name} updated to $${(priceCents / 100).toFixed(2)}`);
    } catch { showToast('Failed to save', 'error'); }
    setSaving(null);
  };

  if (tiers.length === 0) return <p className="text-sm text-zinc-500 italic">No pricing tiers found.</p>;

  return (
    <div className="space-y-1">
      {tiers.map(tier => {
        const isEditing = tier.id in editing;
        const displayPrice = isEditing ? editing[tier.id] : (tier.priceCents / 100).toFixed(2);
        const isTeamEntry = (tier.name || '').toUpperCase() === 'TEAM_ENTRY';
        return (
          <div key={tier.id} className={`flex items-center justify-between gap-4 py-3.5 px-4 rounded-xl border border-transparent hover:border-zinc-800/40 hover:bg-zinc-800/20 transition-all ${isTeamEntry ? 'opacity-50' : ''}`}>
            <div className="flex-1">
              <p className="text-sm text-white font-bold">{tier.name.replace('_', ' ')}</p>
              <p className="text-[10px] text-zinc-500">{tier.description}{isTeamEntry ? ' (per-event pricing now)' : ''}</p>
            </div>
            <div className="flex items-center gap-2">
              <span className="text-zinc-500 text-sm">$</span>
              <input type="number" step="0.01" min="0" value={displayPrice} onChange={e => setEditing(prev => ({ ...prev, [tier.id]: e.target.value }))} className="w-24 bg-zinc-900/60 border border-zinc-800/60 rounded-lg px-3 py-2 text-sm text-white text-right focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" />
              {isEditing && (
                <button onClick={() => saveTier(tier)} disabled={saving === tier.id} className="px-3 py-2 bg-yellow-500 text-black text-[10px] font-bold uppercase rounded-lg hover:bg-yellow-400 disabled:opacity-50 transition-all shadow-lg shadow-yellow-500/10">
                  {saving === tier.id ? '...' : 'Save'}
                </button>
              )}
            </div>
          </div>
        );
      })}
    </div>
  );
}
