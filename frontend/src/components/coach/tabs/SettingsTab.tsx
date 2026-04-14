import type { Team, TeamStaffMember } from '../../../types';
import React, { useEffect, useState } from 'react';
import { motion } from 'motion/react';
import { Shield, Bell, CheckCircle, AlertTriangle, Save, Users, Eye, EyeOff, Trash2, ArrowRightLeft, Layers, HelpCircle, ChevronDown, ChevronRight } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { useAuth } from '../../../lib/AuthContext';
import { api } from '../../../lib/apiService';
import SecuritySettings from '../../shared/SecuritySettings';
import { useOnboarding } from '../../../lib/onboarding/useOnboarding';
import { useLanguage } from '../../../lib/LanguageContext';
import { ErrorBanner } from '../../shared/ErrorBanner';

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

/* ─── Managed Divisions (Toggleable with player guards) ─── */
function ManagedDivisionsSection({ teamId, token, t }: { teamId: number; token: string | null; t: (key: string) => string }) {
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
      api.teams.getDivisions(teamId).catch(() => []),
      api.coach.getManagedDivisions(teamId).catch(() => []),
    ]).then(async ([all, managed]: [{ id: number; name: string }[], { id: number; name: string }[]]) => {
      setAllDivs(all);
      setManagedIds(new Set(managed.map(d => d.id)));
      const counts: Record<number, number> = {};
      await Promise.all(all.map(async (d: { id: number; name: string }) => {
        try {
          const players = await api.divisions.getPlayers(d.id);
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
      await api.coach.updateManagedDivisions({ teamId, divisionIds: Array.from(managedIds) });
      setSaved(true);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('coach.settings.divisions_save_err'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
      <SectionHeader icon={Layers} title={t('coach.settings.divisions_title')} desc={t('coach.settings.divisions_desc')} />
      {loading ? (
        <p className="text-xs text-zinc-500 animate-pulse">{t('coach.settings.divisions_loading')}</p>
      ) : allDivs.length === 0 ? (
        <p className="text-xs text-zinc-500">{t('coach.settings.divisions_none')}</p>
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
                <p className="font-bold">{t('coach.settings.cannot_disable')} {blockedDiv.name}</p>
                <p className="mt-1 text-red-400/80">
                  {blockedDiv.count} {blockedDiv.count !== 1 ? t('coach.fa.player_plural') : t('coach.fa.player_single')} {t('coach.settings.divisions_blocked_msg').replace('joueur(s) assigné(s) à cette division. ', '').replace('player(s) assigned to this division. ', '')}{' '}
                  <span className="font-bold">{t('coach.settings.divisions_blocked_roster')}</span> {t('coach.settings.divisions_blocked_before')}
                </p>
                <button onClick={() => setBlockedDiv(null)} className="mt-2 text-[10px] text-red-400 underline">{t('coach.settings.divisions_dismiss')}</button>
              </div>
            </div>
          )}

          {error && <ErrorBanner message={error} />}
          {saved && <SuccessBanner message={t('coach.settings.divisions_saved')} />}
          <button
            onClick={save}
            disabled={saving}
            className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60"
          >
            <Save className="w-3.5 h-3.5" /> {saving ? t('coach.profile.saving') : t('coach.settings.save_divisions')}
          </button>
        </>
      )}
    </section>
  );
}

/* ─── Staff Division Assignments (Accordion per coach) ─── */
function StaffDivisionManager({ teamId, token, t }: { teamId: number; token: string | null; t: (key: string) => string }) {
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
      api.coach.getStaff().catch(() => []),
      api.teams.getDivisions(teamId).catch(() => []),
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
          const divs: { id: number }[] = await api.coach.getStaffManagedDivisions(s.id);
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
      await api.coach.updateStaffManagedDivisions(staffId, { divisionIds: Array.from(next) });
    } catch { /* keep simple */ }
    setSavingId(null);
  };

  if (loading) return null;
  if (staff.length === 0) return null;

  return (
    <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
      <SectionHeader icon={Users} title={t('coach.settings.staff_div_title')} desc={t('coach.settings.staff_div_desc')} />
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
                <span className="text-[9px] text-zinc-500 shrink-0">{managed.size} {managed.size !== 1 ? t('coach.settings.div_suffix_plural') : t('coach.settings.div_suffix_single')}</span>
                {isExpanded
                  ? <ChevronDown className="w-4 h-4 text-yellow-500 shrink-0" />
                  : <ChevronRight className="w-4 h-4 text-zinc-600 shrink-0" />}
              </button>

              {isExpanded && (
                <div className="px-4 py-3 bg-zinc-900/50 border-t border-zinc-800/30 space-y-2">
                  <p className="text-[10px] text-zinc-500">{t('coach.settings.staff_div_toggle_msg')}</p>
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
function DangerZone({ team, token, t }: { team: Team; token: string | null; t: (key: string) => string }) {
  const [staffList, setStaffList] = useState<TeamStaffMember[]>([]);
  const [selectedStaffId, setSelectedStaffId] = useState<number | null>(null);
  const [transferConfirm, setTransferConfirm] = useState('');
  const [transferring, setTransferring] = useState(false);
  const [transferMsg, setTransferMsg] = useState<{ text: string; ok: boolean } | null>(null);

  const [archiveConfirm, setArchiveConfirm] = useState('');
  const [archiving, setArchiving] = useState(false);
  const [archiveMsg, setArchiveMsg] = useState<{ text: string; ok: boolean } | null>(null);

  useEffect(() => {
    if (!token) return;
    api.coach.getStaff()
      .then((data: TeamStaffMember[]) => setStaffList(data.filter((s: TeamStaffMember) => s.role !== 'HEAD_COACH')))
      .catch((err) => { console.warn('Failed to load staff list:', err.message); });
  }, [token]);

  const handleTransfer = async () => {
    if (!selectedStaffId || !token) return;
    setTransferring(true);
    setTransferMsg(null);
    try {
      await api.coach.promoteHeadCoach(selectedStaffId);
      setTransferMsg({ text: t('coach.settings.transfer_success'), ok: true });
      setTransferConfirm('');
      setSelectedStaffId(null);
    } catch (err: unknown) {
      setTransferMsg({ text: err instanceof Error ? err.message : t('coach.settings.transfer_failed'), ok: false });
    } finally {
      setTransferring(false);
    }
  };

  const handleArchive = async () => {
    if (!token) return;
    setArchiving(true);
    setArchiveMsg(null);
    try {
      await api.coach.archiveTeam();
      setArchiveMsg({ text: t('coach.settings.archive_success'), ok: true });
      setArchiveConfirm('');
    } catch (err: unknown) {
      setArchiveMsg({ text: err instanceof Error ? err.message : t('coach.settings.archive_failed'), ok: false });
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
          <h4 className="text-sm font-bold text-red-400 uppercase tracking-widest">{t('coach.settings.danger_title')}</h4>
          <p className="text-[10px] text-red-500/60 mt-0.5">{t('coach.settings.danger_desc')}</p>
        </div>
      </div>

      {/* Transfer Leadership */}
      <div className="space-y-3">
        <div className="flex items-center gap-2">
          <ArrowRightLeft className="w-4 h-4 text-red-400" />
          <h5 className="text-sm font-bold text-white">{t('coach.settings.transfer_leadership')}</h5>
        </div>
        <p className="text-xs text-zinc-500">
          {t('coach.settings.transfer_desc')}
        </p>

        {staffList.length > 0 ? (
          <div className="space-y-3">
            <select
              value={selectedStaffId ?? ''}
              onChange={e => setSelectedStaffId(e.target.value ? Number(e.target.value) : null)}
              className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white focus:border-red-500/50 focus:outline-none"
            >
              <option value="">{t('coach.settings.select_staff')}</option>
              {staffList.map((s: TeamStaffMember) => (
                <option key={s.id} value={s.id}>
                  {s.firstName || ''} {s.lastName || ''} — {(s.role || '').replace(/_/g, ' ')}
                </option>
              ))}
            </select>

            {selectedStaffId && (
              <div className="space-y-2">
                <label className="text-[10px] text-red-400 uppercase font-bold tracking-widest">
                  {t('coach.settings.type_transfer')}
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
                  {transferring ? t('coach.settings.transferring') : t('coach.settings.transfer_btn')}
                </button>
              </div>
            )}
          </div>
        ) : (
          <p className="text-xs text-zinc-600 italic">{t('coach.settings.no_other_staff')}</p>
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
          <h5 className="text-sm font-bold text-white">{t('coach.settings.delete_team_title')}</h5>
        </div>
        <p className="text-xs text-zinc-500">
          {t('coach.settings.delete_team_desc_pre')} <span className="text-white font-bold">{teamName}</span> {t('coach.settings.delete_team_desc_post')}
        </p>

        <div className="space-y-2">
          <label className="text-[10px] text-red-400 uppercase font-bold tracking-widest">
            {t('coach.settings.type_team_name')} <span className="text-red-300">{teamName}</span>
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
            {archiving ? t('coach.settings.archiving') : t('coach.settings.delete_team_title')}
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
 * Settings Tab — Notifications, Security, Divisions, Danger Zone
 * Profile & Password are now in CoachProfileTab
 * ═══════════════════════════════════════════════ */
export default function SettingsTab({ team }: { team: Team | null }) {
  const { user, token, refreshUser } = useAuth();
  const { t } = useLanguage();
  const { replayTour, state: onboardingState } = useOnboarding();

  // ─── Notification State ───
  const [notifications, setNotifications] = useState({
    notifyTeamRequests: user?.notifyTeamRequests ?? true,
    notifyMatchUpdates: user?.notifyMatchUpdates ?? true,
  });
  const [notifSaving, setNotifSaving] = useState(false);
  const [notifSaved, setNotifSaved] = useState(false);
  const [notifError, setNotifError] = useState('');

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
      await api.profile.update(notifications);
      await refreshUser();
      setNotifSaved(true);
    } catch (err: unknown) {
      setNotifError(err instanceof Error ? err.message : t('coach.settings.notif_err_save'));
    } finally {
      setNotifSaving(false);
    }
  };

  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3 }}
      className="space-y-6"
    >
      {/* Notifications */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={Bell} title={t('coach.settings.notifications_pref')} desc={t('coach.settings.notifications_desc')} />
        <div className="space-y-0">
          <ToggleRow label={t('coach.settings.team_requests')} desc={t('coach.settings.team_requests_desc')} checked={notifications.notifyTeamRequests} onChange={v => { setNotifications(p => ({ ...p, notifyTeamRequests: v })); setNotifSaved(false); }} />
          <ToggleRow label={t('coach.settings.match_recruiting')} desc={t('coach.settings.match_recruiting_desc')} checked={notifications.notifyMatchUpdates} onChange={v => { setNotifications(p => ({ ...p, notifyMatchUpdates: v })); setNotifSaved(false); }} />
        </div>
        {notifError && <ErrorBanner message={notifError} />}
        {notifSaved && <SuccessBanner message={t('coach.settings.notif_saved')} />}
        <button onClick={saveNotifications} disabled={notifSaving} className="px-5 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-60">
          {notifSaving ? t('coach.profile.saving') : t('coach.settings.save_notifications')}
        </button>
      </section>

      {/* Two-Factor Auth & Passkeys */}
      <SecuritySettings />

      {/* Managed Divisions */}
      {team && <ManagedDivisionsSection teamId={team.id} token={token} t={t} />}
      {team && <StaffDivisionManager teamId={team.id} token={token} t={t} />}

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
          <SectionHeader icon={Shield} title={`${team.name} ${t('coach.settings.team_settings_suffix')}`} desc={t('coach.settings.team_settings_desc')} />
          <div className="bg-blue-500/5 border border-blue-500/20 px-4 py-3 rounded-xl text-sm text-blue-400">
            {t('coach.settings.team_settings_redirect_pre')} <span className="font-bold">{t('coach.settings.team_settings_redirect_tab')}</span>.
          </div>
        </section>
      )}

      {/* Danger Zone */}
      {team && <DangerZone team={team} token={token} t={t} />}
    </motion.div>
  );
}
