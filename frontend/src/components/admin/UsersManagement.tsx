import React, { useState, useEffect } from 'react';
import { Users, Search, Shield, Ban, CheckCircle, UserCircle, Trash2, Eye, X, ChevronDown, Edit3, Save, Lock, Key, LogIn, Inbox } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { api } from '../../lib/apiService';
import { formatStaffRole, roleColor } from '../../lib/utils';
import { timeAgo } from '../../lib/timeAgo';
import type { AdminUser, TeamMembership } from '../../types';
import { useLanguage } from '../../lib/LanguageContext';
import { useAuth } from '../../lib/AuthContext';
import { useToast } from '../../hooks/useToast';
import SupportInbox from './SupportInbox';

type SubTab = 'users' | 'support';

const roleBorderColor = (role: string) => {
  switch (role) {
    case 'ADMIN': return 'border-l-red-500';
    case 'STAFF': return 'border-l-purple-500';
    case 'COACH': return 'border-l-yellow-500';
    case 'TEAM_MANAGER': return 'border-l-orange-500';
    case 'PLAYER': return 'border-l-blue-500';
    default: return 'border-l-zinc-600';
  }
};

const roleAvatarBg = (role: string) => {
  switch (role) {
    case 'ADMIN': return 'bg-red-500/15 text-red-400';
    case 'STAFF': return 'bg-purple-500/15 text-purple-400';
    case 'COACH': return 'bg-yellow-500/15 text-yellow-500';
    case 'TEAM_MANAGER': return 'bg-orange-500/15 text-orange-400';
    case 'PLAYER': return 'bg-blue-500/15 text-blue-400';
    default: return 'bg-zinc-800 text-zinc-500';
  }
};

