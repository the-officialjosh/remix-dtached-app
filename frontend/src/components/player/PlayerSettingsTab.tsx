import React, { useState, useEffect, useRef } from 'react';
import type { Player, Team } from '../../types';
import { Camera, Save, User, Mail, MapPin, Ruler, Weight, Hash, Settings, Shield, AlertTriangle, CheckCircle, Lock, Bell, Users, Calendar, Sparkles, FileSignature, Video, KeyRound, Download, type LucideIcon } from 'lucide-react';
import { cn, formatRole } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API, uploadImage } from '../../lib/api';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';

import SecuritySettings from '../shared/SecuritySettings';
import DigitalPlayerCard from './DigitalPlayerCard';
import html2canvas from 'html2canvas';

const POSITIONS = ['QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'P', 'ATH'];

type SettingsSection = 'profile' | 'security' | 'preferences';

const SETTINGS_TABS: { key: SettingsSection; label: string; icon: LucideIcon }[] = [
  { key: 'profile', label: 'Profile', icon: User },
  { key: 'security', label: 'Security', icon: Lock },
  { key: 'preferences', label: 'Preferences', icon: Settings },
];

export interface PlayerSettingsTabProps {
  player: Player;
  token: string | null;
  teamDetails?: Team | null;
  onRefresh: () => void;
  onNavigate: (tab: string) => void;
}

export default function PlayerSettingsTab({ player, token, teamDetails, onRefresh, onNavigate }: PlayerSettingsTabProps) {
  const { user, refreshUser, changePassword } = useAuth();
  const { t } = useLanguage();
  const { replayTour, state: onboardingState } = useOnboarding();
  const [section, setSection] = useState<SettingsSection>('profile');
  const [form, setForm] = useState({
    firstName: player?.firstName || user?.firstName || '',
    lastName: player?.lastName || user?.lastName || '',
    position: player?.position || '',
    height: player?.height || '',
    weight: player?.weight || '',
    city: player?.city || '',
    province: player?.provinceState || player?.province || '',
    jerseyNumber: player?.number?.toString() || player?.jerseyNumber?.toString() || '',
    bio: player?.bio || '',
    dob: player?.dob || '',
    gender: player?.gender || '',
    videoUrl: player?.videoUrl || '',
    notifyEventEligibility: user?.notifyEventEligibility ?? true,
    notifyRosterLocks: user?.notifyRosterLocks ?? true,
  });
  const [photoPreview, setPhotoPreview] = useState<string | null>(player?.photo || player?.photoUrl || user?.photoUrl || null);
  const [playerPhotoPreview, setPlayerPhotoPreview] = useState<string | null>(player?.playerPhotoUrl || null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState('');
  const [passwordForm, setPasswordForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordSaved, setPasswordSaved] = useState(false);
  const [passwordError, setPasswordError] = useState('');
  const [downloading, setDownloading] = useState(false);
  const cardDownloadRef = useRef<HTMLDivElement>(null);

  const handleDownloadCard = async () => {
    if (!cardDownloadRef.current) return;
    setDownloading(true);
    try {
      const canvas = await html2canvas(cardDownloadRef.current, {
        backgroundColor: '#000',
        scale: 2,
        useCORS: true,
      });
      const link = document.createElement('a');
      link.download = `${player.firstName || 'player'}-${player.lastName || 'card'}-dtached.png`;
      link.href = canvas.toDataURL('image/png');
      link.click();
    } catch (err) {
      console.warn('Card download failed:', err);
      setError(t('player.download_failed') || 'Failed to download card.');
    } finally {
      setDownloading(false);
    }
  };

  useEffect(() => {
    setForm({
      firstName: player?.firstName || user?.firstName || '',
      lastName: player?.lastName || user?.lastName || '',
      position: player?.position || '',
      height: player?.height || '',
      weight: player?.weight || '',
      city: player?.city || '',
      province: player?.provinceState || player?.province || '',
      jerseyNumber: player?.number?.toString() || player?.jerseyNumber?.toString() || '',
      bio: player?.bio || '',
      dob: player?.dob || '',
      gender: player?.gender || '',
      videoUrl: player?.videoUrl || '',
      notifyEventEligibility: user?.notifyEventEligibility ?? true,
      notifyRosterLocks: user?.notifyRosterLocks ?? true,
    });
    setPhotoPreview(player?.photo || player?.photoUrl || user?.photoUrl || null);
    setPlayerPhotoPreview(player?.playerPhotoUrl || player?.playerPhotoUrl || null);
  }, [player, user]);

  const update = (field: string, value: string) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    setSaved(false);
  };

  const updateToggle = (field: 'notifyEventEligibility' | 'notifyRosterLocks', value: boolean) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    setSaved(false);
  };

  const handlePhotoChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      try {
        const url = await uploadImage(file);
        setPhotoPreview(url);
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : 'Failed to upload photo');
      }
    }
  };

  const handlePlayerPhotoChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      try {
        const url = await uploadImage(file);
        setPlayerPhotoPreview(url);
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : 'Failed to upload player photo');
      }
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSaving(true);
    try {
      const res = await fetch(`${API}/my/profile`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          firstName: form.firstName,
          lastName: form.lastName,
          position: form.position || null,
          height: form.height || null,
          weight: form.weight || null,
          city: form.city || null,
          province: form.province || null,
          jerseyNumber: form.jerseyNumber ? parseInt(form.jerseyNumber) : null,
          photoUrl: photoPreview || null,
          playerPhotoUrl: playerPhotoPreview || null,
          videoUrl: form.videoUrl || null,
          dob: form.dob || null,
          gender: form.gender || null,
          bio: form.bio || null,
          notifyEventEligibility: form.notifyEventEligibility,
          notifyRosterLocks: form.notifyRosterLocks,
        }),
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || 'Failed to save profile');
      }
      setSaved(true);
      await refreshUser();
      onRefresh();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save profile');
    } finally {
      setSaving(false);
    }
  };

  const handlePasswordSave = async () => {
    setPasswordSaving(true);
    setPasswordSaved(false);
    setPasswordError('');

    if (passwordForm.newPassword.length < 8) {
      setPasswordSaving(false);
      setPasswordError('New password must be at least 8 characters.');
      return;
    }
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setPasswordSaving(false);
      setPasswordError('New password and confirmation do not match.');
      return;
    }

    try {
      await changePassword(passwordForm.currentPassword, passwordForm.newPassword);
      setPasswordForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
      setPasswordSaved(true);
    } catch (err: unknown) {
      setPasswordError(err instanceof Error ? err.message : 'Failed to update password');
    } finally {
      setPasswordSaving(false);
    }
  };

  // --- Reusable Components (upgraded to match admin style) ---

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

  const InputField = ({ label, value, onChange, type = 'text', placeholder, icon: Icon, disabled }: {
    label: string; value: string; onChange: (v: string) => void; type?: string; placeholder?: string; icon?: LucideIcon; disabled?: boolean;
  }) => (
    <div className="space-y-1">
      <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{label}</label>
      <div className="relative">
        {Icon && <Icon className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />}
        <input
          type={type}
          value={value}
          onChange={e => onChange(e.target.value)}
          placeholder={placeholder}
          disabled={disabled}
          className={cn(
            "w-full bg-zinc-900 border border-zinc-800 rounded-xl py-2.5 text-sm text-white focus:border-yellow-500 transition-colors",
            Icon ? "pl-11 pr-4" : "px-4",
            disabled && "text-zinc-500 cursor-not-allowed bg-zinc-800/50 border-zinc-700/50"
          )}
        />
      </div>
    </div>
  );

  return (
    <div className="space-y-6">
      {/* Header + Sub-tab bar */}
      <div className="space-y-4">
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-xl bg-yellow-500/10 border border-yellow-500/20">
            <Settings className="w-5 h-5 text-yellow-500" />
          </div>
          <div>
            <h3 className="text-xl font-black text-white uppercase tracking-tighter">Profile Settings</h3>
            <p className="text-[10px] text-zinc-600 uppercase tracking-widest font-bold">Manage your profile, security & preferences</p>
          </div>
        </div>

        {/* Pill-style sub-tab bar */}
        <div className="overflow-x-auto scrollbar-none">
          <div className="flex gap-1.5 bg-zinc-900/60 backdrop-blur-sm p-1.5 rounded-2xl border border-zinc-800/50 flex-nowrap whitespace-nowrap">
            {SETTINGS_TABS.map(tab => (
              <button
                key={tab.key}
                type="button"
                onClick={() => setSection(tab.key)}
                className={cn(
                  "relative flex items-center gap-2 px-4 py-2.5 text-[10px] font-bold uppercase tracking-wider rounded-xl transition-all duration-200",
                  section === tab.key
                    ? 'bg-yellow-500 text-black shadow-lg shadow-yellow-500/20'
                    : 'text-zinc-500 hover:text-white hover:bg-zinc-800/60'
                )}
              >
                <tab.icon className="w-3.5 h-3.5" />
                {tab.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      {/* ==================== PROFILE TAB ==================== */}
      {section === 'profile' && (
        <form onSubmit={handleSave} className="space-y-6">

          {/* Photos */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Camera} title="Photos" desc="Profile picture and player card photo" />
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              {/* Profile Photo */}
              <div className="space-y-3">
                <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Profile Picture</p>
                <div className="flex items-center gap-4">
                  <div className="relative group">
                    <div className="w-20 h-20 rounded-2xl bg-zinc-800 border-2 border-dashed border-zinc-700 flex items-center justify-center overflow-hidden">
                      {photoPreview ? (
                        <img src={photoPreview} alt="Profile" className="w-full h-full object-cover" />
                      ) : (
                        <span className="text-xl font-black text-yellow-500/40">
                          {user?.firstName?.[0]}{user?.lastName?.[0]}
                        </span>
                      )}
                    </div>
                    <input type="file" accept="image/*" onChange={handlePhotoChange} className="absolute inset-0 opacity-0 cursor-pointer" />
                    <div className="absolute inset-0 bg-black/50 rounded-2xl flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none">
                      <Camera className="w-5 h-5 text-white" />
                    </div>
                  </div>
                  <div>
                    <p className="text-sm font-bold text-white">Account avatar</p>
                    <p className="text-[10px] text-zinc-600 mt-0.5">Used across the platform</p>
                  </div>
                </div>
              </div>

              {/* Player Photo */}
              <div className="space-y-3">
                <div className="flex items-center gap-2">
                  <p className="text-[10px] text-yellow-500 uppercase font-bold tracking-widest">Player Card Photo</p>
                  <span className="px-1.5 py-0.5 bg-yellow-500/10 text-yellow-500 text-[8px] font-black uppercase rounded tracking-widest border border-yellow-500/20">Card</span>
                </div>
                <div className="flex items-center gap-4">
                  <div className="relative group">
                    <div className="w-20 h-28 rounded-2xl bg-zinc-800 border-2 border-dashed border-yellow-500/30 flex items-center justify-center overflow-hidden">
                      {playerPhotoPreview ? (
                        <img src={playerPhotoPreview} alt="Player" className="w-full h-full object-cover" />
                      ) : (
                        <div className="flex flex-col items-center text-zinc-600">
                          <Camera className="w-5 h-5" />
                        </div>
                      )}
                    </div>
                    <input type="file" accept="image/*" onChange={handlePlayerPhotoChange} className="absolute inset-0 opacity-0 cursor-pointer" />
                    <div className="absolute inset-0 bg-black/50 rounded-2xl flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none">
                      <Camera className="w-5 h-5 text-white" />
                    </div>
                  </div>
                  <div>
                    <p className="text-sm font-bold text-white">Action shot</p>
                    <p className="text-[10px] text-zinc-600 mt-0.5">Appears on your Digital Player Card. Portrait recommended.</p>
                  </div>
                </div>
              </div>
            </div>

            {/* Save reminder when photos changed */}
            {((photoPreview !== (player?.photo || player?.photoUrl || user?.photoUrl || null)) ||
              (playerPhotoPreview !== (player?.playerPhotoUrl || null))) && (
              <div className="flex items-center gap-3 p-3 bg-amber-500/10 rounded-xl border border-amber-500/20 text-xs text-amber-400">
                <AlertTriangle className="w-4 h-4 shrink-0" />
                <p>Photo uploaded — hit <span className="font-black">Save Profile</span> to apply.</p>
              </div>
            )}
          </section>

          {/* My Account */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={User} title="My Account" desc="Your profile and account details" />
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <InputField label="Email" value={user?.email || ''} onChange={() => {}} icon={Mail} disabled />
              <InputField label="Role" value={formatRole(user?.role)} onChange={() => {}} icon={Shield} disabled />
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <InputField label="First Name" value={form.firstName} onChange={v => update('firstName', v)} icon={User} placeholder="First name" />
              <InputField label="Last Name" value={form.lastName} onChange={v => update('lastName', v)} placeholder="Last name" />
            </div>
          </section>

          {/* Personal Info */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={MapPin} title="Personal Info" desc="Location and demographic details" />
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <InputField label="City" value={form.city} onChange={v => update('city', v)} icon={MapPin} placeholder="e.g. Toronto" />
              <InputField label="Prov / State" value={form.province} onChange={v => update('province', v)} placeholder="e.g. ON" />
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div className="space-y-1">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Date of Birth</label>
                <div className="relative">
                  <Calendar className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                  <input
                    type="date"
                    value={form.dob}
                    onChange={(e) => update('dob', e.target.value)}
                    className="w-full pl-11 pr-4 py-2.5 bg-zinc-900 border border-zinc-800 rounded-xl text-white text-sm focus:border-yellow-500 transition-colors"
                  />
                </div>
              </div>
              <div className="space-y-1">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Gender</label>
                <div className="flex gap-2">
                  {['Boy', 'Girl'].map((g) => (
                    <button
                      key={g}
                      type="button"
                      onClick={() => update('gender', g)}
                      className={cn(
                        'flex-1 py-2.5 rounded-xl text-xs font-bold uppercase tracking-wider transition-all flex items-center justify-center gap-1.5',
                        form.gender === g
                          ? 'bg-yellow-500/10 border border-yellow-500/50 text-yellow-500 shadow-sm shadow-yellow-500/10'
                          : 'bg-zinc-900 border border-zinc-800 text-zinc-400 hover:border-zinc-600 hover:text-zinc-300'
                      )}
                    >
                      <Users className="w-3 h-3" />
                      {g}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </section>

          {/* Player Details */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Shield} title="Player Details" desc="Position, stats, and football profile" />

            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Position</label>
              <div className="flex flex-wrap gap-1.5">
                {POSITIONS.map((pos) => (
                  <button
                    key={pos}
                    type="button"
                    onClick={() => update('position', pos)}
                    className={cn(
                      'px-3.5 py-2 rounded-xl text-[10px] font-bold uppercase tracking-wider border transition-all duration-200',
                      form.position === pos
                        ? 'bg-yellow-500/10 border-yellow-500/50 text-yellow-500 shadow-sm shadow-yellow-500/10'
                        : 'bg-zinc-900 border-zinc-800 text-zinc-400 hover:border-zinc-600 hover:text-zinc-300'
                    )}
                  >
                    {pos}
                  </button>
                ))}
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div className="space-y-1">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Height</label>
                <div className="relative">
                  <Ruler className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                  <select value={form.height} onChange={e => update('height', e.target.value)} className={cn("w-full bg-zinc-900 border border-zinc-800 rounded-xl py-2.5 text-sm pl-11 pr-4 focus:border-yellow-500 transition-colors", form.height ? 'text-white' : 'text-zinc-500')}>
                    <option value="" disabled>Select height</option>
                    {Array.from({ length: 37 }, (_, i) => { const feet = Math.floor((i + 48) / 12); const inches = (i + 48) % 12; const val = `${feet}'${inches}"`; return <option key={val} value={val}>{val}</option>; })}
                  </select>
                </div>
              </div>
              <div className="space-y-1">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Weight</label>
                <div className="relative">
                  <Weight className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                  <select value={form.weight} onChange={e => update('weight', e.target.value)} className={cn("w-full bg-zinc-900 border border-zinc-800 rounded-xl py-2.5 text-sm pl-11 pr-4 focus:border-yellow-500 transition-colors", form.weight ? 'text-white' : 'text-zinc-500')}>
                    <option value="" disabled>Select weight</option>
                    {Array.from({ length: 55 }, (_, i) => { const lbs = 80 + i * 5; const val = `${lbs} lbs`; return <option key={val} value={val}>{val}</option>; })}
                  </select>
                </div>
              </div>
              <InputField label="Jersey #" value={form.jerseyNumber} onChange={v => update('jerseyNumber', v)} icon={Hash} placeholder="7" type="number" />
            </div>

            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Bio</label>
              <textarea
                value={form.bio}
                onChange={(e) => update('bio', e.target.value)}
                rows={3}
                className="w-full px-4 py-2.5 bg-zinc-900 border border-zinc-800 rounded-xl text-white text-sm placeholder-zinc-600 focus:border-yellow-500 transition-colors resize-none"
                placeholder="Tell us about yourself..."
              />
            </div>
          </section>

          {/* Highlight Video */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Video} title="Highlight Video" desc="Share film with coaches and scouts" />
            <InputField
              label="Video URL"
              value={form.videoUrl}
              onChange={v => update('videoUrl', v)}
              placeholder="https://youtube.com/watch?v=... or drive.google.com/..."
              type="url"
            />
            {form.videoUrl && (
              <p className="text-[10px] text-green-400 font-bold uppercase tracking-widest">Video link saved</p>
            )}
          </section>

          {/* Profile status messages */}
          {error && (
            <div className="flex items-center gap-2 px-4 py-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-sm">
              <AlertTriangle className="w-4 h-4 flex-shrink-0" />
              {error}
            </div>
          )}
          {saved && (
            <div className="flex items-center gap-2 px-4 py-3 bg-green-500/10 border border-green-500/20 rounded-xl text-green-400 text-sm">
              <CheckCircle className="w-4 h-4 flex-shrink-0" />
              Profile saved successfully!
            </div>
          )}

          {/* Save Profile button */}
          <button
            type="submit"
            disabled={saving}
            className="w-full py-4 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
          >
            <Save className="w-4 h-4" />
            {saving ? 'Saving...' : 'Save Profile'}
          </button>
        </form>
      )}

      {/* ==================== SECURITY TAB ==================== */}
      {section === 'security' && (
        <div className="space-y-6">

          {/* Password Change */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Lock} title="Password" desc="Update your account password" />
            <div className="space-y-4">
              <InputField
                label="Current Password"
                type="password"
                value={passwordForm.currentPassword}
                onChange={v => { setPasswordForm(p => ({ ...p, currentPassword: v })); setPasswordSaved(false); }}
                placeholder="Enter current password"
              />
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <InputField
                  label="New Password"
                  type="password"
                  value={passwordForm.newPassword}
                  onChange={v => { setPasswordForm(p => ({ ...p, newPassword: v })); setPasswordSaved(false); }}
                  placeholder="Min 8 characters"
                />
                <InputField
                  label="Confirm"
                  type="password"
                  value={passwordForm.confirmPassword}
                  onChange={v => { setPasswordForm(p => ({ ...p, confirmPassword: v })); setPasswordSaved(false); }}
                  placeholder="Re-enter new password"
                />
              </div>

              {passwordError && (
                <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-xs">
                  <AlertTriangle className="w-4 h-4 flex-shrink-0" /> {passwordError}
                </div>
              )}
              {passwordSaved && (
                <div className="flex items-center gap-2 p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-green-400 text-xs">
                  <CheckCircle className="w-4 h-4 flex-shrink-0" /> Password updated successfully.
                </div>
              )}

              <button
                type="button"
                onClick={handlePasswordSave}
                disabled={passwordSaving}
                className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-[10px] font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 disabled:opacity-50 transition-all"
              >
                <Lock className="w-3.5 h-3.5" />
                {passwordSaving ? 'Saving...' : 'Update Password'}
              </button>
            </div>
          </section>

          {/* Two-Factor Auth & Passkeys */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={KeyRound} title="Two-Factor Auth & Passkeys" desc="Extra layers of account protection" />
            <SecuritySettings />
          </section>
        </div>
      )}

      {/* ==================== PREFERENCES TAB ==================== */}
      {section === 'preferences' && (
        <div className="space-y-6">

          {/* Medical Waiver */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={FileSignature} title="Medical Waiver" desc="Required medical and liability forms" />
            {player.waiverStatus === 'SIGNED' ? (
              <div className="flex items-center gap-3 p-4 bg-green-500/10 border border-green-500/20 rounded-xl">
                <CheckCircle className="w-5 h-5 text-green-400 shrink-0" />
                <div>
                  <p className="text-sm font-bold text-green-400 uppercase tracking-wider">Medical waiver signed</p>
                  <p className="text-xs text-zinc-500 mt-0.5">Your medical waiver and liability release are on file.</p>
                </div>
              </div>
            ) : (
              <div className="space-y-4">
                <div className="flex items-center gap-3 p-4 bg-yellow-500/10 border border-yellow-500/20 rounded-xl">
                  <AlertTriangle className="w-5 h-5 text-yellow-500 shrink-0" />
                  <div>
                    <p className="text-sm font-bold text-yellow-500 uppercase tracking-wider">
                      {player.waiverStatus === 'SENT' ? 'Waiver awaiting signature' : 'Medical waiver not signed'}
                    </p>
                    <p className="text-xs text-zinc-500 mt-0.5">
                      {player.waiverStatus === 'DECLINED'
                        ? 'You previously declined the waiver. Please sign to participate in events.'
                        : 'You must sign the medical waiver and liability release to participate in events.'}
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={async () => {
                    try {
                      const res = await fetch(`${API}/docusign/sign?returnPath=/dashboard`, {
                        method: 'POST',
                        headers: { Authorization: `Bearer ${token}` }
                      });
                      const data = await res.json();
                      if (data.signingUrl) {
                        window.location.href = data.signingUrl;
                      }
                    } catch { /* silently fail */ }
                  }}
                  className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all text-sm"
                >
                  {player.waiverStatus === 'SENT' ? 'Continue Signing' : 'Sign Now'}
                </button>
              </div>
            )}
          </section>

          {/* Event Requirements */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Shield} title="Event Requirements" desc="What you need to participate" />
            <div className="space-y-3">
              <div className="flex items-center gap-3 p-3 bg-zinc-900/50 rounded-xl border border-zinc-800/50">
                <AlertTriangle className="w-4 h-4 text-yellow-500 shrink-0" />
                <p className="text-xs text-zinc-400">
                  <span className="text-white font-bold">Government-issued photo ID</span> — required at check-in for age verification. Bring it to every event.
                </p>
              </div>
              <div className="flex items-center gap-3 p-3 bg-zinc-900/50 rounded-xl border border-zinc-800/50">
                <AlertTriangle className="w-4 h-4 text-yellow-500 shrink-0" />
                <p className="text-xs text-zinc-400">
                  <span className="text-white font-bold">Medical waiver</span> — must be signed before participation. See the Medical Waiver section above.
                </p>
              </div>
            </div>
          </section>

          {/* Notifications */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Bell} title="Notifications" desc="Control what alerts you receive" />
            <div className="space-y-1">
              {[
                { label: 'Event eligibility changes', field: 'notifyEventEligibility' as const, value: form.notifyEventEligibility },
                { label: 'Team roster locks', field: 'notifyRosterLocks' as const, value: form.notifyRosterLocks },
              ].map(({ label, field, value }) => (
                <div key={field} className="flex items-center justify-between py-3 border-b border-zinc-800/50 last:border-b-0">
                  <span className="text-sm text-zinc-300 font-medium">{label}</span>
                  <button
                    type="button"
                    onClick={() => updateToggle(field, !value)}
                    className={cn(
                      'flex items-center gap-2 px-3.5 py-1.5 rounded-xl text-[10px] font-bold uppercase tracking-wider transition-all',
                      value
                        ? 'bg-green-500/10 text-green-400 border border-green-500/20'
                        : 'bg-red-500/10 text-red-400 border border-red-500/20'
                    )}
                  >
                    {value ? 'Enabled' : 'Disabled'}
                  </button>
                </div>
              ))}
            </div>
          </section>

          {/* Download Player Card */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-4">
            <SectionHeader icon={Download} title={t('player.download_card_title')} desc={t('player.download_card_desc')} />
            <button
              type="button"
              onClick={handleDownloadCard}
              disabled={downloading}
              className="w-full flex items-center justify-center gap-2 py-3 bg-yellow-500/10 border border-yellow-500/20 text-yellow-500 font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-500/20 transition-all disabled:opacity-50"
            >
              <Download className="w-4 h-4" />
              {downloading ? t('player.downloading') : t('player.download_card_btn')}
            </button>
            {/* Hidden render target for html2canvas */}
            <div ref={cardDownloadRef} className="fixed -left-[9999px] top-0 w-[380px] z-[-1]" aria-hidden="true">
              <DigitalPlayerCard player={player} teamLogoUrl={teamDetails?.logo || teamDetails?.logoUrl} />
            </div>
          </section>

          {/* Replay Tutorial */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-yellow-500/20 rounded-2xl p-6 space-y-4">
            <SectionHeader icon={Sparkles} title={t('onboarding.replay')} desc={t('onboarding.replay_desc')} />
            <div className="flex items-center justify-between">
              <div className="text-xs text-zinc-400">
                {onboardingState.status === 'completed' && (
                  <span className="flex items-center gap-1.5 text-green-400">
                    <CheckCircle className="w-3.5 h-3.5" /> {t('onboarding.finish')}
                  </span>
                )}
                {onboardingState.status === 'skipped' && (
                  <span className="text-zinc-500">{t('onboarding.skip')}</span>
                )}
                {(onboardingState.status === 'never_started' || onboardingState.status === 'in_progress') && (
                  <span className="text-yellow-500">{t('onboarding.start_tour')}</span>
                )}
              </div>
              <button
                type="button"
                onClick={() => { onNavigate('home'); setTimeout(() => replayTour(), 100); }}
                className="flex items-center gap-2 px-4 py-2 bg-yellow-500/10 border border-yellow-500/20 rounded-xl text-xs font-bold text-yellow-500 hover:bg-yellow-500/20 transition-all"
              >
                <Sparkles className="w-3.5 h-3.5" /> {t('onboarding.replay')}
              </button>
            </div>
          </section>
        </div>
      )}
    </div>
  );
}
