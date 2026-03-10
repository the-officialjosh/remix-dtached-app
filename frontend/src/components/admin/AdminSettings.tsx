import React, { useState, useEffect } from 'react';
import { Settings, Shield, UserPlus, ToggleLeft, ToggleRight, Eye, EyeOff, CheckCircle, AlertTriangle, Lock, Users } from 'lucide-react';
import { API_URL as API } from '../../lib/api';

export default function AdminSettings() {
  const token = localStorage.getItem('dtached_token');
  const authHeaders = { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` };
  const [toast, setToast] = useState<{ msg: string; type: 'ok' | 'err' } | null>(null);

  // ─── New Admin Invite ───
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState('STAFF');
  const [inviting, setInviting] = useState(false);

  // ─── Feature Toggles (backed by platform_settings DB table) ───
  const [toggles, setToggles] = useState({
    leaderboard: true,
    standings: true,
    schedule: true,
    mediaGallery: false,
    livestream: false,
    events: true,
  });

  // Load settings from backend on mount
  useEffect(() => {
    fetch(`${API}/admin/settings`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : null)
      .then(data => {
        if (!data) return;
        setToggles(prev => ({
          leaderboard: data['feature.leaderboard'] === 'true' ?? prev.leaderboard,
          standings: data['feature.standings'] === 'true' ?? prev.standings,
          schedule: data['feature.schedule'] === 'true' ?? prev.schedule,
          mediaGallery: data['feature.mediaGallery'] === 'true' ?? prev.mediaGallery,
          livestream: data['feature.livestream'] === 'true' ?? prev.livestream,
          events: data['feature.events'] === 'true' ?? prev.events,
        }));
      }).catch(() => {});
  }, [token]);

  const showToast = (msg: string, type: 'ok' | 'err' = 'ok') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3000);
  };

  const toggle = (key: keyof typeof toggles) => {
    const newVal = !toggles[key];
    setToggles(prev => ({ ...prev, [key]: newVal }));
    // Persist to backend
    fetch(`${API}/admin/settings`, {
      method: 'PUT', headers: authHeaders,
      body: JSON.stringify({ [`feature.${key}`]: String(newVal) }),
    }).then(r => {
      if (r.ok) showToast(`${key} ${newVal ? 'shown' : 'hidden'}`);
      else showToast('Failed to save setting', 'err');
    }).catch(() => showToast('Network error', 'err'));
  };

  const inviteAdmin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!inviteEmail.trim()) return;
    setInviting(true);
    try {
      // First check if user exists, then change their role
      const searchRes = await fetch(`${API}/admin/users?search=${encodeURIComponent(inviteEmail)}`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (!searchRes.ok) throw new Error('Search failed');
      const users = await searchRes.json();
      const match = users.find((u: any) => u.email?.toLowerCase() === inviteEmail.toLowerCase().trim());

      if (!match) {
        showToast('User not found — they must register first', 'err');
        setInviting(false);
        return;
      }

      const roleRes = await fetch(`${API}/admin/users/${match.id}/role`, {
        method: 'PUT', headers: authHeaders,
        body: JSON.stringify({ role: inviteRole }),
      });
      if (roleRes.ok) {
        showToast(`${inviteEmail} promoted to ${inviteRole}`);
        setInviteEmail('');
      } else showToast('Failed to change role', 'err');
    } catch { showToast('Network error', 'err'); }
    setInviting(false);
  };

  const ToggleRow = ({ label, value, onToggle }: { label: string; value: boolean; onToggle: () => void }) => (
    <div className="flex items-center justify-between py-3 border-b border-zinc-800/50 last:border-b-0">
      <span className="text-sm text-zinc-300 font-medium">{label}</span>
      <button onClick={onToggle} className={`flex items-center gap-2 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${value ? 'bg-green-500/10 text-green-400' : 'bg-red-500/10 text-red-400'}`}>
        {value ? <><Eye className="w-3 h-3" /> Visible</> : <><EyeOff className="w-3 h-3" /> Hidden</>}
      </button>
    </div>
  );

  return (
    <div className="space-y-10">
      {toast && (
        <div className={`fixed top-6 right-6 z-50 px-5 py-3 rounded-xl text-sm font-bold shadow-2xl ${toast.type === 'ok' ? 'bg-green-500 text-black' : 'bg-red-500 text-white'}`}>
          {toast.msg}
        </div>
      )}

      {/* Header */}
      <div className="flex items-center gap-3">
        <Settings className="w-5 h-5 text-yellow-500" />
        <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">Admin Settings</h3>
      </div>

      {/* ─── Section 1: Invite Admin / Staff ─── */}
      <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
        <div className="flex items-center gap-3 pb-3 border-b border-zinc-700">
          <UserPlus className="w-5 h-5 text-yellow-500" />
          <div>
            <h4 className="text-sm font-bold text-white uppercase tracking-widest">Invite Admin / Staff</h4>
            <p className="text-[10px] text-zinc-500 mt-0.5">Promote existing users to admin or staff roles</p>
          </div>
        </div>

        <form onSubmit={inviteAdmin} className="flex items-end gap-3">
          <div className="flex-1 space-y-1">
            <label className="text-[10px] text-zinc-500 uppercase font-bold">Email</label>
            <input
              type="email"
              required
              value={inviteEmail}
              onChange={e => setInviteEmail(e.target.value)}
              placeholder="user@example.com"
              className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors"
            />
          </div>
          <div className="space-y-1">
            <label className="text-[10px] text-zinc-500 uppercase font-bold">Role</label>
            <select
              value={inviteRole}
              onChange={e => setInviteRole(e.target.value)}
              className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white"
            >
              <option value="ADMIN">Admin</option>
              <option value="STAFF">Staff</option>
            </select>
          </div>
          <button
            type="submit"
            disabled={inviting}
            className="px-6 py-3 bg-yellow-500 text-black font-bold text-xs uppercase rounded-xl hover:bg-yellow-400 disabled:opacity-50 transition-all"
          >
            {inviting ? 'Promoting...' : 'Promote'}
          </button>
        </form>

        <p className="text-[10px] text-zinc-600 italic">
          The user must already have an account. Use the Users tab to find and inspect them first.
        </p>
      </section>

      {/* ─── Section 2: Feature Visibility Toggles ─── */}
      <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
        <div className="flex items-center gap-3 pb-3 border-b border-zinc-700">
          <Eye className="w-5 h-5 text-yellow-500" />
          <div>
            <h4 className="text-sm font-bold text-white uppercase tracking-widest">Feature Visibility</h4>
            <p className="text-[10px] text-zinc-500 mt-0.5">Control which sections are publicly visible</p>
          </div>
        </div>

        <div className="space-y-0">
          <ToggleRow label="Leaderboard" value={toggles.leaderboard} onToggle={() => toggle('leaderboard')} />
          <ToggleRow label="Standings" value={toggles.standings} onToggle={() => toggle('standings')} />
          <ToggleRow label="Schedule" value={toggles.schedule} onToggle={() => toggle('schedule')} />
          <ToggleRow label="Media Gallery" value={toggles.mediaGallery} onToggle={() => toggle('mediaGallery')} />
          <ToggleRow label="Livestream" value={toggles.livestream} onToggle={() => toggle('livestream')} />
          <ToggleRow label="Events" value={toggles.events} onToggle={() => toggle('events')} />
        </div>

      </section>

      {/* ─── Section 3: Platform Info ─── */}
      <section className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 space-y-5">
        <div className="flex items-center gap-3 pb-3 border-b border-zinc-700">
          <Shield className="w-5 h-5 text-yellow-500" />
          <div>
            <h4 className="text-sm font-bold text-white uppercase tracking-widest">Platform Configuration</h4>
            <p className="text-[10px] text-zinc-500 mt-0.5">System-level settings and information</p>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-4 text-xs">
          <div className="space-y-1">
            <p className="text-[9px] text-zinc-500 uppercase font-bold">Platform</p>
            <p className="text-white font-bold">Dtached Football</p>
          </div>
          <div className="space-y-1">
            <p className="text-[9px] text-zinc-500 uppercase font-bold">Environment</p>
            <p className="text-green-400 font-bold">Production</p>
          </div>
          <div className="space-y-1">
            <p className="text-[9px] text-zinc-500 uppercase font-bold">Roles</p>
            <div className="flex flex-wrap gap-1 mt-1">
              {['ADMIN', 'STAFF', 'COACH', 'TEAM_MANAGER', 'PLAYER'].map(r => (
                <span key={r} className="px-2 py-0.5 bg-zinc-900 border border-zinc-700 rounded-full text-[9px] text-zinc-400 font-bold">{r}</span>
              ))}
            </div>
          </div>
          <div className="space-y-1">
            <p className="text-[9px] text-zinc-500 uppercase font-bold">Team Roles</p>
            <div className="flex flex-wrap gap-1 mt-1">
              {['HEAD_COACH', 'ASSISTANT_COACH', 'TEAM_MANAGER'].map(r => (
                <span key={r} className="px-2 py-0.5 bg-zinc-900 border border-zinc-700 rounded-full text-[9px] text-zinc-400 font-bold">{r}</span>
              ))}
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
