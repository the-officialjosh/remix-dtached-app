import React, { useEffect, useState } from 'react';
import { User, Shield, Bell, CheckCircle, AlertTriangle, Lock, Camera, Save, Users } from 'lucide-react';
import { useAuth } from '../../../lib/AuthContext';
import { API_URL as API } from '../../../lib/api';
import { formatRole } from '../../../lib/utils';

/** Inline editor for coach profile fields (name, photo). */
function CoachProfileEditor({ user, token, onSaved }: { user: any; token: string | null; onSaved: () => void }) {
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
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-4">
        <div>
          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-1 block">First Name</label>
          <input
            type="text"
            value={form.firstName}
            onChange={e => { setForm(f => ({ ...f, firstName: e.target.value })); setSaved(false); }}
            placeholder="First name"
            className="w-full bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
          />
        </div>
        <div>
          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-1 block">Last Name</label>
          <input
            type="text"
            value={form.lastName}
            onChange={e => { setForm(f => ({ ...f, lastName: e.target.value })); setSaved(false); }}
            placeholder="Last name"
            className="w-full bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
          />
        </div>
      </div>
      <div>
        <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-1 block">Email Address</label>
        <input type="email" disabled value={user?.email || ''} className="w-full bg-zinc-800/50 border border-zinc-700/50 rounded-xl px-4 py-3 text-sm text-zinc-400 cursor-not-allowed" />
      </div>

      {error && (
        <div className="flex items-start gap-3 p-4 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" /><p>{error}</p>
        </div>
      )}
      {saved && (
        <div className="flex items-start gap-3 p-4 bg-green-500/10 rounded-xl border border-green-500/20 text-xs text-green-400">
          <CheckCircle className="w-4 h-4 shrink-0 mt-0.5" /><p>Profile updated.</p>
        </div>
      )}

      {dirty && (
        <button
          type="button"
          onClick={saveProfile}
          disabled={saving}
          className="flex items-center gap-2 px-4 py-3 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60"
        >
          <Save className="w-4 h-4" />
          {saving ? 'Saving...' : 'Save Profile'}
        </button>
      )}
    </div>
  );
}
export default function SettingsTab({ team }: { team: any }) {
  const { user, token, refreshUser, changePassword } = useAuth();
  const [notifications, setNotifications] = useState({
    notifyTeamRequests: user?.notifyTeamRequests ?? true,
    notifyMatchUpdates: user?.notifyMatchUpdates ?? true,
  });
  const [notificationSaving, setNotificationSaving] = useState(false);
  const [notificationSaved, setNotificationSaved] = useState(false);
  const [notificationError, setNotificationError] = useState('');
  const [passwordForm, setPasswordForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordSaved, setPasswordSaved] = useState(false);
  const [passwordError, setPasswordError] = useState('');

  useEffect(() => {
    setNotifications({
      notifyTeamRequests: user?.notifyTeamRequests ?? true,
      notifyMatchUpdates: user?.notifyMatchUpdates ?? true,
    });
  }, [user]);

  if (!user) return null;

  const updateNotification = (field: 'notifyTeamRequests' | 'notifyMatchUpdates', value: boolean) => {
    setNotifications((prev) => ({ ...prev, [field]: value }));
    setNotificationSaved(false);
  };

  const saveNotifications = async () => {
    if (!token) return;

    setNotificationSaving(true);
    setNotificationSaved(false);
    setNotificationError('');
    try {
      const res = await fetch(`${API}/my/profile`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify(notifications),
      });

      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || 'Failed to save notification settings');
      }

      await refreshUser();
      setNotificationSaved(true);
    } catch (err: any) {
      setNotificationError(err.message || 'Failed to save notification settings');
    } finally {
      setNotificationSaving(false);
    }
  };

  const savePassword = async (e: React.FormEvent) => {
    e.preventDefault();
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
    } catch (err: any) {
      setPasswordError(err.message || 'Failed to update password');
    } finally {
      setPasswordSaving(false);
    }
  };

  return (
    <div className="space-y-12">
      <section className="space-y-6">
        <div className="flex items-center gap-3 pb-4 border-b border-zinc-800">
          <User className="w-6 h-6 text-zinc-500" />
          <div>
            <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{formatRole(user?.role)} Profile</h3>
            <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mt-0.5">Your identity on the platform</p>
          </div>
        </div>

        <CoachProfileEditor user={user} token={token} onSaved={refreshUser} />
      </section>

      <section className="space-y-6">
        <div className="flex items-center gap-3 pb-4 border-b border-zinc-800">
          <Lock className="w-6 h-6 text-zinc-500" />
          <div>
            <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Password</h3>
            <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mt-0.5">Update your security credentials</p>
          </div>
        </div>

        <form onSubmit={savePassword} className="space-y-4">
          <input
            type="password"
            value={passwordForm.currentPassword}
            onChange={(e) => {
              setPasswordForm((prev) => ({ ...prev, currentPassword: e.target.value }));
              setPasswordSaved(false);
            }}
            placeholder="Current password"
            className="w-full bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
          />
          <input
            type="password"
            value={passwordForm.newPassword}
            onChange={(e) => {
              setPasswordForm((prev) => ({ ...prev, newPassword: e.target.value }));
              setPasswordSaved(false);
            }}
            placeholder="New password"
            className="w-full bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
          />
          <input
            type="password"
            value={passwordForm.confirmPassword}
            onChange={(e) => {
              setPasswordForm((prev) => ({ ...prev, confirmPassword: e.target.value }));
              setPasswordSaved(false);
            }}
            placeholder="Confirm new password"
            className="w-full bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
          />

          {passwordError && (
            <div className="flex items-start gap-3 p-4 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
              <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
              <p>{passwordError}</p>
            </div>
          )}
          {passwordSaved && (
            <div className="flex items-start gap-3 p-4 bg-green-500/10 rounded-xl border border-green-500/20 text-xs text-green-400">
              <CheckCircle className="w-4 h-4 shrink-0 mt-0.5" />
              <p>Password updated successfully.</p>
            </div>
          )}

          <button
            type="submit"
            disabled={passwordSaving}
            className="px-4 py-3 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60"
          >
            {passwordSaving ? 'Saving...' : 'Update Password'}
          </button>
        </form>
      </section>

      <section className="space-y-6">
        <div className="flex items-center gap-3 pb-4 border-b border-zinc-800">
          <Bell className="w-6 h-6 text-zinc-500" />
          <div>
            <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Notification Preferences</h3>
            <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mt-0.5">Email alerts for requests and recruiting</p>
          </div>
        </div>

        <div className="space-y-3">
          <label className="flex items-center gap-3 text-sm text-zinc-300 bg-zinc-900 border border-zinc-800 p-4 rounded-xl cursor-pointer">
            <input
              type="checkbox"
              checked={notifications.notifyTeamRequests}
              onChange={(e) => updateNotification('notifyTeamRequests', e.target.checked)}
              className="accent-yellow-500 w-4 h-4 rounded border-zinc-700 bg-zinc-800"
            />
            Team join and roster requests
          </label>
          <label className="flex items-center gap-3 text-sm text-zinc-300 bg-zinc-900 border border-zinc-800 p-4 rounded-xl cursor-pointer">
            <input
              type="checkbox"
              checked={notifications.notifyMatchUpdates}
              onChange={(e) => updateNotification('notifyMatchUpdates', e.target.checked)}
              className="accent-yellow-500 w-4 h-4 rounded border-zinc-700 bg-zinc-800"
            />
            Interest responses and recruiting updates
          </label>
        </div>

        {notificationError && (
          <div className="flex items-start gap-3 p-4 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
            <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
            <p>{notificationError}</p>
          </div>
        )}
        {notificationSaved && (
          <div className="flex items-start gap-3 p-4 bg-green-500/10 rounded-xl border border-green-500/20 text-xs text-green-400">
            <CheckCircle className="w-4 h-4 shrink-0 mt-0.5" />
            <p>Notification preferences saved.</p>
          </div>
        )}

        <button
          type="button"
          onClick={saveNotifications}
          disabled={notificationSaving}
          className="px-4 py-3 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60"
        >
          {notificationSaving ? 'Saving...' : 'Save Notifications'}
        </button>
      </section>

      {team && (
        <section className="space-y-6 pt-6 border-t border-zinc-800/50">
          <div className="flex items-center gap-3 pb-4 border-b border-zinc-800">
            <Shield className="w-6 h-6 text-zinc-500" />
            <div>
              <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{team.name} Settings</h3>
              <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mt-0.5">Team-scoped configurations</p>
            </div>
          </div>
          <div className="bg-blue-500/5 border border-blue-500/20 px-4 py-3 rounded-xl">
            <p className="text-sm text-blue-400">Team settings like the team name, logo, division, invite code, and managers are now located in the <span className="font-bold">Team Profile</span> tab.</p>
          </div>
        </section>
      )}

      <JoinAnotherTeamSection token={token} />
    </div>
  );
}

