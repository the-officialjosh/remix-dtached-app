import React, { useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import {
  Shield, Ban, CheckCircle, Trash2, Edit3, Save, X, Lock, Key, LogIn, AlertTriangle, Mail, Users,
} from 'lucide-react';
import { api } from '../../../../lib/api';
import { formatStaffRole } from '../../../../lib/utils';
import { timeAgo } from '../../../../lib/timeAgo';
import { useLanguage } from '../../../../lib/LanguageContext';
import { useAuth } from '../../../../lib/AuthContext';
import { useToast } from '../../../../hooks/useToast';
import type { AdminUser, TeamMembership } from '../../../../types';

interface AccountTabProps {
  user: AdminUser;
  onUserChange: (updated: AdminUser) => void;
  onUserDeleted: () => void;
}

export function AccountTab({ user, onUserChange, onUserDeleted }: AccountTabProps) {
  const { t } = useLanguage();
  const auth = useAuth();
  const { showToast, ToastOverlay } = useToast();

  const [editingName, setEditingName] = useState(false);
  const [nameForm, setNameForm] = useState({ firstName: '', lastName: '' });
  const [resetPwOpen, setResetPwOpen] = useState(false);
  const [tempPassword, setTempPassword] = useState('');
  const [resetPwSaving, setResetPwSaving] = useState(false);
  const [emailComposeOpen, setEmailComposeOpen] = useState(false);
  const [emailForm, setEmailForm] = useState({ subject: '', body: '' });
  const [emailSending, setEmailSending] = useState(false);
  const [emailSent, setEmailSent] = useState(false);

  const refreshUser = async () => {
    try {
      const data: AdminUser = await api.admin.getUserDetail(user.id);
      onUserChange(data);
    } catch {
      showToast(t('admin.users.toast_load_failed'), 'error');
    }
  };

  const saveName = async () => {
    try {
      const updated: AdminUser = await api.admin.updateUser(user.id, {
        firstName: nameForm.firstName,
        lastName: nameForm.lastName,
      });
      onUserChange(updated);
      setEditingName(false);
      showToast(t('admin.users.toast_name_updated'));
    } catch {
      showToast(t('admin.users.toast_name_failed'), 'error');
    }
  };

  const changeRole = async (newRole: string) => {
    try {
      await api.admin.changeUserRole(user.id, { role: newRole });
      showToast(t('admin.users.toast_role_updated'));
      refreshUser();
    } catch {
      showToast(t('admin.users.toast_role_failed'), 'error');
    }
  };

  const toggleActive = async () => {
    const isActive = user.isActive !== false;
    if (isActive && !confirm(t('admin.users.suspend_confirm'))) return;
    await (isActive ? api.admin.deactivateUser(user.id) : api.admin.activateUser(user.id));
    showToast(isActive ? t('admin.users.toast_suspended') : t('admin.users.toast_activated'));
    refreshUser();
  };

  const deleteUser = async () => {
    if (!confirm(t('admin.users.delete_confirm'))) return;
    try {
      await api.admin.deleteUser(user.id);
      showToast(t('admin.users.toast_deleted'));
      onUserDeleted();
    } catch {
      showToast(t('admin.users.toast_delete_failed'), 'error');
    }
  };

  const resetPassword = async () => {
    if (!tempPassword || tempPassword.length < 8) {
      showToast(t('admin.users.toast_pw_min'), 'error');
      return;
    }
    setResetPwSaving(true);
    try {
      await api.admin.adminResetPassword(user.id, { newPassword: tempPassword });
      showToast(t('admin.users.toast_pw_reset'));
      setResetPwOpen(false);
      setTempPassword('');
      refreshUser();
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.users.toast_pw_failed'), 'error');
    }
    setResetPwSaving(false);
  };

  const sendEmail = async () => {
    if (!emailForm.subject || !emailForm.body) return;
    setEmailSending(true);
    setEmailSent(false);
    try {
      await api.admin.sendIndividualEmail({ userId: user.id, subject: emailForm.subject, body: emailForm.body });
      setEmailSent(true);
      setEmailForm({ subject: '', body: '' });
    } catch {
      showToast(t('admin.people.email_failed'), 'error');
    }
    setEmailSending(false);
  };

  const impersonate = async () => {
    try {
      await auth.impersonate(user.id);
    } catch (e: unknown) {
      showToast(e instanceof Error ? e.message : t('admin.users.impersonation_failed'), 'error');
    }
  };

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* Name row with inline edit */}
      <div className="flex items-center gap-2">
        {editingName ? (
          <div className="flex items-center gap-2">
            <input
              className="bg-zinc-950/60 border border-zinc-700 rounded-lg px-2 py-1 text-sm text-white w-28 focus:outline-none focus:border-yellow-500 transition-colors"
              value={nameForm.firstName}
              onChange={e => setNameForm({ ...nameForm, firstName: e.target.value })}
              placeholder={t('admin.users.first')}
            />
            <input
              className="bg-zinc-950/60 border border-zinc-700 rounded-lg px-2 py-1 text-sm text-white w-28 focus:outline-none focus:border-yellow-500 transition-colors"
              value={nameForm.lastName}
              onChange={e => setNameForm({ ...nameForm, lastName: e.target.value })}
              placeholder={t('admin.users.last')}
            />
            <button onClick={saveName} className="p-1 text-yellow-500 hover:text-yellow-400 transition-colors" aria-label={t('common.save')}>
              <Save className="w-4 h-4" />
            </button>
            <button onClick={() => setEditingName(false)} className="p-1 text-zinc-500 hover:text-white transition-colors" aria-label={t('common.cancel')}>
              <X className="w-4 h-4" />
            </button>
          </div>
        ) : (
          <>
            <h4 className="text-base font-bold text-white">{user.firstName} {user.lastName}</h4>
            <button
              onClick={() => { setNameForm({ firstName: user.firstName || '', lastName: user.lastName || '' }); setEditingName(true); }}
              className="p-0.5 text-zinc-600 hover:text-yellow-500 transition-colors"
              aria-label={t('admin.people.edit_name')}
            >
              <Edit3 className="w-3.5 h-3.5" />
            </button>
          </>
        )}
      </div>

      {/* Account Information */}
      <div className="space-y-4">
        <div className="flex items-center gap-2">
          <div className="p-1.5 bg-blue-500/10 border border-blue-500/20 rounded-lg">
            <Shield className="w-3.5 h-3.5 text-blue-400" />
          </div>
          <p className="text-[10px] text-zinc-400 uppercase font-bold tracking-widest">{t('admin.users.account_info')}</p>
        </div>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          <div className="space-y-1.5">
            <p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">{t('admin.users.role')}</p>
            <select
              aria-label={t('admin.users.role')}
              value={user.role || ''}
              onChange={e => changeRole(e.target.value)}
              className="bg-zinc-950/60 border border-zinc-700 rounded-lg px-2.5 py-1.5 text-xs text-white focus:outline-none focus:border-yellow-500 transition-colors w-full"
            >
              <option value="ADMIN">{t('role.admin')}</option>
              <option value="STAFF">{t('role.staff')}</option>
              <option value="COACH">{t('role.coach')}</option>
              <option value="TEAM_MANAGER">{t('role.team_manager')}</option>
              <option value="PLAYER">{t('role.player')}</option>
            </select>
          </div>
          <div className="space-y-1.5">
            <p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">{t('admin.users.status')}</p>
            <div className="flex items-center gap-1.5">
              <span className={`w-2 h-2 rounded-full ${user.isActive !== false ? 'bg-green-400' : 'bg-red-400'}`} />
              <span className={`text-xs font-bold ${user.isActive !== false ? 'text-green-400' : 'text-red-400'}`}>
                {user.isActive !== false ? t('admin.users.active') : t('admin.users.suspended')}
              </span>
            </div>
          </div>
          <div className="space-y-1.5">
            <p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">{t('admin.users.created')}</p>
            <p className="text-xs text-zinc-300">{user.createdAt ? timeAgo(user.createdAt) : '\u2014'}</p>
          </div>
          <div className="space-y-1.5">
            <p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">{t('admin.users.tag')}</p>
            <p className="text-xs text-yellow-500 font-mono">{user.userTag || '\u2014'}</p>
          </div>
        </div>
        {user.mustResetPassword && (
          <div className="flex items-center gap-2 text-[10px] text-orange-400 bg-orange-500/5 border border-orange-500/15 px-3 py-2 rounded-lg">
            <Key className="w-3.5 h-3.5" /> {t('admin.users.reset_pw_required')}
          </div>
        )}
      </div>

      {/* Team Memberships */}
      {user.teamMemberships && user.teamMemberships.length > 0 && (
        <div className="space-y-3">
          <div className="flex items-center gap-2">
            <div className="p-1.5 bg-yellow-500/10 border border-yellow-500/20 rounded-lg">
              <Users className="w-3.5 h-3.5 text-yellow-500" />
            </div>
            <p className="text-[10px] text-zinc-400 uppercase font-bold tracking-widest">{t('admin.users.team_memberships')}</p>
          </div>
          <div className="flex flex-wrap gap-2">
            {user.teamMemberships.map((tm: TeamMembership) => (
              <span key={tm.teamId} className="px-3 py-1.5 bg-zinc-950/40 border border-zinc-800/60 rounded-lg text-xs text-white font-medium">
                {tm.teamName} <span className="text-zinc-500">({formatStaffRole(tm.role)})</span>
              </span>
            ))}
          </div>
        </div>
      )}

      {/* Quick Actions */}
      <div className="flex flex-wrap gap-2 pt-4 border-t border-zinc-800/40">
        <button
          onClick={() => { setResetPwOpen(o => !o); setTempPassword(''); }}
          className="flex items-center gap-1.5 px-3.5 py-2 bg-orange-500/10 text-orange-400 text-[10px] font-bold uppercase rounded-xl hover:bg-orange-500/20 border border-orange-500/20 transition-all"
        >
          <Key className="w-3.5 h-3.5" /> {t('admin.users.reset_password')}
        </button>
        {user.role !== 'ADMIN' && (
          <button
            onClick={impersonate}
            className="flex items-center gap-1.5 px-3.5 py-2 bg-purple-500/10 text-purple-400 text-[10px] font-bold uppercase rounded-xl hover:bg-purple-500/20 border border-purple-500/20 transition-all"
          >
            <LogIn className="w-3.5 h-3.5" /> {t('admin.users.login_as')}
          </button>
        )}
        <button
          onClick={() => setEmailComposeOpen(o => !o)}
          className="flex items-center gap-1.5 px-3.5 py-2 bg-blue-500/10 text-blue-400 text-[10px] font-bold uppercase rounded-xl hover:bg-blue-500/20 border border-blue-500/20 transition-all"
        >
          <Mail className="w-3.5 h-3.5" /> {t('admin.people.send_email')}
        </button>
      </div>

      {/* Email Compose Panel */}
      <AnimatePresence>
        {emailComposeOpen && (
          <motion.div initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }} className="overflow-hidden">
            <div className="p-4 bg-zinc-900/60 border border-zinc-800/40 rounded-xl space-y-3 mt-3">
              <input
                placeholder={t('admin.users_mgmt.email_subject_placeholder')}
                value={emailForm.subject}
                onChange={e => setEmailForm(f => ({ ...f, subject: e.target.value }))}
                className="w-full bg-zinc-800/60 border border-zinc-700/40 rounded-lg px-3 py-2 text-sm text-white focus:border-blue-500/40 focus:outline-none"
              />
              <textarea
                placeholder={t('admin.users_mgmt.email_body_placeholder')}
                rows={4}
                value={emailForm.body}
                onChange={e => setEmailForm(f => ({ ...f, body: e.target.value }))}
                className="w-full bg-zinc-800/60 border border-zinc-700/40 rounded-lg px-3 py-2 text-sm text-white resize-none focus:border-blue-500/40 focus:outline-none"
              />
              <div className="flex items-center gap-2">
                <button
                  onClick={sendEmail}
                  disabled={emailSending || !emailForm.subject || !emailForm.body}
                  className="px-4 py-2 bg-blue-500 text-white text-xs font-bold uppercase rounded-lg hover:bg-blue-400 disabled:opacity-50 transition-all"
                >
                  {emailSending ? t('admin.people.email_sending') : t('admin.people.email_send')}
                </button>
                {emailSent && <span className="text-xs text-emerald-400">{t('admin.people.email_sent')}</span>}
              </div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Password Reset Card */}
      <AnimatePresence>
        {resetPwOpen && (
          <motion.div initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }} className="overflow-hidden">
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
                onClick={resetPassword}
                disabled={resetPwSaving || tempPassword.length < 8}
                className="px-4 py-1.5 bg-orange-500 text-zinc-950 text-[10px] font-bold uppercase rounded-xl hover:bg-orange-400 disabled:opacity-50 transition-all shadow-lg shadow-orange-500/10"
              >
                {resetPwSaving ? t('admin.users.saving') : t('admin.users.set_password')}
              </button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Danger Zone */}
      <div className="pt-4 border-t border-red-500/10 space-y-3">
        <div className="flex items-center gap-2">
          <div className="p-1.5 bg-red-500/10 border border-red-500/20 rounded-lg">
            <AlertTriangle className="w-3.5 h-3.5 text-red-400" />
          </div>
          <div>
            <p className="text-[10px] text-red-400 uppercase font-bold tracking-widest">{t('admin.users.danger_zone')}</p>
            <p className="text-[9px] text-zinc-600 mt-0.5">{t('admin.users.danger_zone_desc')}</p>
          </div>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            onClick={toggleActive}
            className={`flex items-center gap-1.5 px-3.5 py-2 text-[10px] font-bold uppercase rounded-xl transition-all ${
              user.isActive !== false
                ? 'bg-red-500/8 text-red-400 hover:bg-red-500/15 border border-red-500/15'
                : 'bg-green-500/8 text-green-400 hover:bg-green-500/15 border border-green-500/15'
            }`}
          >
            {user.isActive !== false
              ? <><Ban className="w-3.5 h-3.5" /> {t('admin.users.suspend')}</>
              : <><CheckCircle className="w-3.5 h-3.5" /> {t('admin.users.activate')}</>}
          </button>
          <button
            onClick={deleteUser}
            className="flex items-center gap-1.5 px-3.5 py-2 bg-red-500/8 text-red-400 text-[10px] font-bold uppercase rounded-xl hover:bg-red-500/15 border border-red-500/15 transition-all"
          >
            <Trash2 className="w-3.5 h-3.5" /> {t('admin.users.delete')}
          </button>
        </div>
      </div>
    </div>
  );
}