export default function UsersManagement() {
  const { t } = useLanguage();
  const auth = useAuth();
  const token = auth.token;
  const [subTab, setSubTab] = useState<SubTab>('users');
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

  const loadUsers = () => {
    api.admin.getUsers({
      role: roleFilter || undefined,
      search: searchQuery.trim() || undefined,
    })
      .then((data: AdminUser[]) => setUsers(data))
      .catch((err) => { console.warn('Failed to load users:', err.message); setUsers([]); })
      .finally(() => setLoading(false));
  };

  useEffect(() => { loadUsers(); }, [token, roleFilter]);

  const toggleActive = async (userId: number, isActive: boolean) => {
    if (isActive && !confirm(t('admin.users.suspend_confirm'))) return;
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

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* Premium Page Header */}
      <motion.div
        initial={{ opacity: 0, y: -10 }}
        animate={{ opacity: 1, y: 0 }}
        className="flex items-center justify-between flex-wrap gap-3"
      >
        <div className="flex items-center gap-3">
          <div className="p-2.5 bg-blue-500/10 border border-blue-500/20 rounded-xl">
            <Users className="w-5 h-5 text-blue-400" />
          </div>
          <div>
            <h2 className="text-lg font-bold text-white tracking-tight">{t('admin.users.title')}</h2>
            <p className="text-xs text-zinc-500">Manage accounts, roles, and support requests</p>
          </div>
        </div>
        <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest bg-zinc-900/60 border border-zinc-800/50 px-3 py-1.5 rounded-lg">{users.length} {t('admin.users.count')}</span>
      </motion.div>

      {/* Sub-Tab Bar */}
      <motion.div
        initial={{ opacity: 0, y: -5 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.05 }}
        className="inline-flex bg-zinc-900/60 backdrop-blur-sm p-1.5 rounded-2xl border border-zinc-800/50"
      >
        {([
          { key: 'users' as SubTab, label: t('admin.users.title'), icon: Users },
          { key: 'support' as SubTab, label: 'Support Inbox', icon: Inbox },
        ]).map((tab) => (
          <button
            key={tab.key}
            onClick={() => setSubTab(tab.key)}
            className={`flex items-center gap-2 px-5 py-2 rounded-xl text-sm font-medium transition-all ${
              subTab === tab.key
                ? 'bg-yellow-500 text-black shadow-lg shadow-yellow-500/20'
                : 'text-zinc-400 hover:text-white hover:bg-zinc-800/50'
            }`}
          >
            <tab.icon className="w-4 h-4" />
            {tab.label}
          </button>
        ))}
      </motion.div>

      {/* Support Inbox Sub-Tab */}
      {subTab === 'support' && (
        <motion.div
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.25 }}
        >
          <SupportInbox />
        </motion.div>
      )}

      {/* Manage Users Sub-Tab */}
      {subTab === 'users' && (
        <motion.div
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.25 }}
          className="space-y-6"
        >
          {loading ? (
            <div className="flex justify-center py-12">
              <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
            </div>
          ) : (
            <>
              {/* Filters */}
              <motion.div
                initial={{ opacity: 0, y: 8 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.1 }}
                className="flex items-center gap-3 flex-wrap"
              >
                <div className="relative flex-1 min-w-[200px]">
                  <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                  <input
                    type="text"
                    placeholder={t('admin.users.search_placeholder')}
                    value={searchQuery}
                    onChange={e => setSearchQuery(e.target.value)}
                    onKeyDown={e => e.key === 'Enter' && loadUsers()}
                    className="w-full pl-10 pr-4 py-2.5 bg-zinc-900 border border-zinc-800 rounded-xl text-sm text-white placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500 transition-colors"
                  />
                </div>
                <select
                  value={roleFilter}
                  onChange={e => setRoleFilter(e.target.value)}
                  className="bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-2.5 text-sm text-white focus:outline-none focus:border-yellow-500 transition-colors"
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
                  className="flex items-center gap-1.5 px-5 py-2.5 bg-yellow-500 text-black font-bold text-xs uppercase rounded-xl hover:bg-yellow-400 transition-all shadow-lg shadow-yellow-500/10"
                >
                  <Search className="w-3.5 h-3.5" /> {t('admin.users.search_btn')}
                </button>
              </motion.div>

              {/* User Inspect Drawer */}
              <AnimatePresence>
                {selectedUser && (
                  <motion.div
                    initial={{ opacity: 0, y: 12, scale: 0.98 }}
                    animate={{ opacity: 1, y: 0, scale: 1 }}
                    exit={{ opacity: 0, y: -8, scale: 0.98 }}
                    transition={{ duration: 0.25 }}
                    className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5"
                  >
                    <div className="flex items-center justify-between">
                      <h4 className="text-sm font-bold text-white flex items-center gap-2.5">
                        <div className="p-1.5 bg-yellow-500/10 border border-yellow-500/20 rounded-lg">
                          <Eye className="w-3.5 h-3.5 text-yellow-500" />
                        </div>
                        {t('admin.users.user_detail')}
                      </h4>
                      <button onClick={() => setSelectedUser(null)} className="p-1.5 text-zinc-500 hover:text-white hover:bg-zinc-800 rounded-lg transition-all"><X className="w-4 h-4" /></button>
                    </div>

                    <div className="grid grid-cols-2 md:grid-cols-4 gap-4 text-xs">
                      <div className="space-y-1.5">
                        <div className="flex items-center gap-2">
                          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.users.name')}</p>
                          <button onClick={() => { if (!editingName) { setNameForm({ firstName: selectedUser.firstName || '', lastName: selectedUser.lastName || '' }); } setEditingName(!editingName); }} className="p-0.5 text-zinc-600 hover:text-yellow-500 transition-colors">
                            {editingName ? <X className="w-3 h-3" /> : <Edit3 className="w-3 h-3" />}
                          </button>
                        </div>
                        {editingName ? (
                          <div className="flex items-center gap-2">
                            <input className="bg-zinc-950/60 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-24 focus:outline-none focus:border-yellow-500 transition-colors" value={nameForm.firstName} onChange={e => setNameForm({...nameForm, firstName: e.target.value})} placeholder={t('admin.users.first')} />
                            <input className="bg-zinc-950/60 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white w-24 focus:outline-none focus:border-yellow-500 transition-colors" value={nameForm.lastName} onChange={e => setNameForm({...nameForm, lastName: e.target.value})} placeholder={t('admin.users.last')} />
                            <button onClick={saveUserName} className="p-1 text-yellow-500 hover:text-yellow-400 transition-colors"><Save className="w-3.5 h-3.5" /></button>
                          </div>
                        ) : (
                          <p className="text-white font-bold">{selectedUser.firstName} {selectedUser.lastName}</p>
                        )}
                      </div>
                      <div className="space-y-1.5">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.users.email')}</p>
                        <p className="text-zinc-300">{selectedUser.email}</p>
                      </div>
                      <div className="space-y-1.5">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.users.role')}</p>
                        <select
                          value={selectedUser.role || ''}
                          onChange={e => changeRole(selectedUser.id, e.target.value)}
                          className="bg-zinc-950/60 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white focus:outline-none focus:border-yellow-500 transition-colors"
                        >
                          <option value="ADMIN">{t('role.admin')}</option>
                          <option value="STAFF">{t('role.staff')}</option>
                          <option value="COACH">{t('role.coach')}</option>
                          <option value="TEAM_MANAGER">{t('role.team_manager')}</option>
                          <option value="PLAYER">{t('role.player')}</option>
                        </select>
                      </div>
                      <div className="space-y-1.5">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.users.status')}</p>
                        <div className="flex items-center gap-2 flex-wrap">
                          <span className={`text-[10px] font-bold uppercase ${selectedUser.isActive !== false ? 'text-green-400' : 'text-red-400'}`}>
                            {selectedUser.isActive !== false ? t('admin.users.active') : t('admin.users.suspended')}
                          </span>
                          {selectedUser.emailConfirmed && <span className="text-[9px] text-green-500 bg-green-500/10 border border-green-500/20 px-1.5 py-0.5 rounded-md font-medium">&#10003; {t('admin.users.email')}</span>}
                          {selectedUser.mustResetPassword && <span className="text-[9px] text-orange-400 bg-orange-500/10 border border-orange-500/20 px-1.5 py-0.5 rounded-md font-medium">{t('admin.users.reset_pw_required')}</span>}
                        </div>
                      </div>
                    </div>

                    {selectedUser.userTag && (
                      <p className="text-[10px] text-yellow-500 font-mono bg-yellow-500/5 border border-yellow-500/10 px-3 py-1.5 rounded-lg inline-block">Tag: {selectedUser.userTag}</p>
                    )}

                    {/* Team memberships */}
                    {selectedUser.teamMemberships?.length > 0 && (
                      <div className="space-y-2">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.users.team_memberships')}</p>
                        <div className="flex flex-wrap gap-2">
                          {selectedUser.teamMemberships.map((t: TeamMembership) => (
                            <span key={t.teamId} className="px-2.5 py-1 bg-zinc-950/50 border border-zinc-800 rounded-lg text-[10px] text-white font-medium">
                              {t.teamName} <span className="text-zinc-500">({formatStaffRole(t.role)})</span>
                            </span>
                          ))}
                        </div>
                      </div>
                    )}

                    {/* Player profile */}
                    {selectedUser.playerProfile && (
                      <div className="space-y-2">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-wider">{t('admin.users.player_profile')}</p>
                        <div className="flex gap-3 text-[10px] flex-wrap">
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

                    {/* Safe actions */}
                    <div className="flex flex-wrap gap-2 pt-3 border-t border-zinc-800/60">
                      <button onClick={() => { setResetPwOpen(!resetPwOpen); setTempPassword(''); }} className="flex items-center gap-1.5 px-3.5 py-1.5 bg-orange-500/10 text-orange-400 text-[10px] font-bold uppercase rounded-xl hover:bg-orange-500/20 border border-orange-500/20 transition-all">
                        <Key className="w-3 h-3" /> {t('admin.users.reset_password')}
                      </button>
                      {selectedUser.role !== 'ADMIN' && (
                        <button
                          onClick={async () => {
                            try { await auth.impersonate(selectedUser.id); } catch (e: unknown) { showToast(e instanceof Error ? e.message : t('admin.users.impersonation_failed'), 'error'); }
                          }}
                          className="flex items-center gap-1.5 px-3.5 py-1.5 bg-purple-500/10 text-purple-400 text-[10px] font-bold uppercase rounded-xl hover:bg-purple-500/20 border border-purple-500/20 transition-all"
                        >
                          <LogIn className="w-3 h-3" /> {t('admin.users.impersonate')}
                        </button>
                      )}
                    </div>

                    {/* Destructive actions — visually separated */}
                    <div className="flex flex-wrap gap-2 pt-3 border-t border-red-500/10">
                      <button onClick={() => toggleActive(selectedUser.id, selectedUser.isActive !== false)} className={`flex items-center gap-1.5 px-3.5 py-1.5 text-[10px] font-bold uppercase rounded-xl transition-all ${selectedUser.isActive !== false ? 'bg-red-500/10 text-red-400 hover:bg-red-500/20 border border-red-500/20' : 'bg-green-500/10 text-green-400 hover:bg-green-500/20 border border-green-500/20'}`}>
                        {selectedUser.isActive !== false ? <><Ban className="w-3 h-3" /> {t('admin.users.suspend')}</> : <><CheckCircle className="w-3 h-3" /> {t('admin.users.activate')}</>}
                      </button>
                      <button onClick={() => deleteUser(selectedUser.id)} className="flex items-center gap-1.5 px-3.5 py-1.5 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-xl hover:bg-red-500/20 border border-red-500/20 transition-all">
                        <Trash2 className="w-3 h-3" /> {t('admin.users.delete')}
                      </button>
                    </div>

                    {/* Password Reset Card */}
                    <AnimatePresence>
                      {resetPwOpen && (
                        <motion.div
                          initial={{ opacity: 0, height: 0 }}
                          animate={{ opacity: 1, height: 'auto' }}
                          exit={{ opacity: 0, height: 0 }}
                          className="overflow-hidden"
                        >
                          <div className="flex items-center gap-2.5 bg-zinc-950/40 backdrop-blur-sm border border-orange-500/15 rounded-xl p-3">
                            <Lock className="w-4 h-4 text-orange-400 shrink-0" />
                            <input
                              type="text"
                              placeholder={t('admin.users.temp_password')}
                              value={tempPassword}
                              onChange={e => setTempPassword(e.target.value)}
                              className="flex-1 bg-zinc-900 border border-zinc-800 rounded-xl px-3 py-1.5 text-xs text-white placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500 transition-colors"
                            />
                            <button
                              onClick={() => resetPassword(selectedUser.id)}
                              disabled={resetPwSaving || tempPassword.length < 8}
                              className="px-4 py-1.5 bg-orange-500 text-zinc-950 text-[10px] font-bold uppercase rounded-xl hover:bg-orange-400 disabled:opacity-50 transition-all shadow-lg shadow-orange-500/10"
                            >
                              {resetPwSaving ? t('admin.users.saving') : t('admin.users.set_password')}
                            </button>
                          </div>
                        </motion.div>
                      )}
                    </AnimatePresence>
                  </motion.div>
                )}
              </AnimatePresence>

              {/* Users Table */}
              <motion.div
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ delay: 0.15 }}
                className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden"
              >
                <div className="overflow-x-auto">
                  <table className="w-full">
                    <thead>
                      <tr className="border-b border-zinc-800/60">
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.name')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.role')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.email')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.status')}</th>
                        <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.joined')}</th>
                        <th className="text-right py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.users.actions')}</th>
                      </tr>
                    </thead>
                    <tbody>
                      {users.map((u: AdminUser, idx: number) => (
                        <motion.tr
                          key={u.id}
                          initial={{ opacity: 0, x: -10 }}
                          animate={{ opacity: 1, x: 0 }}
                          transition={{ delay: idx * 0.03, duration: 0.25 }}
                          className={`border-b border-zinc-800/30 hover:bg-zinc-800/20 transition-colors border-l-2 ${roleBorderColor(u.role)}`}
                        >
                          <td className="py-3 px-4">
                            <div className="flex items-center gap-3">
                              <div className={`w-8 h-8 rounded-full flex items-center justify-center ${roleAvatarBg(u.role)}`}>
                                <UserCircle className="w-4 h-4" />
                              </div>
                              <span className="text-sm font-bold text-white">
                                {u.firstName} {u.lastName}
                              </span>
                            </div>
                          </td>
                          <td className="py-3 px-4">
                            <span className={`px-2.5 py-0.5 rounded-full text-[9px] font-black uppercase border ${
                              u.role === 'ADMIN' ? 'bg-red-500/10 text-red-400 border-red-500/20' :
                              u.role === 'COACH' ? 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20' :
                              u.role === 'PLAYER' ? 'bg-blue-500/10 text-blue-400 border-blue-500/20' :
                              u.role === 'STAFF' ? 'bg-purple-500/10 text-purple-400 border-purple-500/20' :
                              u.role === 'TEAM_MANAGER' ? 'bg-orange-500/10 text-orange-400 border-orange-500/20' :
                              'bg-zinc-500/10 text-zinc-400 border-zinc-500/20'
                            }`}>
                              {u.role || 'UNSET'}
                            </span>
                          </td>
                          <td className="py-3 px-4">
                            <span className="text-xs text-zinc-400">{u.email}</span>
                            {u.emailConfirmed && (
                              <CheckCircle className="w-3 h-3 text-green-400 inline ml-1.5" />
                            )}
                          </td>
                          <td className="py-3 px-4">
                            <span className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[10px] font-bold uppercase ${
                              (u.isActive !== false)
                                ? 'text-green-400 bg-green-500/10'
                                : 'text-red-400 bg-red-500/10'
                            }`}>
                              <span className={`w-1.5 h-1.5 rounded-full ${(u.isActive !== false) ? 'bg-green-400' : 'bg-red-400'}`} />
                              {(u.isActive !== false) ? t('admin.users.active') : t('admin.users.suspended')}
                            </span>
                          </td>
                          <td className="py-3 px-4">
                            <span className="text-[10px] text-zinc-500">{u.createdAt ? timeAgo(u.createdAt) : '\u2014'}</span>
                          </td>
                          <td className="py-3 px-4 text-right">
                            <div className="flex gap-1.5 justify-end">
                              <button
                                onClick={() => inspectUser(u.id)}
                                className="px-2.5 py-1 text-[9px] font-bold uppercase rounded-lg bg-zinc-800/80 text-zinc-300 hover:bg-zinc-700 border border-zinc-700/50 hover:border-zinc-600 transition-all"
                              >
                                <Eye className="w-3 h-3 inline mr-0.5" /> {t('admin.users.inspect')}
                              </button>
                              <button
                                onClick={() => toggleActive(u.id, u.isActive !== false)}
                                className={`px-2.5 py-1 text-[9px] font-bold uppercase rounded-lg transition-all border ${
                                  (u.isActive !== false)
                                    ? 'bg-red-500/10 text-red-400 hover:bg-red-500/20 border-red-500/20'
                                    : 'bg-green-500/10 text-green-400 hover:bg-green-500/20 border-green-500/20'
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
                                className="px-2.5 py-1 text-[9px] font-bold uppercase rounded-lg bg-red-500/10 text-red-400 hover:bg-red-500/20 border border-red-500/20 transition-all"
                              >
                                <Trash2 className="w-3 h-3 inline" />
                              </button>
                              {u.role !== 'ADMIN' && (
                                <button
                                  onClick={async () => {
                                    try { await auth.impersonate(u.id); } catch (e: unknown) { showToast(e instanceof Error ? e.message : t('admin.users.impersonation_failed'), 'error'); }
                                  }}
                                  className="px-2.5 py-1 text-[9px] font-bold uppercase rounded-lg bg-purple-500/10 text-purple-400 hover:bg-purple-500/20 border border-purple-500/20 transition-all"
                                  title="Impersonate this user"
                                >
                                  <LogIn className="w-3 h-3 inline mr-0.5" />{t('admin.users.impersonate')}
                                </button>
                              )}
                            </div>
                          </td>
                        </motion.tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </motion.div>

              {users.length === 0 && (
                <motion.div
                  initial={{ opacity: 0, scale: 0.95 }}
                  animate={{ opacity: 1, scale: 1 }}
                  className="p-12 text-center bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 border-dashed"
                >
                  <Users className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
                  <p className="text-zinc-500 font-medium">{t('admin.users.no_users')}</p>
                </motion.div>
              )}
            </>
          )}
        </motion.div>
      )}
    </div>
  );
}
