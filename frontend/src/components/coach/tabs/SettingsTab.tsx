import React, { useEffect, useState } from 'react';
import { User, Shield, Bell, CheckCircle, AlertTriangle, Lock, Save, Users, Eye, EyeOff } from 'lucide-react';
import { useAuth } from '../../../lib/AuthContext';
import { API_URL as API } from '../../../lib/api';
import { formatRole } from '../../../lib/utils';

/* ─── Shared UI Components ─── */
const SectionHeader = ({ icon: Icon, title, desc }: { icon: any; title: string; desc: string }) => (
  <div className="flex items-center gap-3 pb-3 border-b border-zinc-700">
    <Icon className="w-5 h-5 text-yellow-500" />
    <div>
      <h4 className="text-sm font-bold text-white uppercase tracking-widest">{title}</h4>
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
}) => (
  <div className="space-y-1.5">
    <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest block">{label}</label>
    <input
      type={type}
      value={value}
      onChange={onChange ? e => onChange(e.target.value) : undefined}
      placeholder={placeholder}
      disabled={disabled}
      className={`w-full border rounded-xl px-4 py-2.5 text-sm focus:outline-none transition-colors ${disabled ? 'bg-zinc-800/50 border-zinc-700/50 text-zinc-500 cursor-not-allowed' : 'bg-zinc-900 border-zinc-800 text-white focus:border-yellow-500/50'}`}
    />
  </div>
);

const ToggleRow = ({ label, desc, checked, onChange }: { label: string; desc?: string; checked: boolean; onChange: (v: boolean) => void }) => (
  <div className="flex items-center justify-between py-3 border-b border-zinc-800/50 last:border-b-0">
    <div>
      <span className="text-sm text-zinc-300 font-medium">{label}</span>
      {desc && <p className="text-[10px] text-zinc-600 mt-0.5">{desc}</p>}
    </div>
    <button
      onClick={() => onChange(!checked)}
      className={`flex items-center gap-2 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${checked ? 'bg-green-500/10 text-green-400' : 'bg-zinc-800 text-zinc-500'}`}
    >
      {checked ? <><Eye className="w-3 h-3" /> On</> : <><EyeOff className="w-3 h-3" /> Off</>}
    </button>
  </div>
);

/* ─── Profile Editor ─── */
function ProfileSection({ user, token, onSaved }: { user: any; token: string | null; onSaved: () => void }) {
  const [form, setForm] = useState({ firstName: user?.firstName || '', lastName: user?.lastName || '' });
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    setForm({ firstName: user?.firstName || '', lastName: user?.lastName || '' });
  }, [user]);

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
      await onSaved();
      setSaved(true);
    } catch (err: any) {
      setError(err.message || 'Failed to save profile');
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
      <SectionHeader icon={User} title={`${formatRole(user?.role)} Profile`} desc="Your identity on the platform" />
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <InputField label="First Name" value={form.firstName} onChange={v => { setForm(f => ({ ...f, firstName: v })); setSaved(false); }} placeholder="First name" />
        <InputField label="Last Name" value={form.lastName} onChange={v => { setForm(f => ({ ...f, lastName: v })); setSaved(false); }} placeholder="Last name" />
      </div>
      <InputField label="Email Address" value={user?.email || ''} disabled />
      {error && <ErrorBanner message={error} />}
      {saved && <SuccessBanner message="Profile updated successfully." />}
      {dirty && (
        <button onClick={saveProfile} disabled={saving} className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60">
          <Save className="w-3.5 h-3.5" /> {saving ? 'Saving...' : 'Save Profile'}
        </button>
      )}
    </section>
  );
}

