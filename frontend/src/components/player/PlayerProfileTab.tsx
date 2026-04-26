import React, { useState, useEffect } from 'react';
import type { Player, Team } from '../../types';
import {
  Camera, Save, User, Mail, MapPin, Ruler, Weight, Hash,
  Shield, AlertTriangle, CheckCircle, Calendar, Users, Video,
  type LucideIcon,
} from 'lucide-react';
import { cn, formatRole } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { uploadImage } from '../../lib/api';
import { api } from '../../lib/api';

const POSITIONS = ['QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'P', 'ATH'];

/* ── Moved outside render to prevent unmount/remount on every keystroke ── */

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

export interface PlayerProfileTabProps {
  player: Player;
  token: string | null;
  teamDetails?: Team | null;
  onRefresh: () => void;
}

export default function PlayerProfileTab({ player, token, onRefresh }: PlayerProfileTabProps) {
  const { user, refreshUser } = useAuth();
  const { t } = useLanguage();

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
    preferredDivision: player?.preferredDivision || '',
  });
  const [photoPreview, setPhotoPreview] = useState<string | null>(player?.photoUrl || user?.photoUrl || null);
  const [cardPhotoPreview, setCardPhotoPreview] = useState<string | null>(player?.cardPhotoUrl || null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState('');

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
      preferredDivision: player?.preferredDivision || '',
    });
    setPhotoPreview(player?.photoUrl || user?.photoUrl || null);
    setCardPhotoPreview(player?.cardPhotoUrl || null);
  }, [player, user]);

  const update = (field: string, value: string) => {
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
        setError(err instanceof Error ? err.message : t('player.profile.err_upload_photo'));
      }
    }
  };

  const handleCardPhotoChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      try {
        const url = await uploadImage(file);
        setCardPhotoPreview(url);
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : t('player.profile.err_upload_photo'));
      }
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSaving(true);
    try {
      await api.profile.update({
        firstName: form.firstName,
        lastName: form.lastName,
        position: form.position || null,
        height: form.height || null,
        weight: form.weight || null,
        city: form.city || null,
        province: form.province || null,
        jerseyNumber: form.jerseyNumber ? parseInt(form.jerseyNumber) : null,
        photoUrl: photoPreview || null,
        cardPhotoUrl: cardPhotoPreview || null,
        videoUrl: form.videoUrl || null,
        dob: form.dob || null,
        gender: form.gender || null,
        bio: form.bio || null,
        preferredDivision: form.preferredDivision || null,
      });
      setSaved(true);
      await refreshUser();
      onRefresh();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('player.profile.err_save'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center gap-3">
        <div className="p-2 rounded-xl bg-yellow-500/10 border border-yellow-500/20">
          <User className="w-5 h-5 text-yellow-500" />
        </div>
        <div>
          <h3 className="text-xl font-black text-white uppercase tracking-tighter">{t('player.tab.profile')}</h3>
          <p className="text-[10px] text-zinc-600 uppercase tracking-widest font-bold">{t('player.profile.subtitle')}</p>
        </div>
      </div>

      <form onSubmit={handleSave} className="space-y-6">
        {/* Photo — canonical avatar (W3b contract, #694) */}
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Camera} title={t('player.profile.photos_title')} desc={t('player.profile.photos_desc')} />
          <div className="space-y-3">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.profile_picture')}</p>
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
                <p className="text-sm font-bold text-white">{t('player.profile.account_avatar')}</p>
                <p className="text-[10px] text-zinc-600 mt-0.5">{t('player.profile.avatar_desc')}</p>
              </div>
            </div>
          </div>

          {/* Save reminder when photo changed */}
          {photoPreview !== (player?.photoUrl || user?.photoUrl || null) && (
            <div className="flex items-center gap-3 p-3 bg-amber-500/10 rounded-xl border border-amber-500/20 text-xs text-amber-400">
              <AlertTriangle className="w-4 h-4 shrink-0" />
              <p>{t('player.profile.photo_uploaded_pre')} <span className="font-black">{t('player.profile.save_profile')}</span> {t('player.profile.photo_uploaded_post')}</p>
            </div>
          )}

          {/* Card photo (action-shot) — independent slot, issue #933 */}
          <div className="space-y-3 pt-4 border-t border-zinc-800/50">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.card_photo')}</p>
            {!cardPhotoPreview && (
              <div className="flex items-start gap-3 p-3 bg-yellow-500/10 rounded-xl border border-yellow-500/20 text-xs text-yellow-300/90">
                <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
                <p>{t('player.profile.card_photo_prompt')}</p>
              </div>
            )}
            <div className="flex items-center gap-4">
              <div className="relative group">
                <div
                  className="w-20 rounded-2xl bg-zinc-800 border-2 border-dashed border-zinc-700 flex items-center justify-center overflow-hidden"
                  style={{ aspectRatio: '2.5 / 3.5' }}
                >
                  {cardPhotoPreview ? (
                    <img src={cardPhotoPreview} alt="Card" className="w-full h-full object-cover" />
                  ) : (
                    <Camera className="w-5 h-5 text-yellow-500/40" />
                  )}
                </div>
                <input type="file" accept="image/*" onChange={handleCardPhotoChange} className="absolute inset-0 opacity-0 cursor-pointer" />
                <div className="absolute inset-0 bg-black/50 rounded-2xl flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none">
                  <Camera className="w-5 h-5 text-white" />
                </div>
              </div>
              <div>
                <p className="text-sm font-bold text-white">{t('player.profile.action_shot')}</p>
                <p className="text-[10px] text-zinc-600 mt-0.5">{t('player.profile.action_shot_desc')}</p>
              </div>
            </div>
            {cardPhotoPreview !== (player?.cardPhotoUrl || null) && (
              <div className="flex items-center gap-3 p-3 bg-amber-500/10 rounded-xl border border-amber-500/20 text-xs text-amber-400">
                <AlertTriangle className="w-4 h-4 shrink-0" />
                <p>{t('player.profile.photo_uploaded_pre')} <span className="font-black">{t('player.profile.save_profile')}</span> {t('player.profile.photo_uploaded_post')}</p>
              </div>
            )}
          </div>
        </section>

        {/* My Account */}
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={User} title={t('player.profile.my_account')} desc={t('player.profile.my_account_desc')} />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label={t('player.profile.email')} value={user?.email || ''} onChange={() => {}} icon={Mail} disabled />
            <InputField label={t('player.profile.role')} value={formatRole(user?.role)} onChange={() => {}} icon={Shield} disabled />
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label={t('player.profile.first_name')} value={form.firstName} onChange={v => update('firstName', v)} icon={User} placeholder={t('player.profile.first_name_placeholder')} />
            <InputField label={t('player.profile.last_name')} value={form.lastName} onChange={v => update('lastName', v)} placeholder={t('player.profile.last_name_placeholder')} />
          </div>
        </section>

        {/* Personal Info */}
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={MapPin} title={t('player.profile.personal_info')} desc={t('player.profile.personal_info_desc')} />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label={t('player.profile.city')} value={form.city} onChange={v => update('city', v)} icon={MapPin} placeholder={t('player.profile.city_placeholder')} />
            <InputField label={t('player.profile.province')} value={form.province} onChange={v => update('province', v)} placeholder={t('player.profile.province_placeholder')} />
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.dob')}</label>
              <div className="relative overflow-hidden">
                <Calendar className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                <input
                  type="date"
                  value={form.dob}
                  onChange={(e) => update('dob', e.target.value)}
                  className="w-full max-w-full pl-11 pr-4 py-2.5 bg-zinc-900 border border-zinc-800 rounded-xl text-white text-sm focus:border-yellow-500 transition-colors [color-scheme:dark]"
                />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.gender')}</label>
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
          <SectionHeader icon={Shield} title={t('player.profile.player_details')} desc={t('player.profile.player_details_desc')} />

          <div className="space-y-1">
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.position')}</label>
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

          <div className="space-y-1">
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.division')}</label>
            <div className="flex flex-wrap gap-1.5">
              {(['U14', 'U16', 'U18', 'ELITE'] as const).map((value) => (
                <button
                  key={value}
                  type="button"
                  onClick={() => update('preferredDivision', value)}
                  className={cn(
                    'px-3 py-2 rounded-xl text-[10px] font-bold uppercase tracking-wider border transition-all',
                    form.preferredDivision === value
                      ? 'bg-yellow-500/10 border-yellow-500/50 text-yellow-500'
                      : 'bg-zinc-900 border-zinc-800 text-zinc-400 hover:border-zinc-600'
                  )}
                >
                  {value === 'ELITE' ? 'ELITE' : value.replace('U', '') + 'U'}
                </button>
              ))}
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.height')}</label>
              <div className="relative">
                <Ruler className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                <select value={form.height} onChange={e => update('height', e.target.value)} className={cn("w-full bg-zinc-900 border border-zinc-800 rounded-xl py-2.5 text-sm pl-11 pr-4 focus:border-yellow-500 transition-colors", form.height ? 'text-white' : 'text-zinc-500')}>
                  <option value="" disabled>{t('player.profile.select_height')}</option>
                  {Array.from({ length: 37 }, (_, i) => { const feet = Math.floor((i + 48) / 12); const inches = (i + 48) % 12; const val = `${feet}'${inches}"`; return <option key={val} value={val}>{val}</option>; })}
                </select>
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.weight')}</label>
              <div className="relative">
                <Weight className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                <select value={form.weight} onChange={e => update('weight', e.target.value)} className={cn("w-full bg-zinc-900 border border-zinc-800 rounded-xl py-2.5 text-sm pl-11 pr-4 focus:border-yellow-500 transition-colors", form.weight ? 'text-white' : 'text-zinc-500')}>
                  <option value="" disabled>{t('player.profile.select_weight')}</option>
                  {Array.from({ length: 55 }, (_, i) => { const lbs = 80 + i * 5; const val = `${lbs} lbs`; return <option key={val} value={val}>{val}</option>; })}
                </select>
              </div>
            </div>
            <InputField label={t('player.profile.jersey')} value={form.jerseyNumber} onChange={v => update('jerseyNumber', v)} icon={Hash} placeholder="7" type="number" />
          </div>

          <div className="space-y-1">
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.profile.bio')}</label>
            <textarea
              value={form.bio}
              onChange={(e) => update('bio', e.target.value)}
              rows={3}
              className="w-full px-4 py-2.5 bg-zinc-900 border border-zinc-800 rounded-xl text-white text-sm placeholder-zinc-600 focus:border-yellow-500 transition-colors resize-none"
              placeholder={t('player.profile.bio_placeholder')}
            />
          </div>
        </section>

        {/* Highlight Video */}
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Video} title={t('player.profile.highlight_video')} desc={t('player.profile.highlight_desc')} />
          <InputField
            label={t('player.profile.video_url')}
            value={form.videoUrl}
            onChange={v => update('videoUrl', v)}
            placeholder={t('player.profile.video_url_placeholder')}
            type="url"
          />
          {form.videoUrl && (
            <p className="text-[10px] text-green-400 font-bold uppercase tracking-widest">{t('player.profile.video_saved')}</p>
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
            {t('player.profile.saved_success')}
          </div>
        )}

        {/* Save Profile button */}
        <button
          type="submit"
          disabled={saving}
          className="w-full py-4 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
        >
          <Save className="w-4 h-4" />
          {saving ? t('player.profile.saving') : t('player.profile.save_profile')}
        </button>
      </form>
    </div>
  );
}
