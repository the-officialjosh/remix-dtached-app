import React, { useState, useEffect } from 'react';
import { Plus, Edit2, CheckCircle, XCircle, Clock, Trophy, Shield, ClipboardCheck, Check, X, Copy, MapPin, Mail, Trash2, Users, User, ChevronDown, ChevronUp, Archive, RefreshCw, Download, ClipboardList, Heart, ArrowRightLeft, ChevronRight, Sparkles } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { formatStaffRole, cn, approvalStatusClasses, approvalStatusTextColor } from '../../lib/utils';
import type { TeamStandings, Team, OnboardRequest, CoachApplication, TeamStaffMember, ProvisionResult } from '../../types';
import { api } from '../../lib/apiService';
import { useToast } from '../../hooks/useToast';
import RequestApprovals from './RequestApprovals';
import MatchApprovals from './MatchApprovals';
import RosterMovementLog from './RosterMovementLog';

type Section = 'teams' | 'requests' | 'applications' | 'approvals' | 'matches' | 'movements';

const TeamManagement = ({ teams, onUpdate, initialExpandAppId }: { teams: TeamStandings[]; onUpdate: () => void; initialExpandAppId?: number }) => {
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
      showToast('Team approved'); onUpdate(); refreshTeams();
    } catch { showToast('Failed to approve team', 'error'); }
  };

  const handleReject = async (teamId: number) => {
    try {
      await api.admin.rejectTeam(teamId);
      showToast('Team rejected'); onUpdate(); refreshTeams();
    } catch { showToast('Failed to reject team', 'error'); }
  };

  const deleteTeam = async (teamId: number) => {
    if (!confirm('Permanently delete this team? Players will be released as free agents.')) return;
    try {
      await api.admin.deleteTeam(teamId);
      showToast('Team deleted'); refreshTeams(); onUpdate();
    } catch { showToast('Network error', 'error'); }
  };

  const resendProvisioningEmail = async (teamId: number) => {
    try {
      await api.admin.resendProvisioning(teamId);
      showToast('Provisioning email resent');
    } catch (err: unknown) {
      showToast(err instanceof Error ? err.message : 'Failed to resend', 'error');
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
    if (!confirm('Remove this staff member from the team? This is an admin override.')) return;
    try {
      await api.admin.removeTeamStaff(teamId, staffId);
      showToast('Staff removed'); toggleStaff(teamId);
    } catch { showToast('Network error', 'error'); }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingTeam) return;
    try {
      await api.admin.updateTeam(editingTeam.id, { name: editingTeam.name, type: editingTeam.type || '7v7', division: editingTeam.division || '', city: editingTeam.city || '', provinceState: editingTeam.provinceState || '', bio: editingTeam.bio || '' });
      showToast('Team updated');
      setEditingTeam(null); onUpdate(); refreshTeams();
    } catch { showToast('Failed to save team', 'error'); }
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
      showToast(err instanceof Error ? err.message : 'Failed to provision team', 'error');
    }
    setSubmitting(false);
  };

  const copyCredentials = () => {
    if (!provisionResult) return;
    let text = `Team: ${provisionResult.teamName}\nTeam Tag: ${provisionResult.teamTag}\nPlayer Invite Code: ${provisionResult.inviteCode}\n\n`;
    if (provisionResult.coachTempPassword) {
      text += `COACH LOGIN\nEmail: ${provisionResult.coachEmail}\nTemp Password: ${provisionResult.coachTempPassword}\n\n`;
    } else {
      text += `Coach (existing account): ${provisionResult.coachEmail}\n\n`;
    }
    text += 'Share the Team Tag with coaches and managers.\nShare the Player Invite Code with players to join the roster.';
    navigator.clipboard.writeText(text); showToast('Credentials copied to clipboard');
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
        showToast(`Approved & provisioned team "${data.teamName}"`);
      } else {
        showToast(data.message || 'Approved');
      }
      loadOnboarding(); refreshTeams(); onUpdate();
    } catch { showToast('Failed to approve & provision', 'error'); }
  };

  const rejectOnboarding = async (id: number) => {
    const notes = prompt('Rejection reason (optional):') || '';
    try {
      await api.admin.rejectOnboardingRequest(id, { notes });
      showToast('Request rejected'); loadOnboarding();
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
      showToast('Application approved — Coach role assigned'); loadApplications();
    } catch { showToast('Failed to approve', 'error'); }
  };

  const approveAndProvision = async (id: number) => {
    try {
      const data = await api.admin.approveAndProvisionCoachApp(id) as ProvisionResult & { message?: string };
      if (data.teamName) {
        showToast(`Approved & provisioned team "${data.teamName}" — Tag: ${data.teamTag} | Invite: ${data.inviteCode}`);
      } else {
        showToast(data.message || 'Approved (no team to provision)');
      }
      loadApplications();
    } catch { showToast('Failed to approve & provision', 'error'); }
  };

  const rejectApplication = async (id: number) => {
    try {
      await api.admin.rejectCoachApplication(id, { notes: rejectNotes });
      showToast('Application rejected'); setRejectingId(null); setRejectNotes(''); loadApplications();
    } catch { showToast('Failed to reject', 'error'); }
  };

  const archiveApplication = async (id: number) => {
    try {
      await api.admin.archiveCoachApp(id);
      showToast('Application archived'); loadApplications();
    } catch { showToast('Failed to archive', 'error'); }
  };

  const reconsiderApplication = async (id: number) => {
    try {
      await api.admin.reconsiderCoachApp(id);
      showToast('Application reconsidered — moved back to pending'); loadApplications();
    } catch { showToast('Failed to reconsider', 'error'); }
  };

  const statusIcon = (status: string) => {
    switch (status?.toUpperCase()) {
      case 'APPROVED': return <CheckCircle className="w-3 h-3 text-green-500" />;
      case 'REJECTED': return <XCircle className="w-3 h-3 text-red-500" />;
      default: return <Clock className="w-3 h-3 text-yellow-500" />;
    }
  };

  const filteredOnboard = onboardFilter === 'ALL' ? onboardRequests : onboardRequests.filter(a => a.status === onboardFilter);
  // Filter out general contact submissions — they belong in Support Inbox, not Coach Apps
  const coachApps = applications.filter(a => !a.notes?.startsWith('[GENERAL CONTACT]'));
  const filteredApps = appFilter === 'ALL'
    ? coachApps.filter(a => a.status !== 'ARCHIVED')
    : coachApps.filter(a => a.status === appFilter);
  const pendingOnboard = onboardRequests.filter(r => r.status === 'APPLIED').length;
  const pendingApps = coachApps.filter(a => a.status === 'APPLIED').length;

  return (
    <div className="space-y-6">
      {ToastOverlay}

      {/* Section toggle — premium sub-tab bar */}
      <div className="space-y-4">
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-xl bg-yellow-500/10 border border-yellow-500/20">
            <Trophy className="w-5 h-5 text-yellow-500" />
          </div>
          <div>
            <h3 className="text-xl font-black text-white uppercase tracking-tighter">Teams</h3>
            <p className="text-[10px] text-zinc-600 uppercase tracking-widest font-bold">Manage teams, approvals & roster</p>
          </div>
        </div>
        <div className="overflow-x-auto scrollbar-none">
          <div className="flex gap-1.5 bg-zinc-900/60 backdrop-blur-sm p-1.5 rounded-2xl border border-zinc-800/50 flex-nowrap whitespace-nowrap">
            {[
              { key: 'teams' as Section, label: 'Manage', icon: Trophy, badge: 0 },
              { key: 'requests' as Section, label: 'Requests', icon: ClipboardCheck, badge: pendingOnboard },
              { key: 'applications' as Section, label: 'Coach Apps', icon: Shield, badge: pendingApps },
              { key: 'approvals' as Section, label: 'Approvals', icon: ClipboardList, badge: 0 },
              { key: 'matches' as Section, label: 'Interest', icon: Heart, badge: 0 },
              { key: 'movements' as Section, label: 'Movements', icon: ArrowRightLeft, badge: 0 },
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
      </div>

      {/* ═══════ TEAMS MANAGE ═══════ */}
      {section === 'teams' && (
        <div className="space-y-6">
          {/* Provision button + Export — premium action bar */}
          <div className="flex justify-end gap-3">
            <button onClick={() => api.admin.exportTeams()} className="flex items-center gap-2 px-4 py-2.5 text-xs font-bold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 hover:border-zinc-700 rounded-xl transition-all group">
              <Download className="w-3.5 h-3.5 text-zinc-600 group-hover:text-yellow-500 transition-colors" /> Export CSV
            </button>
            <button onClick={() => { setShowProvForm(!showProvForm); setProvisionResult(null); }} className="flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all">
              {showProvForm ? <X className="w-4 h-4" /> : <Plus className="w-4 h-4" />}
              {showProvForm ? 'Cancel' : 'Provision Team'}
            </button>
          </div>

          {/* Provision Success */}
          {provisionResult && (
            <motion.div initial={{ opacity: 0, scale: 0.98 }} animate={{ opacity: 1, scale: 1 }} className="bg-gradient-to-br from-green-500/10 to-emerald-600/5 border border-green-500/20 rounded-2xl p-8 space-y-6 shadow-xl shadow-green-500/5">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="p-3 bg-green-500/15 rounded-xl border border-green-500/20"><Sparkles className="w-6 h-6 text-green-400"/></div>
                  <div>
                    <h4 className="text-xl font-black text-green-400 uppercase italic">Team Provisioned</h4>
                    <p className="text-sm text-green-400/80">Team <strong className="text-white">{provisionResult.teamName}</strong> is now live.</p>
                  </div>
                </div>
                <button onClick={() => setProvisionResult(null)} className="px-3 py-1 bg-zinc-800 rounded-full text-xs text-white">Dismiss</button>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                  <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">Team Tag (Admins)</p>
                  <p className="text-yellow-500 text-lg font-black">{provisionResult.teamTag}</p>
                  <p className="text-zinc-600 text-[10px]">Share with coaches & managers</p>
                </div>
                <div className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                  <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">Player Invite Code</p>
                  <p className="text-yellow-500 text-lg font-black">{provisionResult.inviteCode}</p>
                  <p className="text-zinc-600 text-[10px]">Share with players to join roster</p>
                </div>
                <div className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                  <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">Head Coach</p>
                  <p className="text-white">{provisionResult.coachEmail}</p>
                  {provisionResult.coachTempPassword ? (
                    <p className="text-zinc-300">Temp PW: <span className="text-yellow-500">{provisionResult.coachTempPassword}</span></p>
                  ) : (
                    <p className="text-zinc-500 text-[10px]">Existing account — no new password</p>
                  )}
                </div>
              </div>
              <button onClick={copyCredentials} className="flex items-center gap-2 px-5 py-3.5 bg-yellow-500 text-black text-xs font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 w-full justify-center transition-all"><Copy className="w-4 h-4" /> Copy All Details</button>
            </motion.div>
          )}

          {/* Provision Form — simplified to 3 fields */}
          {showProvForm && !provisionResult && (
            <motion.form initial={{ opacity: 0, y: -10 }} animate={{ opacity: 1, y: 0 }} onSubmit={submitProvisioning} className="bg-zinc-900/60 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-6">
              <div>
                <h4 className="text-xs font-black text-zinc-400 uppercase tracking-widest mb-4 flex items-center gap-2"><Trophy className="w-3.5 h-3.5" /> Provision New Team</h4>
                <p className="text-zinc-500 text-xs mb-4">Enter team name, city, and head coach email. The coach will receive the team tag to complete setup.</p>
                <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><Trophy className="w-3 h-3" /> Team Name</label>
                    <input required placeholder="e.g. Montreal Dragons" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.teamName} onChange={e => setProvForm({...provForm, teamName: e.target.value})} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><MapPin className="w-3 h-3" /> City</label>
                    <input placeholder="e.g. Montreal" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.city} onChange={e => setProvForm({...provForm, city: e.target.value})} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><MapPin className="w-3 h-3" /> Province / State</label>
                    <input placeholder="e.g. QC" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.provinceState} onChange={e => setProvForm({...provForm, provinceState: e.target.value})} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><User className="w-3 h-3" /> Coach Full Name</label>
                    <input required placeholder="e.g. John Smith" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.coachName} onChange={e => setProvForm({...provForm, coachName: e.target.value})} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[10px] text-zinc-500 uppercase font-bold flex items-center gap-1"><Mail className="w-3 h-3" /> Head Coach Email</label>
                    <input required type="email" placeholder="coach@email.com" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white focus:border-yellow-500 transition-colors" value={provForm.coachEmail} onChange={e => setProvForm({...provForm, coachEmail: e.target.value})} />
                  </div>
                </div>
              </div>
              <button disabled={submitting} type="submit" className="w-full bg-yellow-500 text-black font-black uppercase tracking-widest py-4 rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 disabled:opacity-50 transition-all">{submitting ? 'Provisioning...' : 'Provision Team'}</button>
            </motion.form>
          )}

          {/* Edit Team Form */}
          {editingTeam && (
            <form onSubmit={handleSave} className="bg-zinc-800/50 p-6 rounded-3xl border border-zinc-700 space-y-4">
              <h4 className="text-xs font-black text-zinc-400 uppercase tracking-widest mb-2">Edit Team</h4>
              <div className="grid grid-cols-2 gap-4">
                <input placeholder="Team Name" className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.name || ''} onChange={e => setEditingTeam({...editingTeam, name: e.target.value})} required />
                <select className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.type || '7v7'} onChange={e => setEditingTeam({...editingTeam, type: e.target.value})}>
                  <option value="7v7">7v7</option>
                  <option value="Flag">Flag</option>
                  <option value="11v11">11v11</option>
                  <option value="5v5">5v5</option>
                </select>
                <input placeholder="Division" className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.division || ''} onChange={e => setEditingTeam({...editingTeam, division: e.target.value})} />
                <input placeholder="City" className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.city || ''} onChange={e => setEditingTeam({...editingTeam, city: e.target.value})} />
                <input placeholder="Province / State" className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.provinceState || ''} onChange={e => setEditingTeam({...editingTeam, provinceState: e.target.value})} />
              </div>
              <textarea placeholder="Team Bio" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white h-20" value={editingTeam.bio || ''} onChange={e => setEditingTeam({...editingTeam, bio: e.target.value})} />
              <div className="flex justify-end gap-3">
                <button type="button" onClick={() => setEditingTeam(null)} className="px-6 py-2 text-zinc-500 font-bold text-xs uppercase">Cancel</button>
                <button type="submit" className="px-6 py-2 bg-yellow-500 text-zinc-950 font-bold rounded-full text-xs uppercase flex items-center gap-2">Save</button>
              </div>
            </form>
          )}

          {/* Team Cards */}
          {!showProvForm && !provisionResult && !editingTeam && (
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
              {adminTeams.map((team: Team, i: number) => {
                const statusBg = team.status === 'APPROVED' ? 'bg-emerald-500/5' : team.status === 'REJECTED' ? 'bg-red-500/5' : 'bg-yellow-500/5';
                return (
                <motion.div
                  key={team.id}
                  initial={{ opacity: 0, y: 12 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: i * 0.04 }}
                  className={cn(
                    "relative bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 overflow-hidden group",
                    "hover:border-zinc-700/60 hover:shadow-xl hover:shadow-black/20 transition-all duration-300",
                    statusBg
                  )}
                >
                  <div className="p-5 space-y-3">
                    {/* Header */}
                    <div className="flex justify-between items-start">
                      <div>
                        <p className="text-white font-black text-sm">{team.name}</p>
                        <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-wider mt-0.5">{team.type || '7V7'} • {team.city || 'No City'}{team.provinceState ? `, ${team.provinceState}` : ''}</p>
                      </div>
                      <span className={cn("px-2 py-0.5 rounded-lg text-[8px] font-black uppercase tracking-wider", approvalStatusClasses(team.status))}>{team.status || 'PENDING'}</span>
                    </div>

                    {/* Credentials */}
                    <div className="space-y-1.5">
                      {team.teamTag && (
                        <div className="flex items-center gap-2 bg-zinc-800/40 px-3 py-1.5 rounded-lg">
                          <span className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">Tag</span>
                          <span className="text-[11px] text-yellow-500 font-mono font-bold ml-auto">{team.teamTag}</span>
                        </div>
                      )}
                      {team.inviteCode && (
                        <div className="flex items-center gap-2 bg-zinc-800/40 px-3 py-1.5 rounded-lg">
                          <span className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">Invite</span>
                          <span className="text-[11px] text-zinc-400 font-mono ml-auto">{team.inviteCode}</span>
                        </div>
                      )}
                    </div>

                    {/* Coach */}
                    {team.coachName && (
                      <div className="flex items-center gap-2">
                        <div className="w-6 h-6 rounded-full bg-zinc-800 border border-zinc-700 flex items-center justify-center text-[9px] font-black text-zinc-500">
                          {team.coachName[0]}
                        </div>
                        <span className="text-[10px] text-zinc-400 font-bold">{team.coachName}</span>
                      </div>
                    )}

                    {/* Approve/Reject for pending */}
                    {(!team.status || team.status === 'PENDING') && (
                      <div className="flex gap-2 pt-1">
                        <button onClick={() => handleApprove(team.id)} className="flex-1 py-2 bg-emerald-500/10 text-emerald-400 text-[10px] font-bold uppercase rounded-xl hover:bg-emerald-500/20 border border-emerald-500/10 transition-all">Approve</button>
                        <button onClick={() => handleReject(team.id)} className="flex-1 py-2 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-xl hover:bg-red-500/20 border border-red-500/10 transition-all">Reject</button>
                      </div>
                    )}
                  </div>

                  {/* Action bar */}
                  <div className="flex border-t border-zinc-800/40">
                    <button onClick={() => setEditingTeam(team)} className="flex-1 py-2.5 text-zinc-600 hover:text-yellow-500 hover:bg-zinc-800/30 flex items-center justify-center gap-1.5 text-[10px] uppercase font-bold transition-all"><Edit2 className="w-3 h-3" /> Edit</button>
                    <div className="w-px bg-zinc-800/40" />
                    <button onClick={() => toggleStaff(team.id)} className="flex-1 py-2.5 text-zinc-600 hover:text-blue-400 hover:bg-zinc-800/30 flex items-center justify-center gap-1.5 text-[10px] uppercase font-bold transition-all">
                      <Users className="w-3 h-3" /> Staff {expandedTeamId === team.id ? <ChevronUp className="w-3 h-3" /> : <ChevronDown className="w-3 h-3" />}
                    </button>
                    {team.status === 'APPROVED' && (
                      <>
                        <div className="w-px bg-zinc-800/40" />
                        <button onClick={() => resendProvisioningEmail(team.id)} className="py-2.5 px-3 text-zinc-600 hover:text-emerald-400 hover:bg-zinc-800/30 flex items-center justify-center gap-1.5 text-[10px] uppercase font-bold transition-all" title="Resend provisioning email">
                          <Mail className="w-3 h-3" />
                        </button>
                      </>
                    )}
                    <div className="w-px bg-zinc-800/40" />
                    <button onClick={() => deleteTeam(team.id)} className="py-2.5 px-3 text-zinc-600 hover:text-red-400 hover:bg-zinc-800/30 flex items-center justify-center transition-all"><Trash2 className="w-3 h-3" /></button>
                  </div>

                  {/* Staff inspection panel */}
                  {expandedTeamId === team.id && (
                    <div className="px-5 pb-4 pt-2 border-t border-zinc-800/30 space-y-2">
                      {staffLoading ? (
                        <div className="flex justify-center py-3"><div className="w-4 h-4 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" /></div>
                      ) : teamStaff.length === 0 ? (
                        <p className="text-[10px] text-zinc-600 text-center py-3">No staff on this team.</p>
                      ) : (
                        teamStaff.map((s: TeamStaffMember) => {
                          const rc = s.role === 'HEAD_COACH' ? 'text-yellow-500' : s.role === 'ASSISTANT_COACH' ? 'text-blue-400' : 'text-zinc-400';
                          return (
                            <div key={s.id} className="flex items-center justify-between bg-zinc-800/30 px-3 py-2.5 rounded-xl border border-zinc-800/30">
                              <div>
                                <p className="text-xs text-white font-bold">{s.firstName} {s.lastName}</p>
                                <p className="text-[9px] text-zinc-500">{s.email} · <span className={`font-bold uppercase ${rc}`}>{formatStaffRole(s.role)}</span></p>
                              </div>
                              <button onClick={() => removeStaff(team.id, s.id)} className="p-1.5 bg-red-500/10 text-red-400 rounded-lg hover:bg-red-500/20 transition-all" title="Remove staff">
                                <Trash2 className="w-3 h-3" />
                              </button>
                            </div>
                          );
                        })
                      )}
                    </div>
                  )}
                </motion.div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* ═══════ TEAM REQUESTS (onboarding submissions) ═══════ */}
      {section === 'requests' && (
        <div className="space-y-6">
          {/* Summary Stats */}
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
            {[
              { label: 'Total', value: onboardRequests.length, color: 'text-white', bg: 'bg-zinc-800/50 border-zinc-700' },
              { label: 'Pending', value: onboardRequests.filter(r => r.status === 'APPLIED').length, color: 'text-yellow-500', bg: 'bg-yellow-500/5 border-yellow-500/20' },
              { label: 'Approved', value: onboardRequests.filter(r => r.status === 'APPROVED').length, color: 'text-green-400', bg: 'bg-green-500/5 border-green-500/20' },
              { label: 'Rejected', value: onboardRequests.filter(r => r.status === 'REJECTED').length, color: 'text-red-400', bg: 'bg-red-500/5 border-red-500/20' },
            ].map(s => (
              <div key={s.label} className={cn("rounded-xl p-4 text-center border", s.bg)}>
                <p className={cn("text-2xl font-black", s.color)}>{s.value}</p>
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{s.label}</p>
              </div>
            ))}
          </div>

          {/* Filter Tabs */}
          <div className="flex gap-1 bg-zinc-900 border border-zinc-800 rounded-full p-1 w-fit">
            {['ALL', 'APPLIED', 'APPROVED', 'REJECTED'].map(f => (
              <button key={f} onClick={() => setOnboardFilter(f)} className={cn("px-4 py-1.5 text-[9px] font-bold uppercase rounded-full transition-all", onboardFilter === f ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white')}>{f === 'APPLIED' ? 'Pending' : f[0] + f.slice(1).toLowerCase()}</button>
            ))}
          </div>

          {filteredOnboard.length === 0 ? (
            <div className="p-16 text-center border border-zinc-800 border-dashed rounded-3xl bg-zinc-900/30">
              <div className="w-16 h-16 bg-zinc-800/50 rounded-2xl flex items-center justify-center mx-auto mb-4">
                <ClipboardCheck className="w-8 h-8 text-zinc-700" />
              </div>
              <h4 className="text-white font-bold text-sm mb-1">No Requests</h4>
              <p className="text-zinc-500 text-xs max-w-sm mx-auto">
                No team interest submissions{onboardFilter !== 'ALL' ? ` with status "${onboardFilter === 'APPLIED' ? 'Pending' : onboardFilter.toLowerCase()}"` : ''}.
              </p>
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
              {filteredOnboard.map((req: OnboardRequest) => {
                const createdDate = req.createdAt ? new Date(req.createdAt).toLocaleDateString('en-CA', { month: 'short', day: 'numeric', year: 'numeric' }) : null;
                const statusColors = approvalStatusClasses(req.status);

                return (
                  <div key={req.id} className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 hover:border-zinc-600 transition-all">
                    {/* Header */}
                    <div className="flex justify-between items-start mb-4">
                      <div className="min-w-0">
                        <h4 className="text-lg font-black text-white italic uppercase tracking-tighter truncate">{req.teamName}</h4>
                        <div className="flex items-center gap-2 mt-1 flex-wrap">
                          {req.type && (
                            <span className="px-2 py-0.5 bg-blue-500/10 text-blue-400 rounded-lg text-[9px] font-black uppercase tracking-wider border border-blue-500/20">
                              {req.type}
                            </span>
                          )}
                          {req.division && (
                            <span className="px-2 py-0.5 bg-zinc-700/50 text-zinc-400 rounded-lg text-[9px] font-bold uppercase">
                              {req.division}
                            </span>
                          )}
                          {createdDate && (
                            <span className="text-[9px] text-zinc-600">{createdDate}</span>
                          )}
                        </div>
                      </div>
                      <span className={cn("px-2.5 py-1 text-[9px] font-black uppercase rounded-full border shrink-0", statusColors)}>
                        {req.status === 'APPLIED' ? 'PENDING' : req.status}
                      </span>
                    </div>

                    {/* Details */}
                    <div className="space-y-3">
                      {/* Location */}
                      {(req.city || req.provinceState) && (
                        <div className="flex items-center gap-2 text-xs text-zinc-400">
                          <MapPin className="w-3.5 h-3.5 text-zinc-600 shrink-0" />
                          <span>{req.city}{req.city && req.provinceState ? ', ' : ''}{req.provinceState}</span>
                        </div>
                      )}

                      {/* Coach Contact Card */}
                      <div className="bg-zinc-900/50 p-4 rounded-xl border border-zinc-800/50 space-y-2">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1">
                          <Shield className="w-3 h-3" /> Head Coach
                        </p>
                        <p className="text-sm text-white font-bold">{req.coachFirstName} {req.coachLastName}</p>
                        <div className="flex items-center gap-2 text-xs">
                          <Mail className="w-3 h-3 text-zinc-600 shrink-0" />
                          <span className="text-zinc-400">{req.coachEmail}</span>
                        </div>
                        {req.coachPhone && (
                          <div className="flex items-center gap-2 text-xs">
                            <span className="text-zinc-600">📱</span>
                            <span className="text-zinc-400">{req.coachPhone}</span>
                          </div>
                        )}
                      </div>

                      {/* Notes */}
                      {req.notes && (
                        <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                          <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">Notes</p>
                          <p className="text-xs text-zinc-400">{req.notes}</p>
                        </div>
                      )}

                      {/* Admin rejection notes */}
                      {req.adminNotes && req.status === 'REJECTED' && (
                        <div className="bg-red-500/5 border border-red-500/10 px-3 py-2 rounded-lg">
                          <p className="text-[9px] text-red-400/60 uppercase font-bold mb-1">Rejection Reason</p>
                          <p className="text-xs text-red-400/80">{req.adminNotes}</p>
                        </div>
                      )}
                    </div>

                    {/* Actions */}
                    {req.status === 'APPLIED' && (
                      <div className="flex gap-2 pt-4 mt-4 border-t border-zinc-800/50">
                        <button
                          onClick={() => approveOnboarding(req.id)}
                          className="flex items-center gap-1.5 px-4 py-2.5 bg-green-500/10 text-green-400 text-xs font-bold uppercase rounded-xl border border-green-500/20 hover:bg-green-500/20 transition-all"
                        >
                          <CheckCircle className="w-3.5 h-3.5" /> Approve & Provision
                        </button>
                        <button
                          onClick={() => rejectOnboarding(req.id)}
                          className="flex items-center gap-1.5 px-4 py-2.5 bg-red-500/10 text-red-400 text-xs font-bold uppercase rounded-xl border border-red-500/20 hover:bg-red-500/20 transition-all"
                        >
                          <XCircle className="w-3.5 h-3.5" /> Reject
                        </button>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* ═══════ COACH APPLICATIONS ═══════ */}
      {section === 'applications' && (
        <div className="space-y-6">
          {/* Summary Stats */}
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
            {[
              { label: 'Total', value: coachApps.length, color: 'text-white', bg: 'bg-zinc-800/50 border-zinc-700' },
              { label: 'Pending', value: coachApps.filter(a => a.status === 'APPLIED').length, color: 'text-yellow-500', bg: 'bg-yellow-500/5 border-yellow-500/20' },
              { label: 'Approved', value: coachApps.filter(a => a.status === 'APPROVED').length, color: 'text-green-400', bg: 'bg-green-500/5 border-green-500/20' },
              { label: 'Rejected', value: coachApps.filter(a => a.status === 'REJECTED').length, color: 'text-red-400', bg: 'bg-red-500/5 border-red-500/20' },
            ].map(s => (
              <div key={s.label} className={cn("rounded-xl p-4 text-center border", s.bg)}>
                <p className={cn("text-2xl font-black", s.color)}>{s.value}</p>
                <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{s.label}</p>
              </div>
            ))}
          </div>

          {/* Filter Tabs */}
          <div className="flex gap-1 bg-zinc-900 border border-zinc-800 rounded-full p-1 w-fit">
            {['ALL', 'APPLIED', 'APPROVED', 'REJECTED', 'ARCHIVED'].map(f => (
              <button key={f} onClick={() => setAppFilter(f)} className={cn("px-4 py-1.5 text-[9px] font-bold uppercase rounded-full transition-all", appFilter === f ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white')}>{f === 'APPLIED' ? 'Pending' : f[0] + f.slice(1).toLowerCase()}</button>
            ))}
          </div>

          {filteredApps.length === 0 ? (
            <div className="p-16 text-center border border-zinc-800 border-dashed rounded-3xl bg-zinc-900/30">
              <div className="w-16 h-16 bg-zinc-800/50 rounded-2xl flex items-center justify-center mx-auto mb-4">
                <Shield className="w-8 h-8 text-zinc-700" />
              </div>
              <h4 className="text-white font-bold text-sm mb-1">No Applications</h4>
              <p className="text-zinc-500 text-xs max-w-sm mx-auto">
                No coach applications{appFilter !== 'ALL' ? ` with status "${appFilter === 'APPLIED' ? 'Pending' : appFilter.toLowerCase()}"` : ''}.
              </p>
            </div>
          ) : (
            <div className="space-y-2">
              {filteredApps.map((app: CoachApplication) => {
                const createdDate = app.createdAt ? new Date(app.createdAt).toLocaleDateString('en-CA', { month: 'short', day: 'numeric', year: 'numeric' }) : null;
                const statusColors = approvalStatusClasses(app.status);

                const isExpanded = expandedAppId === app.id;

                // Parse structured notes
                const isTeamInterest = app.notes?.startsWith('[TEAM INTEREST SUBMISSION]');
                const parsedFields: { label: string; value: string }[] = [];
                let achievementsBlock = '';
                let strengthsBlock = '';
                let gameFilmBlock = '';

                if (isTeamInterest && app.notes) {
                  const lines = app.notes.split('\n');
                  let section = '';
                  for (const line of lines) {
                    if (line.startsWith('[TEAM INTEREST SUBMISSION]')) continue;
                    if (line.startsWith('Program: ')) parsedFields.push({ label: 'Program', value: line.replace('Program: ', '') });
                    else if (line.startsWith('Division: ')) parsedFields.push({ label: 'Division', value: line.replace('Division: ', '') });
                    else if (line.startsWith('Event Interest: ')) parsedFields.push({ label: 'Event', value: line.replace('Event Interest: ', '') });
                    else if (line.startsWith('Achievements:')) section = 'achievements';
                    else if (line.startsWith('Strengths & Notable Players:')) section = 'strengths';
                    else if (line.startsWith('Game Film / Highlights:')) section = 'film';
                    else if (line.trim()) {
                      if (section === 'achievements') achievementsBlock += (achievementsBlock ? '\n' : '') + line;
                      else if (section === 'strengths') strengthsBlock += (strengthsBlock ? '\n' : '') + line;
                      else if (section === 'film') gameFilmBlock += (gameFilmBlock ? '\n' : '') + line;
                    }
                  }
                }

                return (
                  <div key={app.id} className={cn("border rounded-2xl transition-all duration-200", isExpanded ? 'bg-zinc-800/50 border-zinc-600 shadow-lg shadow-black/10' : 'bg-zinc-800/30 border-zinc-800 hover:border-zinc-700')}>
                    {/* Accordion Header */}
                    <button
                      onClick={() => setExpandedAppId(isExpanded ? null : app.id)}
                      className="w-full flex items-center justify-between px-5 py-4 text-left"
                    >
                      <div className="flex items-center gap-3 min-w-0">
                        <div className="w-8 h-8 rounded-full bg-zinc-700 flex items-center justify-center shrink-0">
                          <span className="text-[10px] font-black text-yellow-500">
                            {(app.fullName || app.firstName || '?')[0].toUpperCase()}
                          </span>
                        </div>
                        <div className="min-w-0">
                          <p className="text-sm font-bold text-white truncate">
                            {app.fullName || `${app.firstName || ''} ${app.lastName || ''}`.trim() || 'Unknown'}
                          </p>
                          <p className="text-[10px] text-zinc-500 truncate">
                            {app.email}{app.teamName && !app.teamName.startsWith('[Contact:') ? ` · ${app.teamName}` : ''}{app.city ? ` · ${app.city}` : ''}
                          </p>
                        </div>
                      </div>
                      <div className="flex items-center gap-3 shrink-0">
                        {createdDate && <span className="text-[9px] text-zinc-600 hidden md:block">{createdDate}</span>}
                        <span className={cn("px-2 py-0.5 text-[9px] font-black uppercase rounded-full border", statusColors)}>
                          {app.status === 'APPLIED' ? 'PENDING' : app.status}
                        </span>
                        <motion.div animate={{ rotate: isExpanded ? 180 : 0 }} transition={{ duration: 0.2 }}>
                          <ChevronDown className="w-4 h-4 text-zinc-500" />
                        </motion.div>
                      </div>
                    </button>

                    {/* Accordion Body */}
                    <AnimatePresence initial={false}>
                    {isExpanded && (
                      <motion.div
                        initial={{ opacity: 0, height: 0 }}
                        animate={{ opacity: 1, height: 'auto' }}
                        exit={{ opacity: 0, height: 0 }}
                        transition={{ duration: 0.25, ease: [0.4, 0, 0.2, 1] }}
                        className="overflow-hidden"
                      >
                      <div className="px-5 pb-5 space-y-4 border-t border-zinc-800">
                        {/* Contact Info */}
                        <div className="bg-zinc-900/50 p-4 rounded-xl border border-zinc-800/50 space-y-2 mt-4">
                          <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1">
                            <Shield className="w-3 h-3" /> Contact Info
                          </p>
                          <div className="flex items-center gap-2 text-xs">
                            <Mail className="w-3 h-3 text-zinc-600 shrink-0" />
                            <span className="text-zinc-400">{app.email}</span>
                          </div>
                          {app.phone && app.phone !== 'No phone' && (
                            <div className="flex items-center gap-2 text-xs">
                              <span className="text-zinc-600">📱</span>
                              <span className="text-zinc-400">{app.phone}</span>
                            </div>
                          )}
                          {(app.city || app.leagueOrOrg) && (
                            <div className="flex items-center gap-3 flex-wrap">
                              {app.city && (
                                <div className="flex items-center gap-1.5 text-xs text-zinc-400">
                                  <MapPin className="w-3 h-3 text-zinc-600 shrink-0" />
                                  <span>{app.city}</span>
                                </div>
                              )}
                              {app.leagueOrOrg && (
                                <div className="flex items-center gap-1.5 text-xs text-zinc-400">
                                  <Trophy className="w-3 h-3 text-zinc-600 shrink-0" />
                                  <span>{app.leagueOrOrg}</span>
                                </div>
                              )}
                            </div>
                          )}
                          {app.socialOrWebsite && (
                            <div className="flex items-center gap-2 text-xs">
                              <span className="text-cyan-500 truncate">{app.socialOrWebsite}</span>
                            </div>
                          )}
                        </div>

                        {/* Parsed structured fields (Team Interest) */}
                        {isTeamInterest && parsedFields.length > 0 && (
                          <div className="flex flex-wrap gap-2">
                            {parsedFields.map((f, i) => (
                              <div key={i} className="bg-zinc-900/50 px-3 py-2 rounded-xl border border-zinc-800/50">
                                <p className="text-[8px] text-zinc-600 uppercase font-bold tracking-widest">{f.label}</p>
                                <p className="text-xs text-white font-bold mt-0.5">{f.value || '—'}</p>
                              </div>
                            ))}
                          </div>
                        )}

                        {achievementsBlock && (
                          <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                            <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">🏆 Achievements</p>
                            <p className="text-xs text-zinc-400 whitespace-pre-wrap">{achievementsBlock}</p>
                          </div>
                        )}
                        {strengthsBlock && (
                          <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                            <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">💪 Strengths & Notable Players</p>
                            <p className="text-xs text-zinc-400 whitespace-pre-wrap">{strengthsBlock}</p>
                          </div>
                        )}
                        {gameFilmBlock && (
                          <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                            <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">🎬 Game Film</p>
                            <p className="text-xs text-cyan-500 whitespace-pre-wrap break-all">{gameFilmBlock}</p>
                          </div>
                        )}

                        {/* Fallback: raw notes */}
                        {!isTeamInterest && app.notes && (
                          <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                            <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">Notes</p>
                            <p className="text-xs text-zinc-400 whitespace-pre-wrap">{app.notes}</p>
                          </div>
                        )}

                        {/* Admin rejection notes */}
                        {app.adminNotes && app.status === 'REJECTED' && (
                          <div className="bg-red-500/5 border border-red-500/10 px-3 py-2 rounded-lg">
                            <p className="text-[9px] text-red-400/60 uppercase font-bold mb-1">Rejection Reason</p>
                            <p className="text-xs text-red-400/80">{app.adminNotes}</p>
                          </div>
                        )}

                        {/* Actions */}
                        <div className="flex gap-2 pt-3 border-t border-zinc-800/50 flex-wrap">
                          {/* Approve & Provision — only for APPLIED */}
                          {app.status === 'APPLIED' && (
                            <button
                              onClick={() => approveAndProvision(app.id)}
                              className="flex items-center gap-1.5 px-4 py-2 bg-green-500/10 text-green-400 text-xs font-bold uppercase rounded-xl border border-green-500/20 hover:bg-green-500/20 transition-all"
                            >
                              <CheckCircle className="w-3.5 h-3.5" /> Approve & Provision Team
                            </button>
                          )}

                          {/* Reject — for APPLIED, or Revoke — for APPROVED */}
                          {(app.status === 'APPLIED' || app.status === 'APPROVED') && (
                            rejectingId === app.id ? (
                              <div className="flex-1 flex gap-2">
                                <input placeholder={app.status === 'APPROVED' ? 'Reason for revoking...' : 'Rejection notes...'} value={rejectNotes} onChange={e => setRejectNotes(e.target.value)} className="flex-1 bg-zinc-900 border border-zinc-700 rounded-lg px-3 py-1.5 text-xs text-white" />
                                <button onClick={() => rejectApplication(app.id)} className="px-3 py-1.5 bg-red-500 text-white text-[10px] font-bold uppercase rounded-lg">Confirm</button>
                                <button onClick={() => { setRejectingId(null); setRejectNotes(''); }} className="px-3 py-1.5 text-zinc-500 text-[10px] font-bold uppercase">Cancel</button>
                              </div>
                            ) : (
                              <button
                                onClick={() => setRejectingId(app.id)}
                                className="flex items-center gap-1.5 px-4 py-2 bg-red-500/10 text-red-400 text-xs font-bold uppercase rounded-xl border border-red-500/20 hover:bg-red-500/20 transition-all"
                              >
                                <XCircle className="w-3.5 h-3.5" /> {app.status === 'APPROVED' ? 'Revoke' : 'Reject'}
                              </button>
                            )
                          )}

                          {/* Reconsider — for REJECTED or ARCHIVED */}
                          {(app.status === 'REJECTED' || app.status === 'ARCHIVED') && (
                            <button
                              onClick={() => reconsiderApplication(app.id)}
                              className="flex items-center gap-1.5 px-4 py-2 bg-blue-500/10 text-blue-400 text-xs font-bold uppercase rounded-xl border border-blue-500/20 hover:bg-blue-500/20 transition-all"
                            >
                              <RefreshCw className="w-3.5 h-3.5" /> Reconsider
                            </button>
                          )}

                          {/* Archive — for any non-archived */}
                          {app.status !== 'ARCHIVED' && (
                            <button
                              onClick={() => archiveApplication(app.id)}
                              className="flex items-center gap-1.5 px-4 py-2 bg-zinc-700/30 text-zinc-500 text-xs font-bold uppercase rounded-xl border border-zinc-700/30 hover:bg-zinc-700/50 hover:text-zinc-300 transition-all ml-auto"
                            >
                              <Archive className="w-3.5 h-3.5" /> Archive
                            </button>
                          )}
                        </div>
                      </div>
                      </motion.div>
                    )}
                    </AnimatePresence>
                  </div>
                );
              })}
            </div>
          )}
        </div>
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
