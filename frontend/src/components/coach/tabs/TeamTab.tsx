import React, { useEffect, useState } from 'react';
import { Edit3, Save, Shield, Check, Copy, AlertTriangle, Users, Trash2, ArrowRightLeft } from 'lucide-react';
import { API_URL as API, uploadImage } from '../../../lib/api';
import { formatStaffRole } from '../../../lib/utils';
import { useAuth } from '../../../lib/AuthContext';
import { useLanguage } from '../../../lib/LanguageContext';

export default function TeamTab({ team, onUpdate }: { team: any, onUpdate: () => void }) {
  const { t } = useLanguage();
  const [editing, setEditing] = useState(false);
  const [copied, setCopied] = useState(false);
  const [saving, setSaving] = useState(false);
  const [saveMessage, setSaveMessage] = useState('');
  const [profileForm, setProfileForm] = useState({
    name: team?.name || '',
    bio: team?.bio || '',
    city: team?.city || '',
    provinceState: team?.provinceState || team?.province_state || '',
    division: team?.division || 'Elite',
    logoUrl: team?.logo || team?.logoUrl || '',
  });

  const teamTag = team?.teamTag || team?.team_tag || '';
  const inviteCode = team?.inviteCode || team?.invite_code || '';
  const isLocked = team?.rosterLocked || false;
  const staffMembers = team?.staffMembers || [];
  const token = localStorage.getItem('dtached_token');
  const { user } = useAuth();
  const currentUserEmail = user?.email;
  const myStaff = staffMembers.find((s: any) => s.email === currentUserEmail);
  const isHeadCoach = myStaff?.role === 'HEAD_COACH';
  const authHeaders = { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` };

  // ── Role management actions (HEAD_COACH only) ──
  const [actionLoading, setActionLoading] = useState<number | null>(null);
  const [actionError, setActionError] = useState('');
  const [confirmRemove, setConfirmRemove] = useState<number | null>(null);
  const [confirmTransfer, setConfirmTransfer] = useState<number | null>(null);

  const changeRole = async (staffId: number, newRole: string) => {
    if (!token) return;
    setActionLoading(staffId); setActionError('');
    try {
      const res = await fetch(`${API}/my/team/staff/${staffId}/role`, {
        method: 'PUT', headers: authHeaders, body: JSON.stringify({ role: newRole }),
      });
      if (!res.ok) { const d = await res.json().catch(() => ({})); setActionError(d.message || 'Failed to change role'); return; }
      onUpdate();
    } catch { setActionError('Failed to change role'); }
    finally { setActionLoading(null); }
  };

  const removeStaffMember = async (staffId: number) => {
    if (!token) return;
    setActionLoading(staffId); setActionError('');
    try {
      const res = await fetch(`${API}/my/team/staff/${staffId}`, { method: 'DELETE', headers: authHeaders });
      if (!res.ok) { const d = await res.json().catch(() => ({})); setActionError(d.message || 'Failed to remove staff'); return; }
      setConfirmRemove(null);
      onUpdate();
    } catch { setActionError('Failed to remove staff'); }
    finally { setActionLoading(null); }
  };

  const transferLeadership = async (staffId: number) => {
    if (!token) return;
    setActionLoading(staffId); setActionError('');
    try {
      const res = await fetch(`${API}/my/team/staff/${staffId}/promote-head-coach`, { method: 'PUT', headers: authHeaders });
      if (!res.ok) { const d = await res.json().catch(() => ({})); setActionError(d.message || 'Failed to transfer leadership'); return; }
      setConfirmTransfer(null);
      onUpdate();
    } catch { setActionError('Failed to transfer leadership'); }
    finally { setActionLoading(null); }
  };

  useEffect(() => {
    setProfileForm({
      name: team?.name || '',
      bio: team?.bio || '',
      city: team?.city || '',
      provinceState: team?.provinceState || team?.province_state || '',
      division: team?.division || 'Elite',
      logoUrl: team?.logo || team?.logoUrl || '',
    });
  }, [team]);

  const copyCode = () => {
    if (inviteCode) {
      navigator.clipboard.writeText(inviteCode);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  };

  const handleLogoChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    try {
      const url = await uploadImage(file);
      setProfileForm((prev) => ({ ...prev, logoUrl: url }));
      setSaveMessage('');
    } catch (err: any) {
      setSaveMessage(err.message || 'Failed to upload logo');
    }
  };

  const saveProfile = async () => {
    if (!token) return;

    setSaving(true);
    setSaveMessage('');
    try {
      const res = await fetch(`${API}/my/team`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify(profileForm),
      });

      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || 'Failed to update team profile');
      }

      setEditing(false);
      setSaveMessage('Team profile updated.');
      onUpdate();
    } catch (err: any) {
      setSaveMessage(err.message || 'Failed to update team profile');
    } finally {
      setSaving(false);
    }
  };

  if (!team) return null;

  return (
    <div className="space-y-12">
      {/* Team Profile Section */}
      <section className="space-y-6">
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Team Profile</h3>
          {!editing ? (
            <button onClick={() => { setEditing(true); setSaveMessage(''); }} className="flex items-center gap-1.5 px-3 py-1.5 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-full hover:bg-zinc-700 transition-all">
              <Edit3 className="w-3 h-3" /> Edit Profile
            </button>
          ) : (
            <div className="flex gap-2">
              <button onClick={() => setEditing(false)} className="px-3 py-1.5 bg-zinc-800 text-zinc-400 text-[10px] font-bold uppercase rounded-full hover:bg-zinc-700">Cancel</button>
              <button onClick={saveProfile} disabled={saving} className="flex items-center gap-1 px-3 py-1.5 bg-yellow-500 text-black text-[10px] font-bold uppercase rounded-full hover:bg-yellow-400 disabled:opacity-60">
                <Save className="w-3 h-3" /> {saving ? 'Saving...' : 'Save Settings'}
              </button>
            </div>
          )}
        </div>

        <div className="flex items-center gap-6 mb-6">
          <div className="relative group">
            <div className="w-24 h-24 rounded-2xl bg-zinc-800 border-2 border-dashed border-zinc-700 flex items-center justify-center overflow-hidden">
              {profileForm.logoUrl ? (
                <img src={profileForm.logoUrl} alt="Team Logo" className="w-full h-full object-cover" />
              ) : (
                <Shield className="w-8 h-8 text-yellow-500/40" />
              )}
            </div>
            {editing && (
              <input
                type="file"
                accept="image/*"
                onChange={handleLogoChange}
                className="absolute inset-0 opacity-0 cursor-pointer"
              />
            )}
          </div>
          <div>
            <p className="text-sm font-bold text-white uppercase tracking-widest">Team Logo</p>
            <p className="text-xs text-zinc-500 mt-1">
              {editing ? 'Upload a new image to represent your team.' : 'Current team logo from the database.'}
            </p>
          </div>
        </div>

        <div className="space-y-4">
          <ProfileField label="Team Name" value={profileForm.name} editing={editing} onChange={(v) => setProfileForm({ ...profileForm, name: v })} />
          <ProfileField label="Division" value={profileForm.division} editing={editing} onChange={(v) => setProfileForm({ ...profileForm, division: v })} />
          <div className="grid grid-cols-2 gap-4">
            <ProfileField label="City" value={profileForm.city} editing={editing} onChange={(v) => setProfileForm({ ...profileForm, city: v })} />
            <ProfileField label="Province/State" value={profileForm.provinceState} editing={editing} onChange={(v) => setProfileForm({ ...profileForm, provinceState: v })} />
          </div>
          <ProfileField label="Description" value={profileForm.bio} editing={editing} multiline onChange={(v) => setProfileForm({ ...profileForm, bio: v })} />

          {/* Read-only fields */}
          <div className="pt-4 border-t border-zinc-800 space-y-3">
            <div>
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-1 block">Team Tag</label>
              <p className="text-sm text-yellow-500 font-mono font-bold bg-zinc-800/30 px-4 py-3 rounded-xl">{teamTag || 'Not assigned'}</p>
            </div>
            <div>
              <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-1 block">Team Status</label>
              <p className={`text-sm font-bold bg-zinc-800/30 px-4 py-3 rounded-xl ${team?.status === 'APPROVED' ? 'text-green-400' : 'text-orange-400'}`}>{team?.status || 'PENDING'}</p>
            </div>
          </div>
        </div>

        {saveMessage && (
          <div className={`px-4 py-3 rounded-xl border text-sm ${
            saveMessage === 'Team profile updated.'
              ? 'bg-green-500/10 border-green-500/20 text-green-400'
              : 'bg-red-500/10 border-red-500/20 text-red-400'
          }`}>
            {saveMessage}
          </div>
        )}
      </section>

      {/* Invite Code Section */}
      <section className="space-y-6 pt-6 border-t border-zinc-800">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Invite Code</h3>
        <p className="text-sm text-zinc-400">Share this code with players so they can send join requests to your team.</p>

        <div className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-8 text-center space-y-4">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Your Team Invite Code</p>
          <p className="text-4xl font-mono font-black text-yellow-500 tracking-[0.3em]">{inviteCode || 'N/A'}</p>
          <div className="flex justify-center gap-3">
            <button
              onClick={copyCode}
              className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold uppercase transition-all ${
                copied ? 'bg-green-500/10 text-green-400 border border-green-500/20' : 'bg-zinc-700 text-white hover:bg-zinc-600'
              }`}
            >
              {copied ? <><Check className="w-3.5 h-3.5" /> Copied!</> : <><Copy className="w-3.5 h-3.5" /> Copy Code</>}
            </button>
          </div>
        </div>

        {isLocked && (
          <div className="flex items-center gap-2 bg-red-500/5 border border-red-500/20 px-4 py-3 rounded-xl">
            <AlertTriangle className="w-4 h-4 text-red-400 shrink-0" />
            <p className="text-sm text-red-400">Your roster is locked. New joins are currently blocked.</p>
          </div>
        )}
      </section>

      {/* Team Staff & Role Management */}
      <section className="space-y-6 pt-6 border-t border-zinc-800">
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Team Staff</h3>
          <span className="text-xs font-bold text-zinc-500">{staffMembers.length} staff member{staffMembers.length === 1 ? '' : 's'}</span>
        </div>
        {staffMembers.length === 0 ? (
          <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl px-4 py-6 text-center text-sm text-zinc-500">
            No staff records are attached to this team yet.
          </div>
        ) : (
          <div className="space-y-3">
            {actionError && (
              <div className="flex items-center gap-2 bg-red-500/10 border border-red-500/20 px-3 py-2 rounded-lg">
                <AlertTriangle className="w-3 h-3 text-red-400" />
                <span className="text-xs text-red-400">{actionError}</span>
              </div>
            )}
            {staffMembers.map((staff: any) => {
              const isCurrentUser = staff.email === currentUserEmail;
              const roleLabel = formatStaffRole(staff.role);
              const roleColor = staff.role === 'HEAD_COACH' ? 'text-yellow-500 bg-yellow-500/10 border-yellow-500/20'
                : staff.role === 'ASSISTANT_COACH' ? 'text-blue-400 bg-blue-500/10 border-blue-500/20'
                : 'text-zinc-400 bg-zinc-700/50 border-zinc-600/50';
              const isLoading = actionLoading === staff.id;

              return (
                <div key={staff.id} className={`bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl ${isLoading ? 'opacity-60 pointer-events-none' : ''}`}>
                  <div className="flex items-center justify-between gap-4">
                    <div className="flex items-center gap-3 min-w-0">
                      <div className="w-10 h-10 rounded-xl bg-zinc-900 border border-zinc-700 overflow-hidden flex items-center justify-center">
                        {staff.photoUrl ? (
                          <img src={staff.photoUrl} alt={`${staff.firstName} ${staff.lastName}`} className="w-full h-full object-cover" />
                        ) : (
                          <Users className="w-4 h-4 text-zinc-500" />
                        )}
                      </div>
                      <div className="min-w-0">
                        <p className="text-sm font-bold text-white truncate">
                          {[staff.firstName, staff.lastName].filter(Boolean).join(' ') || staff.email}
                          {isCurrentUser && <span className="text-zinc-500 text-[9px] ml-1">(you)</span>}
                        </p>
                        <p className="text-[10px] text-zinc-500 uppercase tracking-widest mt-0.5">{staff.email}</p>
                      </div>
                    </div>
                    <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-1 rounded-lg border ${roleColor}`}>
                      {roleLabel}
                    </span>
                  </div>

                  {/* Role management controls — visible only to Head Coach, not for themselves */}
                  {isHeadCoach && !isCurrentUser && (
                    <div className="mt-3 pt-3 border-t border-zinc-700/50 space-y-2">
                      <div className="flex items-center gap-2">
                        <select
                          value={staff.role}
                          onChange={(e) => changeRole(staff.id, e.target.value)}
                          disabled={isLoading}
                          className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1.5 text-[10px] text-white font-bold uppercase outline-none cursor-pointer disabled:opacity-50"
                        >
                          <option value="ASSISTANT_COACH">{t('role.assistant_coach')}</option>
                          <option value="TEAM_MANAGER">{t('role.team_manager')}</option>
                        </select>

                        {/* Transfer Leadership — with inline confirm */}
                        {confirmTransfer === staff.id ? (
                          <div className="flex items-center gap-1">
                            <span className="text-[9px] text-yellow-500">Are you sure?</span>
                            <button onClick={() => transferLeadership(staff.id)} disabled={isLoading} className="px-2 py-1 bg-yellow-500 text-black text-[9px] font-bold uppercase rounded-lg">
                              Yes
                            </button>
                            <button onClick={() => setConfirmTransfer(null)} className="px-2 py-1 bg-zinc-700 text-zinc-300 text-[9px] font-bold uppercase rounded-lg">
                              No
                            </button>
                          </div>
                        ) : (
                          <button
                            onClick={() => setConfirmTransfer(staff.id)}
                            disabled={isLoading}
                            className="px-2 py-1.5 bg-yellow-500/10 text-yellow-500 text-[9px] font-bold uppercase rounded-lg hover:bg-yellow-500/20 transition-all border border-yellow-500/20 disabled:opacity-50"
                            title="Transfer Head Coach role to this person"
                          >
                            Transfer Leadership
                          </button>
                        )}

                        {/* Remove — with inline confirm */}
                        {confirmRemove === staff.id ? (
                          <div className="flex items-center gap-1 ml-auto">
                            <span className="text-[9px] text-red-400">Remove?</span>
                            <button onClick={() => removeStaffMember(staff.id)} disabled={isLoading} className="px-2 py-1 bg-red-500 text-white text-[9px] font-bold uppercase rounded-lg">
                              Yes
                            </button>
                            <button onClick={() => setConfirmRemove(null)} className="px-2 py-1 bg-zinc-700 text-zinc-300 text-[9px] font-bold uppercase rounded-lg">
                              No
                            </button>
                          </div>
                        ) : (
                          <button
                            onClick={() => setConfirmRemove(staff.id)}
                            disabled={isLoading}
                            className="px-2 py-1.5 bg-red-500/10 text-red-400 text-[9px] font-bold uppercase rounded-lg hover:bg-red-500/20 transition-all border border-red-500/20 ml-auto disabled:opacity-50"
                            title="Remove from team staff"
                          >
                            Remove
                          </button>
                        )}
                      </div>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
}

function ProfileField({ label, value, editing, onChange, multiline }: { label: string; value: string; editing: boolean; onChange: (v: string) => void; multiline?: boolean; }) {
  return (
    <div>
      <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mb-1 block">{label}</label>
      {editing ? (
        multiline ? (
          <textarea value={value} onChange={e => onChange(e.target.value)} rows={3} className="w-full bg-zinc-800 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white resize-none focus:border-yellow-500/50 focus:outline-none transition-colors" />
        ) : (
          <input value={value} onChange={e => onChange(e.target.value)} className="w-full bg-zinc-800 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:outline-none transition-colors" />
        )
      ) : (
        <p className="text-sm text-white bg-zinc-800/30 px-4 py-3 rounded-xl">{value || <span className="text-zinc-600">Not set</span>}</p>
      )}
    </div>
  );
}