function JoinAnotherTeamSection({ token }: { token: string | null }) {
  const [tagInput, setTagInput] = useState('');
  const [joining, setJoining] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const handleJoin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token || !tagInput.trim()) return;
    setJoining(true);
    setError('');
    setSuccess('');
    try {
      const res = await fetch(`${API}/teams/join-by-tag`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ teamTag: tagInput.trim().toUpperCase() }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || 'Failed to join team');
      setSuccess(data.message || 'Joined team! Reload to see it in your team switcher.');
      setTagInput('');
    } catch (err: any) {
      setError(err.message || 'Failed to join team');
    } finally {
      setJoining(false);
    }
  };

  return (
    <section className="space-y-6 pt-6 border-t border-zinc-800/50">
      <div className="flex items-center gap-3 pb-4 border-b border-zinc-800">
        <Users className="w-6 h-6 text-zinc-500" />
        <div>
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Join Another Team</h3>
          <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mt-0.5">Enter a team tag to join an additional team</p>
        </div>
      </div>

      <form onSubmit={handleJoin} className="flex gap-3">
        <input
          value={tagInput}
          onChange={e => setTagInput(e.target.value)}
          placeholder="e.g. DTX-A3K9YZ"
          className="flex-1 bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-3 text-sm font-mono font-bold text-white uppercase tracking-widest focus:border-yellow-500/50 focus:outline-none"
          required
        />
        <button
          type="submit"
          disabled={joining}
          className="px-5 py-3 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 disabled:opacity-50 transition-all"
        >
          {joining ? 'Joining...' : 'Join'}
        </button>
      </form>

      {error && (
        <div className="flex items-start gap-3 p-4 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" /><p>{error}</p>
        </div>
      )}
      {success && (
        <div className="flex items-start gap-3 p-4 bg-green-500/10 rounded-xl border border-green-500/20 text-xs text-green-400">
          <CheckCircle className="w-4 h-4 shrink-0 mt-0.5" /><p>{success}</p>
        </div>
      )}
    </section>
  );
}
