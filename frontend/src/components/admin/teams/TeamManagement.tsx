import React, { useState, useEffect, useMemo } from 'react';
import { Plus, Edit2, CheckCircle, XCircle, Clock, Trophy, Shield, ClipboardCheck, Check, X, Copy, MapPin, Mail, Trash2, Users, User, ChevronDown, Download, ClipboardList, Heart, ArrowRightLeft, Sparkles } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { formatStaffRole, cn } from '../../../lib/utils';
import type { TeamStandings, Team, OnboardRequest, CoachApplication, TeamStaffMember, ProvisionResult } from '../../../types';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { useToast } from '../../../hooks/useToast';
import RequestApprovals from '../approvals/RequestApprovals';
import MatchApprovals from '../approvals/MatchApprovals';
import RosterMovementLog from '../audit/RosterMovementLog';
import CoachApplicationsSection from './CoachApplicationsSection';
import TeamRequestsSection from './TeamRequestsSection';

type Section = 'teams' | 'requests' | 'applications' | 'approvals' | 'matches' | 'movements';

const TeamManagement = ({ teams, onUpdate, initialExpandAppId }: { teams: TeamStandings[]; onUpdate: () => void; initialExpandAppId?: number }) => {
  const { t } = useLanguage();
  const [section, setSection] = useState<Section>('teams');
  const [editingTeam, setEditingTeam] = useState<Team | null>(null);
  const [adminTeams, setAdminTeams] = useState<Team[]>([]);
  const { showToast, ToastOverlay } = useToast();

  // Provisioning state — simplified to 3 fields
  const [showProvForm, setShowProvForm] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [provisionResult, setProvisionResult] = useState<ProvisionResult | null>(null);
  const [provForm, setProvForm] = useState({ teamName: '', city: '', provinceState: '', coachEmail: '', coachName: '' });

  // Team onboarding requests (pre-provisioning era — kept for history)
  const [onboardRequests, setOnboardRequests] = useState<OnboardRequest[]>([]);
  const [onboardFilter, setOnboardFilter] = useState('APPLIED');

  // Coach applications state
  const [applications, setApplications] = useState<CoachApplication[]>([]);
  const [appFilter, setAppFilter] = useState('ALL');
  const [rejectNotes, setRejectNotes] = useState('');
  const [rejectingId, setRejectingId] = useState<number | null>(null);
  const [expandedAppId, setExpandedAppId] = useState<number | null>(initialExpandAppId ?? null);

  // Staff inspection state
  const [expandedTeamId, setExpandedTeamId] = useState<number | null>(null);
  const [teamStaff, setTeamStaff] = useState<TeamStaffMember[]>([]);
  const [staffLoading, setStaffLoading] = useState(false);

  // ── TEAM LIST ──
  const refreshTeams = () => {
    api.admin.getTeams()
      .then((data: Team[]) => setAdminTeams(data))
      .catch((err) => { console.warn('Failed to load teams:', err.message); });
  };

  useEffect(() => { refreshTeams(); }, []);

  // Auto-switch to applications section when navigating from overview click-through
  useEffect(() => {
    if (initialExpandAppId) {
      setSection('applications');
      setExpandedAppId(initialExpandAppId);
    }
  }, [initialExpandAppId]);

  const handleApprove = async (teamId: number) => {
    try {
      await api.admin.approveTeam(teamId);
      showToast(t('admin.teams_mgmt.toast_team_approved')); onUpdate(); refreshTeams();
    } catch { showToast(t('admin.teams_mgmt.toast_approve_failed'), 'error'); }
  };

  const handleReject = async (teamId: number) => {
    try {
      await api.admin.rejectTeam(teamId);
      showToast(t('admin.teams_mgmt.toast_team_rejected')); onUpdate(); refreshTeams();
    } catch { showToast(t('admin.teams_mgmt.toast_reject_failed'), 'error'); }
  };

  const deleteTeam = async (teamId: number) => {
    if (!confirm(t('admin.teams_mgmt.confirm_delete_team'))) return;
    try {
      await api.admin.deleteTeam(teamId);
      showToast(t('admin.teams_mgmt.toast_team_deleted')); refreshTeams(); onUpdate();
    } catch { showToast(t('admin.teams_mgmt.toast_network_error'), 'error'); }
  };

  const resendProvisioningEmail = async (teamId: number) => {
    try {
      await api.admin.resendProvisioning(teamId);
      showToast(t('admin.teams_mgmt.toast_email_resent'));
    } catch (err: unknown) {
      showToast(err instanceof Error ? err.message : t('admin.teams_mgmt.toast_failed_resend'), 'error');
    }
  };

  // ── STAFF INSPECTION ──
  const toggleStaff = async (teamId: number) => {
    if (expandedTeamId === teamId) { setExpandedTeamId(null); return; }
    setExpandedTeamId(teamId);
    setStaffLoading(true);
    try {
      const data: TeamStaffMember[] = await api.admin.getTeamStaff(teamId);
      setTeamStaff(data);
    } catch { setTeamStaff([]); }
    setStaffLoading(false);
  };

  const removeStaff = async (teamId: number, staffId: number) => {
    if (!confirm(t('admin.teams_mgmt.confirm_remove_staff'))) return;
    try {
      await api.admin.removeTeamStaff(teamId, staffId);
      showToast(t('admin.teams_mgmt.toast_staff_removed')); toggleStaff(teamId);
    } catch { showToast(t('admin.teams_mgmt.toast_network_error'), 'error'); }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingTeam) return;
    try {
      await api.admin.updateTeam(editingTeam.id, { name: editingTeam.name, type: editingTeam.type || '7v7', division: editingTeam.division || '', city: editingTeam.city || '', provinceState: editingTeam.provinceState || '', bio: editingTeam.bio || '' });
      showToast(t('admin.teams_mgmt.toast_team_updated'));
      setEditingTeam(null); onUpdate(); refreshTeams();
    } catch { showToast(t('admin.teams_mgmt.toast_save_failed'), 'error'); }
  };

  // ── PROVISIONING (simplified to 3 fields) ──
  const submitProvisioning = async (e: React.FormEvent) => {
    e.preventDefault(); setSubmitting(true);
    try {
      const result: ProvisionResult = await api.admin.provisionTeam({ teamName: provForm.teamName, city: provForm.city, provinceState: provForm.provinceState, coachEmail: provForm.coachEmail, coachName: provForm.coachName });
      setProvisionResult(result);
      setShowProvForm(false);
      setProvForm({ teamName: '', city: '', provinceState: '', coachEmail: '', coachName: '' });
      refreshTeams(); onUpdate();
    } catch (err: unknown) {
      showToast(err instanceof Error ? err.message : t('admin.teams_mgmt.toast_provision_failed'), 'error');
    }
    setSubmitting(false);
  };

  const copyCredentials = () => {
    if (!provisionResult) return;
    let text = `Team: ${provisionResult.teamName}\nTeam Tag: ${provisionResult.teamTag}\nDivision Invite Code: ${provisionResult.divisionInviteCode}\n\n`;
    if (provisionResult.coachTempPassword) {
      text += `COACH LOGIN\nEmail: ${provisionResult.coachEmail}\nTemp Password: ${provisionResult.coachTempPassword}\n\n`;
    } else {
      text += `Coach (existing account): ${provisionResult.coachEmail}\n\n`;
    }
    text += 'Share the Team Tag with coaches and managers.\nShare the Division Invite Code with players to join the roster.';
    navigator.clipboard.writeText(text); showToast(t('admin.teams_mgmt.toast_credentials_copied'));
  };

  // ── TEAM REQUESTS (historical onboarding requests) ──
  const loadOnboarding = () => {
    api.admin.getOnboardingRequests()
      .then((data: OnboardRequest[]) => setOnboardRequests(data))
      .catch((err) => { console.warn('Failed to load onboarding requests:', err.message); });
  };

  useEffect(() => { loadOnboarding(); }, []);

  const approveOnboarding = async (id: number) => {
    try {
      const data = await api.admin.approveOnboardingRequest(id) as ProvisionResult & { message?: string };
      if (data.teamName) {
        setProvisionResult(data);
        showToast(`${t('admin.teams_mgmt.toast_approved_provisioned')} "${data.teamName}"`);
      } else {
        showToast(data.message || t('admin.teams_mgmt.toast_approved'));
      }
      loadOnboarding(); refreshTeams(); onUpdate();
    } catch { showToast(t('admin.teams_mgmt.toast_approve_provision_failed'), 'error'); }
  };

  const rejectOnboarding = async (id: number) => {
    const notes = prompt(t('admin.teams_mgmt.prompt_rejection_reason')) || '';
    try {
      await api.admin.rejectOnboardingRequest(id, { notes });
      showToast(t('admin.teams_mgmt.toast_request_rejected')); loadOnboarding();
    } catch (err) { console.warn('Failed to reject onboarding request:', (err as Error).message); }
  };

  // ── COACH APPLICATIONS ──
  const loadApplications = () => {
    api.admin.getCoachApplications()
      .then((data: CoachApplication[]) => setApplications(data))
      .catch((err) => { console.warn('Failed to load coach applications:', err.message); });
  };

  useEffect(() => { loadApplications(); }, []);

  const approveApplication = async (id: number) => {
    try {
      await api.admin.approveCoachApplication(id);
      showToast(t('admin.teams_mgmt.toast_app_approved_coach')); loadApplications();
    } catch { showToast(t('admin.teams_mgmt.toast_failed_approve'), 'error'); }
  };

  const approveAndProvision = async (id: number) => {
    try {
      const data = await api.admin.approveAndProvisionCoachApp(id) as ProvisionResult & { message?: string };
      if (data.teamName) {
        showToast(`${t('admin.teams_mgmt.toast_approved_provisioned')} "${data.teamName}" — Tag: ${data.teamTag} | Invite: ${data.divisionInviteCode}`);
      } else {
        showToast(data.message || t('admin.teams_mgmt.toast_app_no_team'));
      }
      loadApplications();
    } catch { showToast(t('admin.teams_mgmt.toast_approve_provision_failed'), 'error'); }
  };

  const rejectApplication = async (id: number) => {
    try {
      await api.admin.rejectCoachApplication(id, { notes: rejectNotes });
      showToast(t('admin.teams_mgmt.toast_app_rejected')); setRejectingId(null); setRejectNotes(''); loadApplications();
    } catch { showToast(t('admin.teams_mgmt.toast_failed_reject'), 'error'); }
  };

  const archiveApplication = async (id: number) => {
    try {
      await api.admin.archiveCoachApp(id);
      showToast(t('admin.teams_mgmt.toast_app_archived')); loadApplications();
    } catch { showToast(t('admin.teams_mgmt.toast_failed_archive'), 'error'); }
  };

  const reconsiderApplication = async (id: number) => {
    try {
      await api.admin.reconsiderCoachApp(id);
      showToast(t('admin.teams_mgmt.toast_app_reconsidered')); loadApplications();
    } catch { showToast(t('admin.teams_mgmt.toast_failed_reconsider'), 'error'); }
  };

  const statusIcon = (status: string) => {
    switch (status?.toUpperCase()) {
      case 'APPROVED': return <CheckCircle className="w-3 h-3 text-green-500" />;
      case 'REJECTED': return <XCircle className="w-3 h-3 text-red-500" />;
      default: return <Clock className="w-3 h-3 text-yellow-500" />;
    }
  };

  const filteredOnboard = useMemo(() => onboardFilter === 'ALL' ? onboardRequests : onboardRequests.filter(a => a.status === onboardFilter), [onboardRequests, onboardFilter]);
  // Filter out general contact submissions — they belong in Support Inbox, not Coach Apps
  const coachApps = useMemo(() => applications.filter(a => !a.notes?.startsWith('[GENERAL CONTACT]')), [applications]);
  const filteredApps = useMemo(() => appFilter === 'ALL'
    ? coachApps.filter(a => a.status !== 'ARCHIVED')
    : coachApps.filter(a => a.status === appFilter), [coachApps, appFilter]);
  const pendingOnboard = useMemo(() => onboardRequests.filter(r => r.status === 'APPLIED').length, [onboardRequests]);
  const pendingApps = useMemo(() => coachApps.filter(a => a.status === 'APPLIED').length, [coachApps]);

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* Section toggle — premium sub-tab bar */}
      <motion.div
        initial={{ opacity: 0, y: -10 }}
        animate={{ opacity: 1, y: 0 }}
        className="space-y-4"
      >
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-xl bg-yellow-500/10 border border-yellow-500/20">
            <Trophy className="w-5 h-5 text-yellow-500" />
          </div>
          <div>
            <h3 className="text-xl font-black text-white uppercase tracking-tighter">{t('admin.teams_mgmt.title')}</h3>
            <p className="text-[10px] text-zinc-600 uppercase tracking-widest font-bold">{t('admin.teams_mgmt.subtitle')}</p>
          </div>
        </div>
        <div className="overflow-x-auto scrollbar-none">
          <div className="flex gap-1.5 bg-zinc-900/60 backdrop-blur-sm p-1.5 rounded-2xl border border-zinc-800/50 flex-nowrap whitespace-nowrap">
            {[
              { key: 'teams' as Section, label: t('admin.teams_mgmt.tab_manage'), icon: Trophy, badge: 0 },
              { key: 'requests' as Section, label: t('admin.teams_mgmt.tab_requests'), icon: ClipboardCheck, badge: pendingOnboard },
              { key: 'applications' as Section, label: t('admin.teams_mgmt.tab_coach_apps'), icon: Shield, badge: pendingApps },
              { key: 'approvals' as Section, label: t('admin.teams_mgmt.tab_approvals'), icon: ClipboardList, badge: 0 },
              { key: 'matches' as Section, label: t('admin.teams_mgmt.tab_interest'), icon: Heart, badge: 0 },
              { key: 'movements' as Section, label: t('admin.teams_mgmt.tab_movements'), icon: ArrowRightLeft, badge: 0 },
            ].map(s => (
              <button
                key={s.key}
                onClick={() => setSection(s.key)}
                data-section={s.key}
                className={cn(
                  "relative flex items-center gap-2 px-4 py-2.5 text-[10px] font-bold uppercase tracking-wider rounded-xl transition-all duration-200",
                  section === s.key
                    ? 'bg-yellow-500 text-black shadow-lg shadow-yellow-500/20'
                    : 'text-zinc-500 hover:text-white hover:bg-zinc-800/60'
                )}
              >
                <s.icon className="w-3.5 h-3.5" />
                {s.label}
                {s.badge > 0 && (
                  <span className={cn(
                    "min-w-[18px] h-[18px] flex items-center justify-center rounded-full text-[9px] font-black",
                    section === s.key ? 'bg-black/20 text-black' : 'bg-yellow-500/15 text-yellow-500'
                  )}>
                    {s.badge}
                  </span>
                )}
              </button>
            ))}
          </div>
        </div>
      </motion.div>

      {/* ═══════ TEAMS MANAGE ═══════ */}
      {section === 'teams' && (
        <div className="space-y-6">
          {/* Provision button + Export — premium action bar */}
          <div className="flex justify-end gap-3">
            <button onClick={() => api.admin.exportTeams()} className="flex items-center gap-2 px-4 py-2.5 text-xs font-bold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 hover:border-zinc-700 rounded-xl transition-all group">
              <Download className="w-3.5 h-3.5 text-zinc-600 group-hover:text-yellow-500 transition-colors" /> {t('admin.teams_mgmt.export_csv')}
            </button>
            <button onClick={() => { setShowProvForm(!showProvForm); setProvisionResult(null); }} className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all">
              {showProvForm ? <X className="w-4 h-4" /> : <Plus className="w-4 h-4" />}
              {showProvForm ? t('admin.teams_mgmt.cancel') : t('admin.teams_mgmt.provision_team')}
            </button>
          </div>

          {/* Provision Success */}
          {provisionResult && (
            <motion.div initial={{ opacity: 0, scale: 0.98 }} animate={{ opacity: 1, scale: 1 }} className="bg-gradient-to-br from-green-500/10 to-emerald-600/5 border border-green-500/20 rounded-2xl p-8 space-y-6 shadow-xl shadow-green-500/5">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="p-3 bg-green-500/15 rounded-xl border border-green-500/20"><Sparkles className="w-6 h-6 text-green-400"/></div>
                  <div>
                    <h4 className="text-xl font-black text-green-400 uppercase italic">{t('admin.teams_mgmt.team_provisioned')}</h4>
                    <p className="text-sm text-green-400/80">{t('admin.teams_mgmt.team_prefix')}<strong className="text-white">{provisionResult.teamName}</strong> {t('admin.teams_mgmt.team_now_live')}</p>
                  </div>
                </div>
                <button onClick={() => setProvisionResult(null)} className="px-3 py-1 bg-zinc-800 rounded-full text-xs text-white">{t('admin.teams_mgmt.dismiss')}</button>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                  <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">{t('admin.teams_mgmt.team_tag_admins')}</p>
                  <p className="text-yellow-500 text-lg font-black">{provisionResult.teamTag}</p>
                  <p className="text-zinc-600 text-[10px]">{t('admin.teams_mgmt.share_coaches')}</p>
                </div>
                <div className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                  <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">{t('admin.teams_mgmt.division_invite_code')}</p>
                  <p className="text-yellow-500 text-lg font-black">{provisionResult.divisionInviteCode}</p>
                  <p className="text-zinc-600 text-[10px]">{t('admin.teams_mgmt.share_players')}</p>
                </div>
                <div className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                  <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">{t('admin.teams_mgmt.head_coach')}</p>
                  <p className="text-white">{provisionResult.coachEmail}</p>
                  {provisionResult.coachTempPassword ? (
                    <p className="text-zinc-300">{t('admin.teams_mgmt.temp_pw')} <span className="text-yellow-500">{provisionResult.coachTempPassword}</span></p>
                  ) : (
                    <p className="text-zinc-500 text-[10px]">{t('admin.teams_mgmt.existing_account')}</p>
                  )}
                </div>
              </div>
              <button onClick={copyCredentials} className="flex items-center gap-2 px-5 py-3.5 bg-yellow-500 text-black text-xs font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 w-full justify-center transition-all"><Copy className="w-4 h-4" /> {t('admin.teams_mgmt.copy_all_details')}</button>
            </motion.div>
          )}

          {/* Provision Form — simplified to 3 fields */}
          {showProvForm && !provisionResult && (
            <motion.form initial={{ opacity: 0, y: -10 }} animate={{ opacity: 1, y: 0 }} onSubmit={submitProvisioning} className="bg-zinc-900/60 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-6">
              <div>
                <h4 className="text-xs font-black text-zinc-400 uppercase tracking-widest mb-4 flex items-center gap-2"><Trophy className="w-3.5 h-3.5" /> {t('admin.teams_mgmt.provision_new_team')}</h4>
                <p className="text-zinc-500 text-xs mb-4">{t('admin.teams_mgmt.provision_desc')}</p>
                <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><Trophy className="w-3 h-3" /> {t('admin.teams_mgmt.team_name')}</label>
                    <input required placeholder={t('admin.teams_mgmt.team_name_placeholder')} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.teamName} onChange={e => setProvForm({...provForm, teamName: e.target.value})} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><MapPin className="w-3 h-3" /> {t('admin.teams_mgmt.city')}</label>
                    <input placeholder={t('admin.teams_mgmt.city_placeholder')} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.city} onChange={e => setProvForm({...provForm, city: e.target.value})} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><MapPin className="w-3 h-3" /> {t('admin.teams_mgmt.province_state')}</label>
                    <input placeholder={t('admin.teams_mgmt.province_placeholder')} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.provinceState} onChange={e => setProvForm({...provForm, provinceState: e.target.value})} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><User className="w-3 h-3" /> {t('admin.teams_mgmt.coach_full_name')}</label>
                    <input required placeholder={t('admin.teams_mgmt.coach_name_placeholder')} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.coachName} onChange={e => setProvForm({...provForm, coachName: e.target.value})} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><Mail className="w-3 h-3" /> {t('admin.teams_mgmt.head_coach_email')}</label>
                    <input required type="email" placeholder={t('admin.teams_mgmt.coach_email_placeholder')} className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.coachEmail} onChange={e => setProvForm({...provForm, coachEmail: e.target.value})} />
                  </div>
                </div>
              </div>
              <button disabled={submitting} type="submit" className="w-full bg-yellow-500 text-black font-black uppercase tracking-widest py-4 rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 disabled:opacity-50 transition-all">{submitting ? t('admin.teams_mgmt.provisioning') : t('admin.teams_mgmt.provision_team')}</button>
            </motion.form>
          )}

          {/* Edit Team Modal */}
          <AnimatePresence>
          {editingTeam && (
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm"
              onClick={(e) => { if (e.target === e.currentTarget) setEditingTeam(null); }}
            >
              <motion.form
                initial={{ opacity: 0, scale: 0.95, y: 20 }}
                animate={{ opacity: 1, scale: 1, y: 0 }}
                exit={{ opacity: 0, scale: 0.95, y: 20 }}
                transition={{ duration: 0.25, ease: [0.4, 0, 0.2, 1] }}
                onSubmit={handleSave}
                className="w-full max-w-lg bg-zinc-900/90 backdrop-blur-xl border border-zinc-800/60 rounded-2xl shadow-2xl shadow-black/40 overflow-hidden"
                onClick={(e) => e.stopPropagation()}
              >
                {/* Modal header */}
                <div className="px-6 pt-6 pb-4 border-b border-zinc-800/50">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-3">
                      {(editingTeam.logo || editingTeam.logoUrl) ? (
                        <img src={editingTeam.logo || editingTeam.logoUrl} alt="" className="w-10 h-10 rounded-xl object-cover border border-zinc-700/50" />
                      ) : (
                        <div className="w-10 h-10 rounded-xl bg-zinc-800 border border-zinc-700/50 flex items-center justify-center">
                          <Shield className="w-5 h-5 text-zinc-600" />
                        </div>
                      )}
                      <div>
                        <h4 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('admin.teams_mgmt.edit_team')}</h4>
                        <p className="text-[10px] text-zinc-500 uppercase tracking-widest font-bold">{editingTeam.teamTag || t('admin.teams_mgmt.no_tag')}</p>
                      </div>
                    </div>
                    <button type="button" onClick={() => setEditingTeam(null)} className="p-2 text-zinc-500 hover:text-white hover:bg-zinc-800 rounded-xl transition-all">
                      <X className="w-4 h-4" />
                    </button>
                  </div>
                </div>

                <div className="px-6 py-5 space-y-6 max-h-[60vh] overflow-y-auto">
                  {/* Section: Team Identity */}
                  <div className="space-y-3">
                    <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1.5">
                      <Trophy className="w-3 h-3" /> {t('admin.teams_mgmt.team_identity')}
                    </p>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div className="space-y-1.5 sm:col-span-2">
                        <label className="text-[10px] text-zinc-400 uppercase font-bold">{t('admin.teams_mgmt.team_name')}</label>
                        <input placeholder={t('admin.teams_mgmt.team_name')} className="w-full bg-zinc-800/60 border border-zinc-700/50 rounded-xl px-4 py-3 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" value={editingTeam.name || ''} onChange={e => setEditingTeam({...editingTeam, name: e.target.value})} required />
                      </div>
                      <div className="space-y-1.5">
                        <label className="text-[10px] text-zinc-400 uppercase font-bold">{t('admin.teams_mgmt.format')}</label>
                        <select className="w-full bg-zinc-800/60 border border-zinc-700/50 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" value={editingTeam.type || '7v7'} onChange={e => setEditingTeam({...editingTeam, type: e.target.value as '7v7' | 'Flag'})}>
                          <option value="7v7">7v7</option>
                          <option value="Flag">{t('admin.teams_mgmt.format_flag')}</option>
                          <option value="11v11">11v11</option>
                          <option value="5v5">5v5</option>
                        </select>
                      </div>
                      <div className="space-y-1.5">
                        <label className="text-[10px] text-zinc-400 uppercase font-bold">{t('admin.teams_mgmt.division')}</label>
                        <input placeholder={t('admin.teams_mgmt.division_placeholder')} className="w-full bg-zinc-800/60 border border-zinc-700/50 rounded-xl px-4 py-3 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" value={editingTeam.division || ''} onChange={e => setEditingTeam({...editingTeam, division: e.target.value})} />
                      </div>
                    </div>
                  </div>

                  {/* Section: Location */}
                  <div className="space-y-3">
                    <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1.5">
                      <MapPin className="w-3 h-3" /> {t('admin.teams_mgmt.location')}
                    </p>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div className="space-y-1.5">
                        <label className="text-[10px] text-zinc-400 uppercase font-bold">{t('admin.teams_mgmt.city')}</label>
                        <input placeholder={t('admin.teams_mgmt.city_placeholder')} className="w-full bg-zinc-800/60 border border-zinc-700/50 rounded-xl px-4 py-3 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" value={editingTeam.city || ''} onChange={e => setEditingTeam({...editingTeam, city: e.target.value})} />
                      </div>
                      <div className="space-y-1.5">
                        <label className="text-[10px] text-zinc-400 uppercase font-bold">{t('admin.teams_mgmt.province_state')}</label>
                        <input placeholder={t('admin.teams_mgmt.province_placeholder')} className="w-full bg-zinc-800/60 border border-zinc-700/50 rounded-xl px-4 py-3 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none" value={editingTeam.provinceState || ''} onChange={e => setEditingTeam({...editingTeam, provinceState: e.target.value})} />
                      </div>
                    </div>
                  </div>

                  {/* Section: Details */}
                  <div className="space-y-3">
                    <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1.5">
                      <Edit2 className="w-3 h-3" /> {t('admin.teams_mgmt.details')}
                    </p>
                    <div className="space-y-1.5">
                      <label className="text-[10px] text-zinc-400 uppercase font-bold">{t('admin.teams_mgmt.team_bio')}</label>
                      <textarea placeholder={t('admin.teams_mgmt.team_bio_placeholder')} className="w-full bg-zinc-800/60 border border-zinc-700/50 rounded-xl px-4 py-3 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none h-24 resize-none" value={editingTeam.bio || ''} onChange={e => setEditingTeam({...editingTeam, bio: e.target.value})} />
                    </div>
                  </div>
                </div>

                {/* Modal footer */}
                <div className="px-6 py-4 border-t border-zinc-800/50 flex justify-end gap-3 bg-zinc-900/50">
                  <button type="button" onClick={() => setEditingTeam(null)} className="px-5 py-2.5 text-zinc-400 hover:text-white font-bold text-xs uppercase tracking-wider rounded-xl hover:bg-zinc-800 transition-all">{t('admin.teams_mgmt.cancel')}</button>
                  <button type="submit" className="px-6 py-2.5 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all flex items-center gap-2">
                    <Check className="w-3.5 h-3.5" /> {t('admin.teams_mgmt.save_changes')}
                  </button>
                </div>
              </motion.form>
            </motion.div>
          )}
          </AnimatePresence>

          {/* Team Cards */}
          {!showProvForm && !provisionResult && (
            <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-5">
              {adminTeams.map((team: Team, i: number) => {
                const statusColor = team.status === 'APPROVED' ? 'text-emerald-400' : team.status === 'REJECTED' ? 'text-red-400' : 'text-yellow-500';
                const statusDot = team.status === 'APPROVED' ? 'bg-emerald-400' : team.status === 'REJECTED' ? 'bg-red-400' : 'bg-yellow-500';
                return (
                <motion.div
                  key={team.id}
                  initial={{ opacity: 0, y: 20 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: i * 0.05, duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] }}
                  className={cn(
                    "relative bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 overflow-hidden group",
                    "hover:border-zinc-700/80 hover:shadow-2xl hover:shadow-yellow-500/[0.03] hover:-translate-y-0.5 transition-all duration-300"
                  )}
                >
                  {/* Subtle top accent line */}
                  <div className="absolute top-0 inset-x-0 h-px bg-gradient-to-r from-transparent via-zinc-700/50 to-transparent opacity-0 group-hover:opacity-100 transition-opacity duration-300" />

                  <div className="p-5 space-y-4">
                    {/* Team header — logo + name + status */}
                    <div className="flex items-start gap-3.5">
                      {/* Logo */}
                      <div className="shrink-0">
                        {(team.logo || team.logoUrl) ? (
                          <img src={team.logo || team.logoUrl} alt="" className="w-12 h-12 rounded-xl object-cover border border-zinc-700/50 shadow-lg shadow-black/20" />
                        ) : (
                          <div className="w-12 h-12 rounded-xl bg-zinc-800/80 border border-zinc-700/40 flex items-center justify-center shadow-lg shadow-black/10">
                            <span className="text-base font-black text-zinc-500 italic">{(team.abbreviation || team.name?.[0] || '?').slice(0, 2).toUpperCase()}</span>
                          </div>
                        )}
                      </div>
                      <div className="flex-1 min-w-0">
                        <h3 className="text-base font-black text-white uppercase italic tracking-tighter truncate leading-tight">{team.name}</h3>
                        {team.teamTag && (
                          <p className="text-[11px] text-yellow-500 font-mono font-bold mt-0.5">{team.teamTag}</p>
                        )}
                      </div>
                      {/* Status indicator */}
                      <div className="flex items-center gap-1.5 shrink-0 pt-0.5">
                        <div className={cn("w-1.5 h-1.5 rounded-full", statusDot)} />
                        <span className={cn("text-[9px] font-bold uppercase tracking-wider", statusColor)}>{team.status || t('admin.teams_mgmt.status_pending')}</span>
                      </div>
                    </div>

                    {/* Meta info — clean inline text */}
                    <div className="space-y-2">
                      <div className="flex items-center gap-4 text-[11px]">
                        <span className="text-zinc-500 font-bold uppercase">{team.type || '7v7'}</span>
                        {team.division && (
                          <>
                            <span className="text-zinc-700">|</span>
                            <span className="text-zinc-400">{team.division}</span>
                          </>
                        )}
                        {(team.city || team.provinceState) && (
                          <>
                            <span className="text-zinc-700">|</span>
                            <span className="text-zinc-500 flex items-center gap-1">
                              <MapPin className="w-3 h-3 text-zinc-600" />
                              {team.city || ''}{team.city && team.provinceState ? ', ' : ''}{team.provinceState || ''}
                            </span>
                          </>
                        )}
                      </div>

                      {/* Coach + roster inline */}
                      <div className="flex items-center gap-4 text-[11px]">
                        {team.coachName && (
                          <span className="text-zinc-400 flex items-center gap-1.5">
                            <User className="w-3 h-3 text-zinc-600" />
                            {team.coachName}
                          </span>
                        )}
                        {typeof team.playerCount === 'number' && (
                          <>
                            {team.coachName && <span className="text-zinc-700">|</span>}
                            <span className="text-zinc-500 flex items-center gap-1">
                              <Users className="w-3 h-3 text-zinc-600" />
                              {team.playerCount} {t('admin.teams_mgmt.players_suffix')}
                            </span>
                          </>
                        )}
                      </div>
                    </div>

                    {/* Approve/Reject for pending */}
                    {(!team.status || team.status === 'PENDING') && (
                      <div className="flex gap-2 pt-1">
                        <button onClick={() => handleApprove(team.id)} className="flex-1 py-2.5 bg-emerald-500/10 text-emerald-400 text-[10px] font-bold uppercase tracking-wider rounded-xl hover:bg-emerald-500/20 border border-emerald-500/10 transition-all">{t('admin.teams_mgmt.approve')}</button>
                        <button onClick={() => handleReject(team.id)} className="flex-1 py-2.5 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase tracking-wider rounded-xl hover:bg-red-500/20 border border-red-500/10 transition-all">{t('admin.teams_mgmt.reject')}</button>
                      </div>
                    )}
                  </div>

                  {/* Action bar — refined */}
                  <div className="flex border-t border-zinc-800/40">
                    <button onClick={() => setEditingTeam(team)} className="flex-1 py-2.5 text-zinc-600 hover:text-yellow-500 hover:bg-yellow-500/[0.04] flex items-center justify-center gap-1.5 text-[10px] uppercase font-bold tracking-wider transition-all"><Edit2 className="w-3 h-3" /> {t('admin.teams_mgmt.edit')}</button>
                    <div className="w-px bg-zinc-800/30" />
                    <button onClick={() => toggleStaff(team.id)} className="flex-1 py-2.5 text-zinc-600 hover:text-blue-400 hover:bg-blue-500/[0.04] flex items-center justify-center gap-1.5 text-[10px] uppercase font-bold tracking-wider transition-all">
                      <Users className="w-3 h-3" /> {t('admin.teams_mgmt.staff')}
                      <motion.div animate={{ rotate: expandedTeamId === team.id ? 180 : 0 }} transition={{ duration: 0.2 }}>
                        <ChevronDown className="w-3 h-3" />
                      </motion.div>
                    </button>
                    {team.status === 'APPROVED' && (
                      <>
                        <div className="w-px bg-zinc-800/30" />
                        <button onClick={() => resendProvisioningEmail(team.id)} className="py-2.5 px-3 text-zinc-600 hover:text-emerald-400 hover:bg-emerald-500/[0.04] flex items-center justify-center transition-all" title={t('admin.teams_mgmt.resend_provisioning_title')}>
                          <Mail className="w-3 h-3" />
                        </button>
                      </>
                    )}
                    <div className="w-px bg-zinc-800/30" />
                    <button onClick={() => deleteTeam(team.id)} className="py-2.5 px-3 text-zinc-600 hover:text-red-400 hover:bg-red-500/[0.04] flex items-center justify-center transition-all"><Trash2 className="w-3 h-3" /></button>
                  </div>

                  {/* Staff inspection panel */}
                  <AnimatePresence initial={false}>
                  {expandedTeamId === team.id && (
                    <motion.div
                      initial={{ opacity: 0, height: 0 }}
                      animate={{ opacity: 1, height: 'auto' }}
                      exit={{ opacity: 0, height: 0 }}
                      transition={{ duration: 0.25, ease: [0.4, 0, 0.2, 1] }}
                      className="overflow-hidden"
                    >
                    <div className="px-5 pb-4 pt-3 border-t border-zinc-800/30 space-y-2">
                      {staffLoading ? (
                        <div className="flex justify-center py-4"><div className="w-4 h-4 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" /></div>
                      ) : teamStaff.length === 0 ? (
                        <p className="text-[10px] text-zinc-600 text-center py-4">{t('admin.teams_mgmt.no_staff')}</p>
                      ) : (
                        teamStaff.map((s: TeamStaffMember) => {
                          const rc = s.role === 'HEAD_COACH' ? 'text-yellow-500' : s.role === 'ASSISTANT_COACH' ? 'text-blue-400' : 'text-zinc-400';
                          return (
                            <div key={s.id} className="flex items-center justify-between bg-zinc-800/30 px-3 py-2.5 rounded-xl border border-zinc-800/30 hover:border-zinc-700/40 transition-all">
                              <div>
                                <p className="text-xs text-white font-bold">{s.firstName} {s.lastName}</p>
                                <p className="text-[9px] text-zinc-500">{s.email} · <span className={`font-bold uppercase ${rc}`}>{formatStaffRole(s.role)}</span></p>
                              </div>
                              <button onClick={() => removeStaff(team.id, s.id)} className="p-1.5 bg-red-500/10 text-red-400 rounded-lg hover:bg-red-500/20 transition-all" title={t('admin.teams_mgmt.remove_staff_title')}>
                                <Trash2 className="w-3 h-3" />
                              </button>
                            </div>
                          );
                        })
                      )}
                    </div>
                    </motion.div>
                  )}
                  </AnimatePresence>
                </motion.div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* ═══════ TEAM REQUESTS (onboarding submissions) ═══════ */}
      {section === 'requests' && (
        <TeamRequestsSection
          onboardRequests={onboardRequests}
          filteredOnboard={filteredOnboard}
          onboardFilter={onboardFilter}
          approveOnboarding={approveOnboarding}
          rejectOnboarding={rejectOnboarding}
          setOnboardFilter={setOnboardFilter}
        />
      )}

      {/* ═══════ COACH APPLICATIONS ═══════ */}
      {section === 'applications' && (
        <CoachApplicationsSection
          coachApps={coachApps}
          filteredApps={filteredApps}
          appFilter={appFilter}
          expandedAppId={expandedAppId}
          rejectingId={rejectingId}
          rejectNotes={rejectNotes}
          approveAndProvision={approveAndProvision}
          rejectApplication={rejectApplication}
          archiveApplication={archiveApplication}
          reconsiderApplication={reconsiderApplication}
          setAppFilter={setAppFilter}
          setExpandedAppId={setExpandedAppId}
          setRejectingId={setRejectingId}
          setRejectNotes={setRejectNotes}
        />
      )}

      {/* ═══════ REQUEST APPROVALS ═══════ */}
      {section === 'approvals' && <RequestApprovals />}

      {/* ═══════ INTEREST LOG (MATCH APPROVALS) ═══════ */}
      {section === 'matches' && <MatchApprovals />}

      {/* ═══════ ROSTER MOVEMENTS ═══════ */}
      {section === 'movements' && <RosterMovementLog />}
    </div>
  );
};

export default TeamManagement;
