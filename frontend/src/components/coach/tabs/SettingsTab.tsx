import type { Team, TeamStaffMember } from '../../../types';
import React, { useEffect, useState } from 'react';
import { motion } from 'motion/react';
import { User, Shield, Bell, CheckCircle, AlertTriangle, Lock, Save, Users, Eye, EyeOff, Trash2, ArrowRightLeft, Layers, HelpCircle, ChevronDown, ChevronRight } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { cn } from '../../../lib/utils';
import { useAuth } from '../../../lib/AuthContext';
import { API_URL as API } from '../../../lib/api';
import { formatRole } from '../../../lib/utils';
import SecuritySettings from '../../shared/SecuritySettings';
import { useOnboarding } from '../../../lib/onboarding/useOnboarding';
import { useLanguage } from '../../../lib/LanguageContext';

/* ─── Shared UI Components ─── */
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

const ToggleRow = ({ label, desc, checked, onChange }: { label: string; desc?: string; checked: boolean; onChange: (v: boolean) => void }) => (
  <div className="flex items-center justify-between py-3 border-b border-zinc-800/50 last:border-b-0">
    <div>
      <span className="text-sm text-zinc-300 font-medium">{label}</span>
      {desc && <p className="text-[10px] text-zinc-600 mt-0.5">{desc}</p>}
    </div>
    <button
      onClick={() => onChange(!checked)}
      className={`flex items-center gap-2 px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${checked ? 'bg-yellow-500/10 text-yellow-500' : 'bg-zinc-800 text-zinc-500'}`}
    >
      {checked ? <><Eye className="w-3 h-3" /> On</> : <><EyeOff className="w-3 h-3" /> Off</>}
    </button>
  </div>
);

