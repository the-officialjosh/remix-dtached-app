import React, { useState, useEffect } from 'react';
import { Users, Search, Shield, Ban, CheckCircle, UserCircle, Trash2, Eye, X, ChevronDown, Edit3, Save, Lock, Key, LogIn, MessageSquare } from 'lucide-react';
import { api } from '../../lib/apiService';
import { formatStaffRole, roleColor, cn } from '../../lib/utils';
import SupportInbox from './SupportInbox';
import { timeAgo } from '../../lib/timeAgo';
import type { AdminUser, TeamMembership } from '../../types';
import { useLanguage } from '../../lib/LanguageContext';
import { useAuth } from '../../lib/AuthContext';
import { useToast } from '../../hooks/useToast';

export default function UsersManagement() {
  const { t } = useLanguage();
  const auth = useAuth();
  const token = auth.token;
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [loading, setLoading] = useState(true);
  const [roleFilter, setRoleFilter] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedUser, setSelectedUser] = useState<AdminUser | null>(null);
  const [inspectLoading, setInspectLoading] = useState(false);
  const { showToast, ToastOverlay } = useToast();
  const [editingName, setEditingName] = useState(false);
  const [nameForm, setNameForm] = useState({ firstName: '', lastName: '' });
  const [resetPwOpen, setResetPwOpen] = useState(false);
  const [tempPassword, setTempPassword] = useState('');
  const [resetPwSaving, setResetPwSaving] = useState(false);

  type UserSection = 'users' | 'support';
  const [section, setSection] = useState<UserSection>('users');

  const loadUsers = () => {
    api.admin.getUsers({
      role: roleFilter || undefined,
      search: searchQuery.trim() || undefined,
    })
      .then((data: AdminUser[]) => setUsers(data))
      .catch(() => setUsers([]))
      .finally(() => setLoading(false));
  };

  useEffect(() => { loadUsers(); }, [token, roleFilter]);

  const toggleActive = async (userId: number, isActive: boolean) => {
    await (isActive ? api.admin.deactivateUser(userId) : api.admin.activateUser(userId));
    loadUsers();
    showToast(isActive ? t('admin.users.toast_suspended') : t('admin.users.toast_activated'));
  };

  const deleteUser = async (userId: number) => {
    if (!confirm(t('admin.users.delete_confirm'))) return;
    try {
      await api.admin.deleteUser(userId);
      showToast(t('admin.users.toast_deleted')); loadUsers(); setSelectedUser(null);
    } catch { showToast(t('admin.users.toast_delete_failed'), 'error'); }
  };

  const inspectUser = async (userId: number) => {
    setInspectLoading(true);
    try {
      const data: AdminUser = await api.admin.getUserDetail(userId);
      setSelectedUser(data);
    } catch { showToast(t('admin.users.toast_load_failed'), 'error'); }
    setInspectLoading(false);
  };

  const saveUserName = async () => {
    if (!selectedUser) return;
    try {
      const updated: AdminUser = await api.admin.updateUser(selectedUser.id, { firstName: nameForm.firstName, lastName: nameForm.lastName });
      setSelectedUser(updated);
      setEditingName(false);
      showToast(t('admin.users.toast_name_updated'));
      loadUsers();
    } catch { showToast(t('admin.users.toast_name_failed'), 'error'); }
  };

  const changeRole = async (userId: number, newRole: string) => {
    try {
      await api.admin.changeUserRole(userId, { role: newRole });
      showToast(t('admin.users.toast_role_updated'));
      loadUsers();
      if (selectedUser?.id === userId) inspectUser(userId);
    } catch { showToast(t('admin.users.toast_role_failed'), 'error'); }
  };

  const resetPassword = async (userId: number) => {
    if (!tempPassword || tempPassword.length < 8) {
      showToast(t('admin.users.toast_pw_min'), 'error');
      return;
    }
    setResetPwSaving(true);
    try {
      await api.admin.adminResetPassword(userId, { newPassword: tempPassword });
      showToast(t('admin.users.toast_pw_reset'));
      setResetPwOpen(false);
      setTempPassword('');
      if (selectedUser?.id === userId) inspectUser(userId);
    } catch (e: unknown) {
      const msg = e instanceof Error ? e.message : 'Failed to reset password';
      showToast(msg, 'error');
    }
    setResetPwSaving(false);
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
      {ToastOverlay}

      <div className="flex gap-2 mb-6 overflow-x-auto">
        {([
          { key: 'users' as UserSection, label: 'Manage Users', icon: Users },
          { key: 'support' as UserSection, label: 'Support Inbox', icon: MessageSquare },
        ]).map(tab => (
          <button key={tab.key} onClick={() => setSection(tab.key)}
            className={cn("flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold uppercase tracking-widest transition-all whitespace-nowrap",
              section === tab.key ? "bg-yellow-500 text-black" : "bg-zinc-800 text-zinc-400 hover:text-white")}>
            <tab.icon className="w-3.5 h-3.5" /> {tab.label}
          </button>
        ))}
      </div>

      {section === 'users' && (<>
      <div className="flex items-center justify-between flex-wrap gap-3">
        <h3 className="text-lg font-bold text-white italic uppercase tracking-tighter flex items-center gap-2">
          <Users className="w-4 h-4 text-yellow-500" /> {t('admin.users.title')}
        </h3>
        <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest">{users.length} {t('admin.users.count')}</span>
      </div>

      {/* Filters */}
      <div className="flex items-center gap-3 flex-wrap">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
          <input
            type="text"
            placeholder={t('admin.users.search_placeholder')}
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
          <Search className="w-3 h-3" /> {t('admin.users.search_btn')}
        </button>
      </div>

      {/* User Inspect Drawer */}
      {selectedUser && (
        <div className="bg-zinc-800/80 border border-zinc-700 rounded-2xl p-6 space-y-4">
          <div className="flex items-center justify-between">
            <h4 className="text-sm font-black text-white uppercase tracking-widest flex items-center gap-2">
              <Eye className="w-4 h-4 text-yellow-500" /> {t('admin.users.user_detail')}
            </h4>
            <button onClick={() => setSelectedUser(null)} className="p-1 text-zinc-500 hover:text-white"><X className="w-4 h-4" /></button>
          </div>

          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 text-xs">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <p className="text-[9px] text-zinc-500 uppercase font-bold">{t('admin.users.name')}</p>
                <button onClick={() => { if (!editingName) { setNameForm({ firstName: selectedUser.firstName || '', lastName: selectedUser.lastName || '' }); } setEditingName(!editingName); }} className="p-0.5 text-zinc-600 hover:text-yellow-500">
                  {editingName ? <X className="w-3 h-3" /> : <Edit3 className="w-3 h-3" />}
                </button>
              </div>
              {editingName ? (
                <div className="flex items-center gap-2">
                  <input className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-24" value={nameForm.firstName} onChange={e => setNameForm({...nameForm, firstName: e.target.value})} placeholder={t('admin.users.first')} />
                  <input className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-24" value={nameForm.lastName} onChange={e => setNameForm({...nameForm, lastName: e.target.value})} placeholder={t('admin.users.last')} />
                  <button onClick={saveUserName} className="p-1 text-yellow-500 hover:text-yellow-400"><Save className="w-3.5 h-3.5" /></button>
                </div>
              ) : (
                <p className="text-white font-bold">{selectedUser.firstName} {selectedUser.lastName}</p>
              )}
            </div>
            <div className="space-y-1">
              <p className="text-[9px] text-zinc-500 uppercase font-bold">{t('admin.users.email')}</p>
              <p className="text-zinc-300">{selectedUser.email}</p>
            </div>
            <div className="space-y-1">
              <p className="text-[9px] text-zinc-500 uppercase font-bold">{t('admin.users.role')}</p>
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
              <p className="text-[9px] text-zinc-500 uppercase font-bold">{t('admin.users.status')}</p>
              <div className="flex items-center gap-2">
                <span className={`text-[10px] font-bold uppercase ${selectedUser.isActive !== false ? 'text-green-400' : 'text-red-400'}`}>
                  {selectedUser.isActive !== false ? t('admin.users.active') : t('admin.users.suspended')}
                </span>
                {selectedUser.emailConfirmed && <span className="text-[9px] text-green-500 bg-green-500/10 px-1.5 py-0.5 rounded">✓ {t('admin.users.email')}</span>}
                {selectedUser.mustResetPassword && <span className="text-[9px] text-orange-400 bg-orange-500/10 px-1.5 py-0.5 rounded">{t('admin.users.reset_pw_required')}</span>}
              </div>
            </div>
          </div>

          {selectedUser.userTag && (
            <p className="text-[10px] text-yellow-500 font-mono">Tag: {selectedUser.userTag}</p>
          )}

          {/* Team memberships */}
          {selectedUser.teamMemberships?.length > 0 && (
            <div className="space-y-1">
              <p className="text-[9px] text-zinc-500 uppercase font-bold">{t('admin.users.team_memberships')}</p>
              <div className="flex flex-wrap gap-2">
                {selectedUser.teamMemberships.map((t: TeamMembership) => (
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
              <p className="text-[9px] text-zinc-500 uppercase font-bold">{t('admin.users.player_profile')}</p>
              <div className="flex gap-3 text-[10px]">
                <span className="text-zinc-300">{t('admin.users.position')}: <span className="text-white font-bold">{selectedUser.playerProfile.position || t('admin.users.na')}</span></span>
                <span className="text-zinc-300">{t('admin.users.status')}: <span className="text-white font-bold">{selectedUser.playerProfile.status}</span></span>
                <span className="text-zinc-300">{t('admin.users.verified')}: <span className={selectedUser.playerProfile.isVerified ? 'text-green-400' : 'text-red-400'}>{selectedUser.playerProfile.isVerified ? t('admin.users.yes') : t('admin.users.no')}</span></span>
                {selectedUser.playerProfile.teamName && <span className="text-zinc-300">Team: <span className="text-yellow-500">{selectedUser.playerProfile.teamName}</span></span>}
                {(selectedUser.playerProfile.divisionName || selectedUser.playerProfile.division) && (
                  <span className="text-zinc-300">Division: <span className="text-blue-400 font-bold">{selectedUser.playerProfile.divisionName || selectedUser.playerProfile.division}</span></span>
                )}
              </div>
            </div>
          )}

          <div className="flex flex-wrap gap-2 pt-2 border-t border-zinc-700">
            <button onClick={() => toggleActive(selectedUser.id, selectedUser.isActive !== false)} className={`flex items-center gap-1 px-3 py-1.5 text-[10px] font-bold uppercase rounded-lg ${selectedUser.isActive !== false ? 'bg-red-500/10 text-red-400 hover:bg-red-500/20' : 'bg-green-500/10 text-green-400 hover:bg-green-500/20'}`}>
              {selectedUser.isActive !== false ? <><Ban className="w-3 h-3" /> {t('admin.users.suspend')}</> : <><CheckCircle className="w-3 h-3" /> {t('admin.users.activate')}</>}
            </button>
            <button onClick={() => { setResetPwOpen(!resetPwOpen); setTempPassword(''); }} className="flex items-center gap-1 px-3 py-1.5 bg-orange-500/10 text-orange-400 text-[10px] font-bold uppercase rounded-lg hover:bg-orange-500/20">
              <Key className="w-3 h-3" /> {t('admin.users.reset_password')}
            </button>
            <button onClick={() => deleteUser(selectedUser.id)} className="flex items-center gap-1 px-3 py-1.5 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-lg hover:bg-red-500/20">
              <Trash2 className="w-3 h-3" /> {t('admin.users.delete')}
            </button>
            {selectedUser.role !== 'ADMIN' && (
              <button
                onClick={async () => {
                  try { await auth.impersonate(selectedUser.id); } catch (e: unknown) { showToast(e instanceof Error ? e.message : t('admin.users.impersonation_failed'), 'error'); }
                }}
                className="flex items-center gap-1 px-3 py-1.5 bg-purple-500/10 text-purple-400 text-[10px] font-bold uppercase rounded-lg hover:bg-purple-500/20"
              >
                <LogIn className="w-3 h-3" /> {t('admin.users.impersonate')}
              </button>
            )}
          </div>

          {resetPwOpen && (
            <div className="flex items-center gap-2 mt-2">
              <Lock className="w-4 h-4 text-orange-400 shrink-0" />
              <input
                type="text"
                placeholder={t('admin.users.temp_password')}
                value={tempPassword}
                onChange={e => setTempPassword(e.target.value)}
                className="flex-1 bg-zinc-900 border border-zinc-700 rounded-lg px-3 py-1.5 text-xs text-white placeholder:text-zinc-600"
              />
              <button
                onClick={() => resetPassword(selectedUser.id)}
                disabled={resetPwSaving || tempPassword.length < 8}
                className="px-3 py-1.5 bg-orange-500 text-zinc-950 text-[10px] font-bold uppercase rounded-lg hover:bg-orange-400 disabled:opacity-50 transition-all"
              >
                {resetPwSaving ? t('admin.users.saving') : t('admin.users.set_password')}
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
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.name')}</th>
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.role')}</th>
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.email')}</th>
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.status')}</th>
              <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.joined')}</th>
              <th className="text-right py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.actions')}</th>
            </tr>
          </thead>
          <tbody>
            {users.map((u: AdminUser) => (
              <tr key={u.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                <td className="py-3 px-4">
                  <div className="flex items-center gap-3">
                    <div className="w-8 h-8 rounded-full bg-zinc-800 flex items-center justify-center">
                      <UserCircle className="w-4 h-4 text-zinc-500" />
                    </div>
                    <span className="text-sm font-bold text-white">
                      {u.firstName} {u.lastName}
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
                  {u.emailConfirmed && (
                    <CheckCircle className="w-3 h-3 text-green-400 inline ml-1" />
                  )}
                </td>
                <td className="py-3 px-4">
                  <span className={`text-[10px] font-bold uppercase ${
                    (u.isActive !== false)
                      ? 'text-green-400'
                      : 'text-red-400'
                  }`}>
                    {(u.isActive !== false) ? t('admin.users.active') : t('admin.users.suspended')}
                  </span>
                </td>
                <td className="py-3 px-4">
                  <span className="text-[10px] text-zinc-500">{u.createdAt ? timeAgo(u.createdAt) : '—'}</span>
                </td>
                <td className="py-3 px-4 text-right">
                  <div className="flex gap-1 justify-end">
                    <button
                      onClick={() => inspectUser(u.id)}
                      className="px-2 py-1 text-[9px] font-bold uppercase rounded-lg bg-zinc-800 text-zinc-300 hover:bg-zinc-700 transition-all"
                    >
                      <Eye className="w-3 h-3 inline mr-0.5" /> {t('admin.users.inspect')}
                    </button>
                    <button
                      onClick={() => toggleActive(u.id, u.isActive !== false)}
                      className={`px-2 py-1 text-[9px] font-bold uppercase rounded-lg transition-all ${
                        (u.isActive !== false)
                          ? 'bg-red-500/10 text-red-400 hover:bg-red-500/20'
                          : 'bg-green-500/10 text-green-400 hover:bg-green-500/20'
                      }`}
                    >
                      {(u.isActive !== false) ? (
                        <><Ban className="w-3 h-3 inline mr-0.5" />{t('admin.users.suspend')}</>
                      ) : (
                        <><CheckCircle className="w-3 h-3 inline mr-0.5" />{t('admin.users.activate')}</>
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
                          try { await auth.impersonate(u.id); } catch (e: unknown) { showToast(e instanceof Error ? e.message : t('admin.users.impersonation_failed'), 'error'); }
                        }}
                        className="px-2 py-1 text-[9px] font-bold uppercase rounded-lg bg-purple-500/10 text-purple-400 hover:bg-purple-500/20 transition-all"
                        title="Impersonate this user"
                      >
                        <LogIn className="w-3 h-3 inline mr-0.5" />{t('admin.users.impersonate')}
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
          <p className="text-zinc-500 font-medium">{t('admin.users.no_users')}</p>
        </div>
      )}
      </>)}

      {section === 'support' && <SupportInbox />}
    </div>
  );
}
