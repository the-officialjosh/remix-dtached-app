import React, { useState, useEffect } from 'react';
import { Users, Search, Shield, Ban, CheckCircle, UserCircle, Trash2, Eye, X, ChevronDown, Edit3, Save, Lock, Key, LogIn } from 'lucide-react';
import { API_URL as API } from '../../lib/api';
import { formatStaffRole } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { useAuth } from '../../lib/AuthContext';

export default function UsersManagement() {
  const { t } = useLanguage();
  const auth = useAuth();
  const [users, setUsers] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [roleFilter, setRoleFilter] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedUser, setSelectedUser] = useState<any>(null);
  const [inspectLoading, setInspectLoading] = useState(false);
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'error' } | null>(null);
  const [editingName, setEditingName] = useState(false);
  const [nameForm, setNameForm] = useState({ firstName: '', lastName: '' });
  const [resetPwOpen, setResetPwOpen] = useState(false);
  const [tempPassword, setTempPassword] = useState('');
  const [resetPwSaving, setResetPwSaving] = useState(false);
  const token = localStorage.getItem('dtached_token');
  const authHeaders = { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` };

  const showToast = (msg: string, type: 'success' | 'error' = 'success') => {
    setToast({ message: msg, type });
    setTimeout(() => setToast(null), 3000);
  };

  const loadUsers = () => {
    let url = `${API}/admin/users`;
    const params: string[] = [];
    if (roleFilter) params.push(`role=${roleFilter}`);
    if (searchQuery.trim()) params.push(`search=${encodeURIComponent(searchQuery.trim())}`);
    if (params.length) url += '?' + params.join('&');

    fetch(url, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : [])
      .then(setUsers)
      .catch(() => setUsers([]))
      .finally(() => setLoading(false));
  };

  useEffect(() => { loadUsers(); }, [token, roleFilter]);

  const toggleActive = async (userId: number, isActive: boolean) => {
    await fetch(`${API}/admin/users/${userId}/${isActive ? 'deactivate' : 'activate'}`, {
      method: 'PUT', headers: authHeaders,
    });
    loadUsers();
    showToast(isActive ? 'User suspended' : 'User activated');
  };

  const deleteUser = async (userId: number) => {
    if (!confirm('Permanently delete this user? This cannot be undone.')) return;
    try {
      const res = await fetch(`${API}/admin/users/${userId}`, { method: 'DELETE', headers: authHeaders });
      if (res.ok) { showToast('User deleted'); loadUsers(); setSelectedUser(null); }
      else showToast('Failed to delete user', 'error');
    } catch { showToast('Network error', 'error'); }
  };

  const inspectUser = async (userId: number) => {
    setInspectLoading(true);
    try {
      const res = await fetch(`${API}/admin/users/${userId}`, { headers: { Authorization: `Bearer ${token}` } });
      if (res.ok) setSelectedUser(await res.json());
    } catch { showToast('Failed to load user', 'error'); }
    setInspectLoading(false);
  };

  const saveUserName = async () => {
    if (!selectedUser) return;
    try {
      const res = await fetch(`${API}/admin/users/${selectedUser.id}`, {
        method: 'PUT', headers: authHeaders,
        body: JSON.stringify({ firstName: nameForm.firstName, lastName: nameForm.lastName }),
      });
      if (res.ok) {
        const updated = await res.json();
        setSelectedUser(updated);
        setEditingName(false);
        showToast('Name updated');
        loadUsers();
      } else showToast('Failed to update name', 'error');
    } catch { showToast('Network error', 'error'); }
  };

  const changeRole = async (userId: number, newRole: string) => {
    try {
      const res = await fetch(`${API}/admin/users/${userId}/role`, {
        method: 'PUT', headers: authHeaders,
        body: JSON.stringify({ role: newRole }),
      });
      if (res.ok) {
        showToast(`Role updated to ${newRole}`);
        loadUsers();
        if (selectedUser?.id === userId) inspectUser(userId);
      } else showToast('Failed to change role', 'error');
    } catch { showToast('Network error', 'error'); }
  };

  const resetPassword = async (userId: number) => {
    if (!tempPassword || tempPassword.length < 8) {
      showToast('Temporary password must be at least 8 characters', 'error');
      return;
    }
    setResetPwSaving(true);
    try {
      const res = await fetch(`${API}/admin/users/${userId}/reset-password`, {
        method: 'PUT', headers: authHeaders,
        body: JSON.stringify({ tempPassword }),
      });
      if (res.ok) {
        showToast('Password reset — user must change on next login');
        setResetPwOpen(false);
        setTempPassword('');
        if (selectedUser?.id === userId) inspectUser(userId);
      } else {
        const data = await res.json().catch(() => ({}));
        showToast(data.message || 'Failed to reset password', 'error');
      }
    } catch { showToast('Network error', 'error'); }
    setResetPwSaving(false);
  };

  const roleColor = (role: string) => {
    switch (role) {
      case 'ADMIN': return 'text-red-400 bg-red-500/10';
      case 'STAFF': return 'text-blue-400 bg-blue-500/10';
      case 'COACH': return 'text-yellow-500 bg-yellow-500/10';
      case 'TEAM_MANAGER': return 'text-orange-400 bg-orange-500/10';
      case 'PLAYER': return 'text-green-400 bg-green-500/10';
      default: return 'text-zinc-400 bg-zinc-500/10';
    }
  };

  if (loading) {
    return (
      <div className="flex justify-center py-8">
        <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {toast && (
        <div className={`fixed top-6 right-6 z-50 px-5 py-3 rounded-xl text-sm font-bold shadow-2xl ${toast.type === 'success' ? 'bg-green-500 text-black' : 'bg-red-500 text-white'}`}>
          {toast.message}
        </div>
      )}

      <div className="flex items-center justify-between flex-wrap gap-3">
        <h3 className="text-lg font-bold text-white italic uppercase tracking-tighter flex items-center gap-2">
          <Users className="w-4 h-4 text-yellow-500" /> User Management
        </h3>
        <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest">{users.length} Users</span>
      </div>

      {/* Filters */}
      <div className="flex items-center gap-3 flex-wrap">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
          <input
            type="text"
            placeholder="Search by name or email..."
            value={searchQuery}
            onChange={e => setSearchQuery(e.target.value)}
            onKeyDown={e => e.key === 'Enter' && loadUsers()}
            className="w-full pl-10 pr-4 py-2 bg-zinc-800 border border-zinc-700 rounded-xl text-sm text-white placeholder:text-zinc-600"
          />
        </div>
        <select
          value={roleFilter}
          onChange={e => setRoleFilter(e.target.value)}
          className="bg-zinc-800 border border-zinc-700 rounded-xl px-4 py-2 text-sm text-white"
        >
          <option value="">{t('filter.all_roles')}</option>
          <option value="ADMIN">{t('role.admin')}</option>
          <option value="STAFF">{t('role.staff')}</option>
          <option value="COACH">{t('role.coach')}</option>
          <option value="TEAM_MANAGER">{t('role.team_manager')}</option>
          <option value="PLAYER">{t('role.player')}</option>
        </select>
        <button
          onClick={loadUsers}
          className="flex items-center gap-1 px-4 py-2 bg-yellow-500 text-black font-bold text-xs uppercase rounded-xl hover:bg-yellow-400 transition-all"
        >
          <Search className="w-3 h-3" /> Search
        </button>
      </div>

      {/* User Inspect Drawer */}
      {selectedUser && (
        <div className="bg-zinc-800/80 border border-zinc-700 rounded-2xl p-6 space-y-4">
          <div className="flex items-center justify-between">
            <h4 className="text-sm font-black text-white uppercase tracking-widest flex items-center gap-2">
              <Eye className="w-4 h-4 text-yellow-500" /> User Detail
            </h4>
            <button onClick={() => setSelectedUser(null)} className="p-1 text-zinc-500 hover:text-white"><X className="w-4 h-4" /></button>
          </div>

          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 text-xs">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <p className="text-[9px] text-zinc-500 uppercase font-bold">Name</p>
                <button onClick={() => { if (!editingName) { setNameForm({ firstName: selectedUser.firstName || '', lastName: selectedUser.lastName || '' }); } setEditingName(!editingName); }} className="p-0.5 text-zinc-600 hover:text-yellow-500">
                  {editingName ? <X className="w-3 h-3" /> : <Edit3 className="w-3 h-3" />}
                </button>
              </div>
              {editingName ? (
                <div className="flex items-center gap-2">
                  <input className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-24" value={nameForm.firstName} onChange={e => setNameForm({...nameForm, firstName: e.target.value})} placeholder="First" />
                  <input className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-24" value={nameForm.lastName} onChange={e => setNameForm({...nameForm, lastName: e.target.value})} placeholder="Last" />
                  <button onClick={saveUserName} className="p-1 text-yellow-500 hover:text-yellow-400"><Save className="w-3.5 h-3.5" /></button>
                </div>
              ) : (
                <p className="text-white font-bold">{selectedUser.firstName} {selectedUser.lastName}</p>
              )}
            </div>
            <div className="space-y-1">
              <p className="text-[9px] text-zinc-500 uppercase font-bold">Email</p>
              <p className="text-zinc-300">{selectedUser.email}</p>
            </div>
            <div className="space-y-1">
              <p className="text-[9px] text-zinc-500 uppercase font-bold">Role</p>
              <select
                value={selectedUser.role || ''}
                onChange={e => changeRole(selectedUser.id, e.target.value)}
                className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white"
              >
                <option value="ADMIN">{t('role.admin')}</option>
                <option value="STAFF">{t('role.staff')}</option>
                <option value="COACH">{t('role.coach')}</option>
                <option value="TEAM_MANAGER">{t('role.team_manager')}</option>
                <option value="PLAYER">{t('role.player')}</option>
              </select>
            </div>
            <div className="space-y-1">
              <p className="text-[9px] text-zinc-500 uppercase font-bold">Status</p>
              <div className="flex items-center gap-2">
                <span className={`text-[10px] font-bold uppercase ${selectedUser.isActive !== false ? 'text-green-400' : 'text-red-400'}`}>
                  {selectedUser.isActive !== false ? 'Active' : 'Suspended'}
                </span>
                {selectedUser.emailConfirmed && <span className="text-[9px] text-green-500 bg-green-500/10 px-1.5 py-0.5 rounded">✓ Email</span>}
                {selectedUser.mustResetPassword && <span className="text-[9px] text-orange-400 bg-orange-500/10 px-1.5 py-0.5 rounded">Reset PW</span>}
              </div>
            </div>
          </div>

          {selectedUser.userTag && (
            <p className="text-[10px] text-yellow-500 font-mono">Tag: {selectedUser.userTag}</p>
          )}

          {/* Team memberships */}
          {selectedUser.teamMemberships?.length > 0 && (
            <div className="space-y-1">
              <p className="text-[9px] text-zinc-500 uppercase font-bold">Team Memberships</p>
              <div className="flex flex-wrap gap-2">
                {selectedUser.teamMemberships.map((t: any) => (
                  <span key={t.teamId} className="px-2 py-1 bg-zinc-900 border border-zinc-700 rounded-lg text-[10px] text-white">
                    {t.teamName} <span className="text-zinc-500">({formatStaffRole(t.role)})</span>
                  </span>
                ))}
              </div>
            </div>
          )}

          {/* Player profile */}
          {selectedUser.playerProfile && (
            <div className="space-y-1">
              <p className="text-[9px] text-zinc-500 uppercase font-bold">Player Profile</p>
              <div className="flex gap-3 text-[10px]">
                <span className="text-zinc-300">Position: <span className="text-white font-bold">{selectedUser.playerProfile.position || 'N/A'}</span></span>
                <span className="text-zinc-300">Status: <span className="text-white font-bold">{selectedUser.playerProfile.status}</span></span>
                <span className="text-zinc-300">Verified: <span className={selectedUser.playerProfile.isVerified ? 'text-green-400' : 'text-red-400'}>{selectedUser.playerProfile.isVerified ? 'Yes' : 'No'}</span></span>
                {selectedUser.playerProfile.teamName && <span className="text-zinc-300">Team: <span className="text-yellow-500">{selectedUser.playerProfile.teamName}</span></span>}
                {(selectedUser.playerProfile.divisionName || selectedUser.playerProfile.division) && (
                  <span className="text-zinc-300">Division: <span className="text-blue-400 font-bold">{selectedUser.playerProfile.divisionName || selectedUser.playerProfile.division}</span></span>
                )}
              </div>
            </div>
          )}

          <div className="flex flex-wrap gap-2 pt-2 border-t border-zinc-700">
            <button onClick={() => toggleActive(selectedUser.id, selectedUser.isActive !== false)} className={`flex items-center gap-1 px-3 py-1.5 text-[10px] font-bold uppercase rounded-lg ${selectedUser.isActive !== false ? 'bg-red-500/10 text-red-400 hover:bg-red-500/20' : 'bg-green-500/10 text-green-400 hover:bg-green-500/20'}`}>
              {selectedUser.isActive !== false ? <><Ban className="w-3 h-3" /> Suspend</> : <><CheckCircle className="w-3 h-3" /> Activate</>}
            </button>
            <button onClick={() => { setResetPwOpen(!resetPwOpen); setTempPassword(''); }} className="flex items-center gap-1 px-3 py-1.5 bg-orange-500/10 text-orange-400 text-[10px] font-bold uppercase rounded-lg hover:bg-orange-500/20">
              <Key className="w-3 h-3" /> Reset Password
            </button>
            <button onClick={() => deleteUser(selectedUser.id)} className="flex items-center gap-1 px-3 py-1.5 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-lg hover:bg-red-500/20">
              <Trash2 className="w-3 h-3" /> Delete User
            </button>
            {selectedUser.role !== 'ADMIN' && (
              <button
                onClick={async () => {
                  try { await auth.impersonate(selectedUser.id); } catch (e: any) { showToast(e.message || 'Impersonation failed', 'error'); }
                }}
                className="flex items-center gap-1 px-3 py-1.5 bg-purple-500/10 text-purple-400 text-[10px] font-bold uppercase rounded-lg hover:bg-purple-500/20"
              >
                <LogIn className="w-3 h-3" /> Impersonate
              </button>
            )}
          </div>

          {resetPwOpen && (
            <div className="flex items-center gap-2 mt-2">
              <Lock className="w-4 h-4 text-orange-400 shrink-0" />
              <input
                type="text"
                placeholder="Temporary password (min 8 chars)"
                value={tempPassword}
                onChange={e => setTempPassword(e.target.value)}
                className="flex-1 bg-zinc-900 border border-zinc-700 rounded-lg px-3 py-1.5 text-xs text-white placeholder:text-zinc-600"
              />
              <button
                onClick={() => resetPassword(selectedUser.id)}
                disabled={resetPwSaving || tempPassword.length < 8}
                className="px-3 py-1.5 bg-orange-500 text-black text-[10px] font-bold uppercase rounded-lg hover:bg-orange-400 disabled:opacity-50 transition-all"
              >
                {resetPwSaving ? 'Saving...' : 'Set Password'}
              </button>
            </div>
          )}
        </div>
      )}

      {/* Users Table */}
      <div className="overflow-x-auto">
        <table className="w-full">
          <thead>
            <tr className="border-b border-zinc-800">
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">User</th>
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Role</th>
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Email</th>
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Status</th>
              <th className="text-right py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Actions</th>
            </tr>
          </thead>
          <tbody>
            {users.map((u: any) => (
              <tr key={u.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                <td className="py-3 px-4">
                  <div className="flex items-center gap-3">
                    <div className="w-8 h-8 rounded-full bg-zinc-800 flex items-center justify-center">
                      <UserCircle className="w-4 h-4 text-zinc-500" />
                    </div>
                    <span className="text-sm font-bold text-white">
                      {u.first_name || u.firstName} {u.last_name || u.lastName}
                    </span>
                  </div>
                </td>
                <td className="py-3 px-4">
                  <span className={`px-2 py-0.5 rounded-full text-[9px] font-black uppercase ${roleColor(u.role)}`}>
                    {u.role || 'UNSET'}
                  </span>
                </td>
                <td className="py-3 px-4">
                  <span className="text-xs text-zinc-400">{u.email}</span>
                  {(u.email_confirmed || u.emailConfirmed) && (
                    <CheckCircle className="w-3 h-3 text-green-400 inline ml-1" />
                  )}
                </td>
                <td className="py-3 px-4">
                  <span className={`text-[10px] font-bold uppercase ${
                    (u.is_active !== false && u.isActive !== false)
                      ? 'text-green-400'
                      : 'text-red-400'
                  }`}>
                    {(u.is_active !== false && u.isActive !== false) ? 'Active' : 'Suspended'}
                  </span>
                </td>
                <td className="py-3 px-4 text-right">
                  <div className="flex gap-1 justify-end">
                    <button
                      onClick={() => inspectUser(u.id)}
                      className="px-2 py-1 text-[9px] font-bold uppercase rounded-lg bg-zinc-800 text-zinc-300 hover:bg-zinc-700 transition-all"
                    >
                      <Eye className="w-3 h-3 inline mr-0.5" /> Inspect
                    </button>
                    <button
                      onClick={() => toggleActive(u.id, u.is_active !== false && u.isActive !== false)}
                      className={`px-2 py-1 text-[9px] font-bold uppercase rounded-lg transition-all ${
                        (u.is_active !== false && u.isActive !== false)
                          ? 'bg-red-500/10 text-red-400 hover:bg-red-500/20'
                          : 'bg-green-500/10 text-green-400 hover:bg-green-500/20'
                      }`}
                    >
                      {(u.is_active !== false && u.isActive !== false) ? (
                        <><Ban className="w-3 h-3 inline mr-0.5" />Suspend</>
                      ) : (
                        <><CheckCircle className="w-3 h-3 inline mr-0.5" />Activate</>
                      )}
                    </button>
                    <button
                      onClick={() => deleteUser(u.id)}
                      className="px-2 py-1 text-[9px] font-bold uppercase rounded-lg bg-red-500/10 text-red-400 hover:bg-red-500/20 transition-all"
                    >
                      <Trash2 className="w-3 h-3 inline" />
                    </button>
                    {u.role !== 'ADMIN' && (
                      <button
                        onClick={async () => {
                          try { await auth.impersonate(u.id); } catch (e: any) { showToast(e.message || 'Failed', 'error'); }
                        }}
                        className="px-2 py-1 text-[9px] font-bold uppercase rounded-lg bg-purple-500/10 text-purple-400 hover:bg-purple-500/20 transition-all"
                        title="Impersonate this user"
                      >
                        <LogIn className="w-3 h-3 inline mr-0.5" />Login As
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {users.length === 0 && (
        <div className="p-12 text-center bg-zinc-900/30 rounded-3xl border border-zinc-800 border-dashed">
          <Users className="w-10 h-10 text-zinc-800 mx-auto mb-3" />
          <p className="text-zinc-500 font-medium">No users found.</p>
        </div>
      )}
    </div>
  );
}