/* ─── Profile Editor ─── */
function ProfileSection({ user, token, onSaved }: { user: { firstName?: string; lastName?: string; email?: string; photoUrl?: string; role?: string }; token: string | null; onSaved: () => void }) {
  const { t } = useLanguage();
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
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save profile');
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
      <SectionHeader icon={User} title={t('coach.settings.profile_title')} desc={t('coach.settings.profile_desc')} />
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <InputField label="First Name" value={form.firstName} onChange={v => { setForm(f => ({ ...f, firstName: v })); setSaved(false); }} placeholder="First name" />
        <InputField label="Last Name" value={form.lastName} onChange={v => { setForm(f => ({ ...f, lastName: v })); setSaved(false); }} placeholder="Last name" />
      </div>
      <InputField label="Email Address" value={user?.email || ''} disabled />
      <div className="flex items-center gap-2 text-xs text-zinc-500">
        <span className="text-[9px] font-black uppercase tracking-widest text-zinc-600">Role</span>
        <span className="text-yellow-500 font-bold">{formatRole(user?.role)}</span>
      </div>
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

/* ─── Managed Divisions (Toggleable with player guards) ─── */
function ManagedDivisionsSection({ teamId, token }: { teamId: number; token: string | null }) {
  const [allDivs, setAllDivs] = useState<{ id: number; name: string }[]>([]);
  const [managedIds, setManagedIds] = useState<Set<number>>(new Set());
  const [playerCounts, setPlayerCounts] = useState<Record<number, number>>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState('');
  const [blockedDiv, setBlockedDiv] = useState<{ id: number; name: string; count: number } | null>(null);

  useEffect(() => {
    if (!token || !teamId) return;
    setLoading(true);
    Promise.all([
      fetch(`${API}/teams/${teamId}/divisions`, { headers: { Authorization: `Bearer ${token}` } })
        .then(r => r.ok ? r.json() : []),
      fetch(`${API}/coach/managed-divisions?teamId=${teamId}`, { headers: { Authorization: `Bearer ${token}` } })
        .then(r => r.ok ? r.json() : []),
    ]).then(async ([all, managed]: [{ id: number; name: string }[], { id: number; name: string }[]]) => {
      setAllDivs(all);
      setManagedIds(new Set(managed.map(d => d.id)));
      const counts: Record<number, number> = {};
      await Promise.all(all.map(async (d: { id: number; name: string }) => {
        try {
          const r = await fetch(`${API}/divisions/${d.id}/players`, { headers: { Authorization: `Bearer ${token}` } });
          const players = r.ok ? await r.json() : [];
          counts[d.id] = Array.isArray(players) ? players.length : 0;
        } catch (err) { console.warn('Failed to load division player count:', (err as Error).message); counts[d.id] = 0; }
      }));
      setPlayerCounts(counts);
    }).catch((err) => { console.warn('Failed to load divisions:', err.message); }).finally(() => setLoading(false));
  }, [teamId, token]);

  const toggle = (div: { id: number; name: string }) => {
    const isCurrentlyOn = managedIds.has(div.id);
    if (isCurrentlyOn && (playerCounts[div.id] || 0) > 0) {
      setBlockedDiv({ id: div.id, name: div.name, count: playerCounts[div.id] });
      return;
    }
    setBlockedDiv(null);
    setManagedIds(prev => {
      const next = new Set(prev);
      if (next.has(div.id)) next.delete(div.id);
      else next.add(div.id);
      return next;
    });
    setSaved(false);
  };

  const save = async () => {
    if (!token) return;
    setSaving(true); setSaved(false); setError('');
    try {
      const res = await fetch(`${API}/coach/managed-divisions`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ teamId, divisionIds: Array.from(managedIds) }),
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || 'Failed to save');
      }
      setSaved(true);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save');
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
      <SectionHeader icon={Layers} title="My Divisions" desc="Select which divisions you manage" />
      {loading ? (
        <p className="text-xs text-zinc-500 animate-pulse">Loading...</p>
      ) : allDivs.length === 0 ? (
        <p className="text-xs text-zinc-500">No divisions created for this team yet.</p>
      ) : (
        <>
          <div className="flex flex-wrap gap-2">
            {allDivs.map(d => {
              const active = managedIds.has(d.id);
              const count = playerCounts[d.id] || 0;
              return (
                <button
                  key={d.id}
                  onClick={() => toggle(d)}
                  className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-black uppercase tracking-widest border transition-all ${
                    active
                      ? 'bg-yellow-500/15 border-yellow-500/30 text-yellow-500'
                      : 'bg-zinc-800/50 border-zinc-700/50 text-zinc-500 hover:border-zinc-600 hover:text-zinc-300'
                  }`}
                >
                  {d.name}
                  {count > 0 && (
                    <span className={`text-[9px] font-bold px-1.5 py-0.5 rounded-full ${
                      active ? 'bg-yellow-500/20 text-yellow-400' : 'bg-zinc-700 text-zinc-400'
                    }`}>
                      {count}
                    </span>
                  )}
                </button>
              );
            })}
          </div>

          {blockedDiv && (
            <div className="flex items-start gap-3 bg-red-500/10 border border-red-500/20 rounded-xl px-4 py-3">
              <AlertTriangle className="w-4 h-4 text-red-400 shrink-0 mt-0.5" />
              <div className="text-xs text-red-400">
                <p className="font-bold">Cannot disable {blockedDiv.name}</p>
                <p className="mt-1 text-red-400/80">
                  {blockedDiv.count} player{blockedDiv.count !== 1 ? 's' : ''} assigned to this division.
                  Move them to another division in the <span className="font-bold">Roster</span> tab before disabling.
                </p>
                <button onClick={() => setBlockedDiv(null)} className="mt-2 text-[10px] text-red-400 underline">Dismiss</button>
              </div>
            </div>
          )}

          {error && <ErrorBanner message={error} />}
          {saved && <SuccessBanner message="Division preferences saved." />}
          <button
            onClick={save}
            disabled={saving}
            className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60"
          >
            <Save className="w-3.5 h-3.5" /> {saving ? 'Saving...' : 'Save Divisions'}
          </button>
        </>
      )}
    </section>
  );
}

/* ─── Staff Division Assignments (Accordion per coach) ─── */
function StaffDivisionManager({ teamId, token }: { teamId: number; token: string | null }) {
  const [staff, setStaff] = useState<{ id: number; firstName: string; lastName: string; role: string }[]>([]);
  const [allDivs, setAllDivs] = useState<{ id: number; name: string }[]>([]);
  const [staffDivs, setStaffDivs] = useState<Record<number, Set<number>>>({});
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [savingId, setSavingId] = useState<number | null>(null);

  useEffect(() => {
    if (!token || !teamId) return;
    setLoading(true);
    Promise.all([
      fetch(`${API}/my/team/staff`, { headers: { Authorization: `Bearer ${token}` } })
        .then(r => r.ok ? r.json() : []),
      fetch(`${API}/teams/${teamId}/divisions`, { headers: { Authorization: `Bearer ${token}` } })
        .then(r => r.ok ? r.json() : []),
    ]).then(async ([staffData, divData]: [Record<string, unknown>[], { id: number; name: string }[]]) => {
      setAllDivs(divData);
      const parsed = staffData.map((s: Record<string, unknown>) => ({
        id: s.id as number,
        firstName: (s.firstName || '') as string,
        lastName: (s.lastName || '') as string,
        role: (s.role || 'COACH') as string,
      }));
      setStaff(parsed);

      const map: Record<number, Set<number>> = {};
      await Promise.all(parsed.map(async (s) => {
        try {
          const r = await fetch(`${API}/staff/${s.id}/managed-divisions`, { headers: { Authorization: `Bearer ${token}` } });
          const divs: { id: number }[] = r.ok ? await r.json() : [];
          map[s.id] = new Set(divs.map(d => d.id));
        } catch (err) { console.warn('Failed to load staff divisions:', (err as Error).message); map[s.id] = new Set(); }
      }));
      setStaffDivs(map);
    }).catch((err) => { console.warn('Failed to load staff:', err.message); }).finally(() => setLoading(false));
  }, [teamId, token]);

  const toggleDiv = async (staffId: number, divId: number) => {
    const current = staffDivs[staffId] || new Set();
    const next = new Set(current);
    if (next.has(divId)) next.delete(divId);
    else next.add(divId);

    setStaffDivs(prev => ({ ...prev, [staffId]: next }));
    setSavingId(staffId);

    try {
      await fetch(`${API}/staff/${staffId}/managed-divisions`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ divisionIds: Array.from(next) }),
      });
    } catch { /* keep simple */ }
    setSavingId(null);
  };

  if (loading) return null;
  if (staff.length === 0) return null;

  return (
    <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
      <SectionHeader icon={Users} title="Staff Division Assignments" desc="Assign divisions to each coach" />
      <div className="space-y-2">
        {staff.map(s => {
          const isExpanded = expandedId === s.id;
          const managed = staffDivs[s.id] || new Set();
          const roleLabel = s.role.replace(/_/g, ' ');
          return (
            <div key={s.id} className="border border-zinc-800/50 rounded-xl overflow-hidden">
              <button
                onClick={() => setExpandedId(isExpanded ? null : s.id)}
                className="w-full flex items-center gap-3 px-4 py-3 bg-zinc-800/20 hover:bg-zinc-800/40 transition-colors text-left"
              >
                <div className="w-8 h-8 rounded-full bg-zinc-700 flex items-center justify-center text-[10px] font-bold text-zinc-300">
                  {s.firstName?.[0]}{s.lastName?.[0]}
                </div>
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-bold text-white truncate">{s.firstName} {s.lastName}</p>
                  <p className="text-[9px] text-zinc-500 uppercase tracking-widest">{roleLabel}</p>
                </div>
                <span className="text-[9px] text-zinc-500 shrink-0">{managed.size} div{managed.size !== 1 ? 's' : ''}</span>
                {isExpanded
                  ? <ChevronDown className="w-4 h-4 text-yellow-500 shrink-0" />
                  : <ChevronRight className="w-4 h-4 text-zinc-600 shrink-0" />}
              </button>

              {isExpanded && (
                <div className="px-4 py-3 bg-zinc-900/50 border-t border-zinc-800/30 space-y-2">
                  <p className="text-[10px] text-zinc-500">Toggle divisions this coach manages:</p>
                  <div className="flex flex-wrap gap-2">
                    {allDivs.map(d => {
                      const isOn = managed.has(d.id);
                      return (
                        <button
                          key={d.id}
                          onClick={() => toggleDiv(s.id, d.id)}
                          disabled={savingId === s.id}
                          className={`px-3 py-1.5 rounded-lg text-[10px] font-bold uppercase tracking-wider border transition-all disabled:opacity-50 ${
                            isOn
                              ? 'bg-yellow-500/15 border-yellow-500/30 text-yellow-500'
                              : 'bg-zinc-800 border-zinc-700 text-zinc-500 hover:border-zinc-600 hover:text-zinc-300'
                          }`}
                        >
                          {d.name}
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}
            </div>
          );
        })}
      </div>
    </section>
  );
}

/* ─── Danger Zone Component ─── */
function DangerZone({ team, token }: { team: Team; token: string | null }) {
  const [staffList, setStaffList] = useState<any[]>([]);
  const [selectedStaffId, setSelectedStaffId] = useState<number | null>(null);
  const [transferConfirm, setTransferConfirm] = useState('');
  const [transferring, setTransferring] = useState(false);
  const [transferMsg, setTransferMsg] = useState<{ text: string; ok: boolean } | null>(null);

  const [archiveConfirm, setArchiveConfirm] = useState('');
  const [archiving, setArchiving] = useState(false);
  const [archiveMsg, setArchiveMsg] = useState<{ text: string; ok: boolean } | null>(null);

  useEffect(() => {
    if (!token) return;
    fetch(`${API}/my/team/staff`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.json())
      .then((data: TeamStaffMember[]) => setStaffList(data.filter((s: TeamStaffMember) => s.role !== 'HEAD_COACH')))
      .catch((err) => { console.warn('Failed to load staff list:', err.message); });
  }, [token]);

  const handleTransfer = async () => {
    if (!selectedStaffId || !token) return;
    setTransferring(true);
    setTransferMsg(null);
    try {
      const res = await fetch(`${API}/my/team/staff/${selectedStaffId}/promote-head-coach`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || 'Failed to transfer leadership');
      setTransferMsg({ text: 'Leadership transferred. You are now an assistant.', ok: true });
      setTransferConfirm('');
      setSelectedStaffId(null);
    } catch (err: unknown) {
      setTransferMsg({ text: err instanceof Error ? err.message : 'Failed to transfer', ok: false });
    } finally {
      setTransferring(false);
    }
  };

  const handleArchive = async () => {
    if (!token) return;
    setArchiving(true);
    setArchiveMsg(null);
    try {
      const res = await fetch(`${API}/my/team/archive`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || 'Failed to archive team');
      setArchiveMsg({ text: 'Team archived. Contact an admin to restore it.', ok: true });
      setArchiveConfirm('');
    } catch (err: unknown) {
      setArchiveMsg({ text: err instanceof Error ? err.message : 'Failed to archive', ok: false });
    } finally {
      setArchiving(false);
    }
  };

  const teamName = team?.name || '';
  const canTransfer = transferConfirm.toLowerCase() === 'transfer' && selectedStaffId;
  const canArchive = archiveConfirm.toLowerCase() === teamName.toLowerCase() && teamName;

  return (
    <section className="bg-red-500/5 border border-red-500/20 rounded-2xl p-6 space-y-6">
      <div className="flex items-center gap-3 pb-3 border-b border-red-500/20">
        <AlertTriangle className="w-5 h-5 text-red-500" />
        <div>
          <h4 className="text-sm font-bold text-red-400 uppercase tracking-widest">Danger Zone</h4>
          <p className="text-[10px] text-red-500/60 mt-0.5">Actions here have significant consequences</p>
        </div>
      </div>

      {/* Transfer Leadership */}
      <div className="space-y-3">
        <div className="flex items-center gap-2">
          <ArrowRightLeft className="w-4 h-4 text-red-400" />
          <h5 className="text-sm font-bold text-white">Transfer Leadership</h5>
        </div>
        <p className="text-xs text-zinc-500">
          Transfer the Head Coach role to another staff member. You will become a Coach.
        </p>

        {staffList.length > 0 ? (
          <div className="space-y-3">
            <select
              value={selectedStaffId ?? ''}
              onChange={e => setSelectedStaffId(e.target.value ? Number(e.target.value) : null)}
              className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white focus:border-red-500/50 focus:outline-none"
            >
              <option value="">Select a staff member...</option>
              {staffList.map((s: TeamStaffMember) => (
                <option key={s.id} value={s.id}>
                  {s.firstName || ''} {s.lastName || ''} — {(s.role || '').replace(/_/g, ' ')}
                </option>
              ))}
            </select>

            {selectedStaffId && (
              <div className="space-y-2">
                <label className="text-[10px] text-red-400 uppercase font-bold tracking-widest">
                  Type TRANSFER to confirm
                </label>
                <input
                  value={transferConfirm}
                  onChange={e => setTransferConfirm(e.target.value)}
                  placeholder="TRANSFER"
                  className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white focus:border-red-500/50 focus:outline-none"
                />
                <button
                  onClick={handleTransfer}
                  disabled={!canTransfer || transferring}
                  className="flex items-center gap-2 px-5 py-2.5 bg-red-500/10 border border-red-500/30 text-red-400 text-[10px] font-black uppercase rounded-xl hover:bg-red-500/20 disabled:opacity-30 transition-all"
                >
                  <ArrowRightLeft className="w-3.5 h-3.5" />
                  {transferring ? 'Transferring...' : 'Transfer Leadership'}
                </button>
              </div>
            )}
          </div>
        ) : (
          <p className="text-xs text-zinc-600 italic">No other staff members to transfer to. Add staff in the Team tab first.</p>
        )}

        {transferMsg && (
          <div className={`flex items-center gap-2 p-3 rounded-xl text-xs ${transferMsg.ok ? 'bg-green-500/10 border border-green-500/20 text-green-400' : 'bg-red-500/10 border border-red-500/20 text-red-400'}`}>
            {transferMsg.ok ? <CheckCircle className="w-4 h-4" /> : <AlertTriangle className="w-4 h-4" />} {transferMsg.text}
          </div>
        )}
      </div>

      <div className="border-t border-red-500/10" />

      {/* Archive Team */}
      <div className="space-y-3">
        <div className="flex items-center gap-2">
          <Trash2 className="w-4 h-4 text-red-400" />
          <h5 className="text-sm font-bold text-white">Delete Team</h5>
        </div>
        <p className="text-xs text-zinc-500">
          This will archive <span className="text-white font-bold">{teamName}</span> and hide it from the platform.
          An admin can restore it if done in error. Players and staff records are preserved.
        </p>

        <div className="space-y-2">
          <label className="text-[10px] text-red-400 uppercase font-bold tracking-widest">
            Type the team name to confirm: <span className="text-red-300">{teamName}</span>
          </label>
          <input
            value={archiveConfirm}
            onChange={e => setArchiveConfirm(e.target.value)}
            placeholder={teamName}
            className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white focus:border-red-500/50 focus:outline-none"
          />
          <button
            onClick={handleArchive}
            disabled={!canArchive || archiving}
            className="flex items-center gap-2 px-5 py-2.5 bg-red-500 text-white text-[10px] font-black uppercase rounded-xl hover:bg-red-600 disabled:opacity-30 transition-all"
          >
            <Trash2 className="w-3.5 h-3.5" />
            {archiving ? 'Archiving...' : 'Delete Team'}
          </button>
        </div>

        {archiveMsg && (
          <div className={`flex items-center gap-2 p-3 rounded-xl text-xs ${archiveMsg.ok ? 'bg-green-500/10 border border-green-500/20 text-green-400' : 'bg-red-500/10 border border-red-500/20 text-red-400'}`}>
            {archiveMsg.ok ? <CheckCircle className="w-4 h-4" /> : <AlertTriangle className="w-4 h-4" />} {archiveMsg.text}
          </div>
        )}
      </div>
    </section>
  );
}

/* ═══════════════════════════════════════════════
 * Main Settings Tab — Split into Profile + Settings
 * ═══════════════════════════════════════════════ */
type SettingsSection = 'profile' | 'settings';

export default function SettingsTab({ team }: { team: Team }) {
  const { user, token, refreshUser, changePassword } = useAuth();
  const { t } = useLanguage();
  const { replayTour, state: onboardingState } = useOnboarding();
  const [section, setSection] = useState<SettingsSection>('profile');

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
    } catch (err: unknown) {
      setNotifError(err instanceof Error ? err.message : 'Failed to save notification settings');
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
    } catch (err: unknown) {
      setPwError(err instanceof Error ? err.message : 'Failed to update password');
    } finally {
      setPwSaving(false);
    }
  };

  const SECTIONS: { key: SettingsSection; label: string; icon: LucideIcon }[] = [
    { key: 'profile', label: t('coach.settings.profile_tab'), icon: User },
    { key: 'settings', label: t('coach.settings.settings_tab'), icon: Shield },
  ];

  return (
    <div className="space-y-6">

      {/* ── Section Switcher ── */}
      <div className="flex gap-1 bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-1">
        {SECTIONS.map((s) => {
          const active = section === s.key;
          return (
            <button
              key={s.key}
              onClick={() => setSection(s.key)}
              className={cn(
                "flex-1 flex items-center justify-center gap-2 px-4 py-2.5 rounded-lg text-xs font-black uppercase tracking-widest transition-all",
                active
                  ? "bg-yellow-500/10 text-yellow-500 border border-yellow-500/20"
                  : "text-zinc-500 hover:text-white hover:bg-zinc-800/50 border border-transparent"
              )}
            >
              <s.icon className="w-3.5 h-3.5" />
              {s.label}
            </button>
          );
        })}
      </div>

      {/* ── Profile Section ── */}
      {section === 'profile' && (
        <motion.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.3 }}
          className="space-y-6"
        >
          <ProfileSection user={user} token={token} onSaved={refreshUser} />

          {/* Password */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Lock} title={t('coach.settings.password_title')} desc={t('coach.settings.password_desc')} />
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

          {/* Two-Factor Auth & Passkeys */}
          <SecuritySettings />
        </motion.div>
      )}

      {/* ── Settings Section ── */}
      {section === 'settings' && (
        <motion.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.3 }}
          className="space-y-6"
        >
          {/* Notifications */}
          <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <SectionHeader icon={Bell} title={t('coach.settings.notifications_pref')} desc="Email alerts and platform notifications" />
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

          {/* Managed Divisions */}
          {team && <ManagedDivisionsSection teamId={team.id} token={token} />}
          {team && <StaffDivisionManager teamId={team.id} token={token} />}

          {/* Replay Tutorial */}
          <section className="bg-yellow-500/5 border border-yellow-500/20 rounded-2xl p-6 space-y-4">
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

          {/* Team Settings redirect */}
          {team && (
            <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
              <SectionHeader icon={Shield} title={`${team.name} Settings`} desc="Team-scoped configurations" />
              <div className="bg-blue-500/5 border border-blue-500/20 px-4 py-3 rounded-xl text-sm text-blue-400">
                Team settings (name, logo, division, invite code, managers) are in the <span className="font-bold">Team Profile</span> tab.
              </div>
            </section>
          )}

          {/* Danger Zone */}
          {team && <DangerZone team={team} token={token} />}
        </motion.div>
      )}
    </div>
  );
}