/* ─── Main Settings Tab ─── */
export default function SettingsTab({ team }: { team: any }) {
  const { user, token, refreshUser, changePassword } = useAuth();

  // ─── Notification State ───
  const [notifications, setNotifications] = useState({
    notifyTeamRequests: user?.notifyTeamRequests ?? true,
    notifyMatchUpdates: user?.notifyMatchUpdates ?? true,
  });
  const [notifSaving, setNotifSaving] = useState(false);
  const [notifSaved, setNotifSaved] = useState(false);
  const [notifError, setNotifError] = useState('');

  // ─── Password State ───
  const [pw, setPw] = useState({ current: '', new: '', confirm: '' });
  const [pwSaving, setPwSaving] = useState(false);
  const [pwSaved, setPwSaved] = useState(false);
  const [pwError, setPwError] = useState('');

  // ─── Join Team State ───
  const [tagInput, setTagInput] = useState('');
  const [joining, setJoining] = useState(false);
  const [joinError, setJoinError] = useState('');
  const [joinSuccess, setJoinSuccess] = useState('');

  useEffect(() => {
    setNotifications({
      notifyTeamRequests: user?.notifyTeamRequests ?? true,
      notifyMatchUpdates: user?.notifyMatchUpdates ?? true,
    });
  }, [user]);

  if (!user) return null;

  const saveNotifications = async () => {
    if (!token) return;
    setNotifSaving(true); setNotifSaved(false); setNotifError('');
    try {
      const res = await fetch(`${API}/my/profile`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify(notifications),
      });
      if (!res.ok) throw new Error('Failed to save');
      await refreshUser();
      setNotifSaved(true);
    } catch (err: any) {
      setNotifError(err.message || 'Failed to save notification settings');
    } finally {
      setNotifSaving(false);
    }
  };

  const savePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setPwSaving(true); setPwSaved(false); setPwError('');
    if (pw.new.length < 8) { setPwSaving(false); setPwError('New password must be at least 8 characters.'); return; }
    if (pw.new !== pw.confirm) { setPwSaving(false); setPwError('Passwords do not match.'); return; }
    try {
      await changePassword(pw.current, pw.new);
      setPw({ current: '', new: '', confirm: '' });
      setPwSaved(true);
    } catch (err: any) {
      setPwError(err.message || 'Failed to update password');
    } finally {
      setPwSaving(false);
    }
  };

  const handleJoinTeam = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token || !tagInput.trim()) return;
    setJoining(true); setJoinError(''); setJoinSuccess('');
    try {
      const res = await fetch(`${API}/teams/join-by-tag`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ teamTag: tagInput.trim().toUpperCase() }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || 'Failed to join team');
      setJoinSuccess(data.message || 'Joined team! Reload to see it in your team switcher.');
      setTagInput('');
    } catch (err: any) {
      setJoinError(err.message || 'Failed to join team');
    } finally {
      setJoining(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* ─── Profile ─── */}
      <ProfileSection user={user} token={token} onSaved={refreshUser} />

      {/* ─── Password ─── */}
      <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={Lock} title="Password" desc="Update your security credentials" />
        <form onSubmit={savePassword} className="space-y-4">
          <InputField label="Current Password" type="password" value={pw.current} onChange={v => { setPw(p => ({ ...p, current: v })); setPwSaved(false); }} placeholder="Enter current password" />
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <InputField label="New Password" type="password" value={pw.new} onChange={v => { setPw(p => ({ ...p, new: v })); setPwSaved(false); }} placeholder="Min 8 characters" />
            <InputField label="Confirm New Password" type="password" value={pw.confirm} onChange={v => { setPw(p => ({ ...p, confirm: v })); setPwSaved(false); }} placeholder="Re-enter new password" />
          </div>
          {pwError && <ErrorBanner message={pwError} />}
          {pwSaved && <SuccessBanner message="Password updated successfully." />}
          <button type="submit" disabled={pwSaving} className="px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60">
            {pwSaving ? 'Saving...' : 'Update Password'}
          </button>
        </form>
      </section>

      {/* ─── Notifications ─── */}
      <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={Bell} title="Notifications" desc="Email alerts and platform notifications" />
        <div className="space-y-0">
          <ToggleRow label="Team Requests" desc="Get notified of join requests and roster changes" checked={notifications.notifyTeamRequests} onChange={v => { setNotifications(p => ({ ...p, notifyTeamRequests: v })); setNotifSaved(false); }} />
          <ToggleRow label="Match & Recruiting" desc="Interest responses and recruiting updates" checked={notifications.notifyMatchUpdates} onChange={v => { setNotifications(p => ({ ...p, notifyMatchUpdates: v })); setNotifSaved(false); }} />
        </div>
        {notifError && <ErrorBanner message={notifError} />}
        {notifSaved && <SuccessBanner message="Notification preferences saved." />}
        <button onClick={saveNotifications} disabled={notifSaving} className="px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60">
          {notifSaving ? 'Saving...' : 'Save Notifications'}
        </button>
      </section>

      {/* ─── Team Settings (redirect note) ─── */}
      {team && (
        <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Shield} title={`${team.name} Settings`} desc="Team-scoped configurations" />
          <div className="bg-blue-500/5 border border-blue-500/20 px-4 py-3 rounded-xl text-sm text-blue-400">
            Team settings (name, logo, division, invite code, managers) are in the <span className="font-bold">Team Profile</span> tab.
          </div>
        </section>
      )}

      {/* ─── Join Another Team ─── */}
      <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={Users} title="Join Another Team" desc="Enter a team tag to join an additional team" />
        <form onSubmit={handleJoinTeam} className="flex gap-3">
          <input
            value={tagInput}
            onChange={e => setTagInput(e.target.value)}
            placeholder="e.g. DTX-A3K9YZ"
            className="flex-1 bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-2.5 text-sm font-mono font-bold text-white uppercase tracking-widest focus:border-yellow-500/50 focus:outline-none"
            required
          />
          <button type="submit" disabled={joining} className="px-5 py-2.5 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 disabled:opacity-50 transition-all">
            {joining ? 'Joining...' : 'Join'}
          </button>
        </form>
        {joinError && <ErrorBanner message={joinError} />}
        {joinSuccess && <SuccessBanner message={joinSuccess} />}
      </section>
    </div>
  );
}
