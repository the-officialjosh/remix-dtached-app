import React, { useState, useEffect } from 'react';
import { Plus, Save, Edit2, CheckCircle, XCircle, Clock, Trophy, Shield, ClipboardCheck, Check, X, Copy } from 'lucide-react';
import { cn } from '../../lib/utils';
import type { TeamStandings } from '../../types';
import { API_URL as API } from '../../lib/api';

type Section = 'teams' | 'onboarding' | 'applications';

const TeamManagement = ({ teams, onUpdate }: { teams: TeamStandings[]; onUpdate: () => void }) => {
  const [section, setSection] = useState<Section>('teams');
  const [editingTeam, setEditingTeam] = useState<any | null>(null);
  const [adminTeams, setAdminTeams] = useState<any[]>([]);
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'error' } | null>(null);
  const token = localStorage.getItem('dtached_token');

  // Onboarding state
  const [onboardRequests, setOnboardRequests] = useState<any[]>([]);
  const [onboardFilter, setOnboardFilter] = useState('APPLIED');
  const [showProvForm, setShowProvForm] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [provisionResult, setProvisionResult] = useState<any>(null);
  const [provForm, setProvForm] = useState({ teamName: '', type: '7v7', division: 'Elite', city: '', provinceState: '', bio: '', coachFirstName: '', coachLastName: '', coachEmail: '', coachPhone: '', managerCount: 0, managers: [] as { firstName: string; lastName: string; email: string }[] });

  // Coach applications state
  const [applications, setApplications] = useState<any[]>([]);
  const [appFilter, setAppFilter] = useState('ALL');
  const [rejectNotes, setRejectNotes] = useState('');
  const [rejectingId, setRejectingId] = useState<number | null>(null);

  const authHeaders = { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` };

  const showToast = (message: string, type: 'success' | 'error' = 'success') => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 3000);
  };

  // ── TEAM CRUD ──
  const refreshTeams = () => {
    fetch(`${API}/admin/teams`, { headers: { Authorization: `Bearer ${token}` } })
      .then(res => res.ok ? res.json() : []).then(setAdminTeams);
  };

  useEffect(() => { refreshTeams(); }, [token]);

  const handleApprove = async (teamId: number) => {
    try {
      const res = await fetch(`${API}/admin/teams/${teamId}/approve`, { method: 'PUT', headers: authHeaders });
      if (!res.ok) throw new Error('Failed');
      showToast('Team approved'); onUpdate(); refreshTeams();
    } catch { showToast('Failed to approve team', 'error'); }
  };

  const handleReject = async (teamId: number) => {
    try {
      const res = await fetch(`${API}/admin/teams/${teamId}/reject`, { method: 'PUT', headers: authHeaders });
      if (!res.ok) throw new Error('Failed');
      showToast('Team rejected'); onUpdate(); refreshTeams();
    } catch { showToast('Failed to reject team', 'error'); }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingTeam) return;
    try {
      const res = await fetch(editingTeam?.id ? `${API}/admin/teams/${editingTeam.id}` : `${API}/admin/teams`, {
        method: editingTeam?.id ? 'PUT' : 'POST', headers: authHeaders,
        body: JSON.stringify({ name: editingTeam.name, type: editingTeam.type || '7v7', division: editingTeam.division || 'Elite', city: editingTeam.city || '', provinceState: editingTeam.provinceState || editingTeam.province_state || '', bio: editingTeam.bio || '' })
      });
      if (!res.ok) throw new Error('Failed');
      showToast(editingTeam.id ? 'Team updated' : 'Team created');
      setEditingTeam(null); onUpdate(); refreshTeams();
    } catch { showToast('Failed to save team', 'error'); }
  };

  // ── ONBOARDING ──
  const loadOnboarding = () => {
    fetch(`${API}/admin/onboarding-requests`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : []).then(setOnboardRequests).catch(() => {});
  };

  useEffect(() => { loadOnboarding(); }, [token]);

  const handleManagerCountChange = (count: number) => {
    const managers = [...provForm.managers];
    while (managers.length < count) managers.push({ firstName: '', lastName: '', email: '' });
    if (managers.length > count) managers.length = count;
    setProvForm({ ...provForm, managerCount: count, managers });
  };

  const submitProvisioning = async (e: React.FormEvent) => {
    e.preventDefault(); setSubmitting(true);
    try {
      const res = await fetch(`${API}/admin/teams/onboard`, { method: 'POST', headers: authHeaders, body: JSON.stringify(provForm) });
      if (res.ok) {
        setProvisionResult(await res.json()); setShowProvForm(false);
        setProvForm({ teamName: '', type: '7v7', division: 'Elite', city: '', provinceState: '', bio: '', coachFirstName: '', coachLastName: '', coachEmail: '', coachPhone: '', managerCount: 0, managers: [] });
        loadOnboarding(); refreshTeams();
      } else { const err = await res.json(); showToast(err.message || 'Failed', 'error'); }
    } catch { showToast('Network error', 'error'); }
    setSubmitting(false);
  };

  const rejectOnboarding = async (id: number) => {
    const notes = prompt('Rejection reason (optional):') || '';
    const res = await fetch(`${API}/admin/onboarding-requests/${id}/reject`, { method: 'PUT', headers: authHeaders, body: JSON.stringify({ notes }) });
    if (res.ok) { showToast('Request rejected'); loadOnboarding(); }
  };

  const prefillFromRequest = (req: any) => {
    let managers: any[] = [];
    try { if (req.managerDetails) managers = JSON.parse(req.managerDetails); } catch {}
    const count = Math.min(req.requestedManagerCount || 0, 5);
    while (managers.length < count) managers.push({ firstName: '', lastName: '', email: '' });
    if (managers.length > count) managers.length = count;
    setProvForm({ teamName: req.teamName || '', type: req.type || '7v7', division: req.division || 'Elite', city: req.city || '', provinceState: req.provinceState || '', bio: '', coachFirstName: req.coachFirstName || '', coachLastName: req.coachLastName || '', coachEmail: req.coachEmail || '', coachPhone: req.coachPhone || '', managerCount: count, managers });
    setShowProvForm(true);
  };

  const copyCredentials = () => {
    if (!provisionResult) return;
    let text = `Team: ${provisionResult.teamName}\nInvite Code: ${provisionResult.inviteCode}\n\nCOACH LOGIN\nEmail: ${provisionResult.coachEmail}\nTemp Password: ${provisionResult.coachTempPassword}\n\n`;
    if (provisionResult.managerCredentials?.length > 0) {
      text += 'TEAM MANAGER LOGINS\n';
      provisionResult.managerCredentials.forEach((m: any, i: number) => { text += `Manager ${i+1}:\nEmail: ${m.email}\nTemp Password: ${m.tempPassword}\n\n`; });
    }
    text += 'Please log in using these temporary credentials.';
    navigator.clipboard.writeText(text); showToast('Credentials copied to clipboard');
  };

  // ── COACH APPLICATIONS ──
  const loadApplications = () => {
    fetch(`${API}/admin/coach-applications`, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.ok ? r.json() : []).then(setApplications).catch(() => {});
  };

  useEffect(() => { loadApplications(); }, [token]);

  const approveApplication = async (id: number) => {
    try {
      const res = await fetch(`${API}/admin/coach-applications/${id}/approve`, { method: 'PUT', headers: authHeaders });
      if (!res.ok) throw new Error('Failed');
      showToast('Application approved — Coach role assigned'); loadApplications();
    } catch { showToast('Failed to approve', 'error'); }
  };

  const rejectApplication = async (id: number) => {
    try {
      const res = await fetch(`${API}/admin/coach-applications/${id}/reject`, { method: 'PUT', headers: authHeaders, body: JSON.stringify({ notes: rejectNotes }) });
      if (!res.ok) throw new Error('Failed');
      showToast('Application rejected'); setRejectingId(null); setRejectNotes(''); loadApplications();
    } catch { showToast('Failed to reject', 'error'); }
  };

  const statusIcon = (status: string) => {
    switch (status?.toUpperCase()) {
      case 'APPROVED': return <CheckCircle className="w-3 h-3 text-green-500" />;
      case 'REJECTED': return <XCircle className="w-3 h-3 text-red-500" />;
      default: return <Clock className="w-3 h-3 text-yellow-500" />;
    }
  };

  const filteredOnboard = onboardFilter === 'ALL' ? onboardRequests : onboardRequests.filter(a => a.status === onboardFilter);
  const filteredApps = appFilter === 'ALL' ? applications : applications.filter(a => a.status === appFilter);

  const pendingOnboard = onboardRequests.filter(r => r.status === 'APPLIED').length;
  const pendingApps = applications.filter(a => a.status === 'APPLIED').length;

  return (
    <div className="space-y-6">
      {toast && (
        <div className={cn("fixed top-6 right-6 z-50 px-5 py-3 rounded-xl text-sm font-bold shadow-2xl", toast.type === 'success' ? 'bg-green-500 text-black' : 'bg-red-500 text-white')}>
          {toast.message}
        </div>
      )}

      {/* Section toggle */}
      <div className="flex items-center justify-between flex-wrap gap-3">
        <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">Teams</h3>
        <div className="flex gap-1 bg-zinc-800 p-1 rounded-xl">
          {[
            { key: 'teams' as Section, label: 'Manage', icon: Trophy },
            { key: 'onboarding' as Section, label: `Onboarding${pendingOnboard ? ` (${pendingOnboard})` : ''}`, icon: ClipboardCheck },
            { key: 'applications' as Section, label: `Coach Apps${pendingApps ? ` (${pendingApps})` : ''}`, icon: Shield },
          ].map(s => (
            <button key={s.key} onClick={() => setSection(s.key)} className={cn("flex items-center gap-1 px-3 py-1.5 text-[10px] font-bold uppercase rounded-lg transition-all", section === s.key ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white')}>
              <s.icon className="w-3 h-3" /> {s.label}
            </button>
          ))}
        </div>
      </div>

      {/* ═══════ TEAMS MANAGE ═══════ */}
      {section === 'teams' && (
        <div className="space-y-6">
          <div className="flex justify-end">
            <button onClick={() => setEditingTeam({ name: '', type: '7v7', division: 'Elite', city: '', provinceState: '', bio: '' })} className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs hover:bg-yellow-400 transition-all">
              <Plus className="w-4 h-4" /> Add Team
            </button>
          </div>

          {editingTeam && (
            <form onSubmit={handleSave} className="bg-zinc-800/50 p-6 rounded-3xl border border-zinc-700 space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <input placeholder="Team Name" className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.name || ''} onChange={e => setEditingTeam({...editingTeam, name: e.target.value})} required />
                <select className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.type || '7v7'} onChange={e => setEditingTeam({...editingTeam, type: e.target.value})}>
                  <option value="7v7">7v7</option><option value="Flag">Flag</option><option value="Tackle">Tackle</option>
                </select>
                <select className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.division || 'Elite'} onChange={e => setEditingTeam({...editingTeam, division: e.target.value})}>
                  <option value="Elite">Elite</option><option value="Competitive">Competitive</option><option value="Recreational">Recreational</option><option value="16U">16U</option><option value="14U">14U</option>
                </select>
                <input placeholder="City" className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.city || ''} onChange={e => setEditingTeam({...editingTeam, city: e.target.value})} />
                <input placeholder="Province / State" className="bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white" value={editingTeam.provinceState || editingTeam.province_state || ''} onChange={e => setEditingTeam({...editingTeam, provinceState: e.target.value})} />
              </div>
              <textarea placeholder="Team Bio" className="w-full bg-zinc-900 border border-zinc-700 rounded-xl p-3 text-sm text-white h-20" value={editingTeam.bio || ''} onChange={e => setEditingTeam({...editingTeam, bio: e.target.value})} />
              <div className="flex justify-end gap-3">
                <button type="button" onClick={() => setEditingTeam(null)} className="px-6 py-2 text-zinc-500 font-bold text-xs uppercase">Cancel</button>
                <button type="submit" className="px-6 py-2 bg-yellow-500 text-black font-bold rounded-full text-xs uppercase flex items-center gap-2"><Save className="w-4 h-4" /> Save</button>
              </div>
            </form>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {adminTeams.map((team: any) => (
              <div key={team.id} className="bg-zinc-900/50 p-4 rounded-2xl border border-zinc-800 group">
                <div className="flex justify-between items-start mb-2">
                  <div>
                    <p className="text-white font-bold">{team.name}</p>
                    <p className="text-[10px] text-zinc-500 uppercase font-bold">{team.type || '7V7'} • {team.division} • {team.city || 'No City'}</p>
                  </div>
                  <div className="flex items-center gap-1">
                    {statusIcon(team.status)}
                    <span className={cn("text-[9px] font-black uppercase", team.status === 'APPROVED' ? 'text-green-500' : team.status === 'REJECTED' ? 'text-red-500' : 'text-yellow-500')}>{team.status || 'PENDING'}</span>
                  </div>
                </div>
                {(team.invite_code || team.inviteCode) && <p className="text-[10px] text-zinc-600 font-mono mb-1">Code: {team.inviteCode || team.invite_code}</p>}
                {(team.coachName || team.coach_name) && <p className="text-[10px] text-zinc-500 mb-1">Coach: {team.coachName || team.coach_name}</p>}
                {(!team.status || team.status === 'PENDING') && (
                  <div className="flex gap-2 mt-2">
                    <button onClick={() => handleApprove(team.id)} className="flex-1 py-1.5 bg-green-500/10 text-green-500 text-[10px] font-bold uppercase rounded-lg hover:bg-green-500/20">Approve</button>
                    <button onClick={() => handleReject(team.id)} className="flex-1 py-1.5 bg-red-500/10 text-red-500 text-[10px] font-bold uppercase rounded-lg hover:bg-red-500/20">Reject</button>
                  </div>
                )}
                <button onClick={() => setEditingTeam(team)} className="mt-2 p-2 text-zinc-500 hover:text-yellow-500 w-full flex items-center justify-center gap-1 text-[10px] uppercase font-bold"><Edit2 className="w-3 h-3" /> Edit</button>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* ═══════ ONBOARDING ═══════ */}
      {section === 'onboarding' && (
        <div className="space-y-6">
          <div className="flex items-center justify-between flex-wrap gap-3">
            <div className="flex gap-1 bg-zinc-900 border border-zinc-800 rounded-full p-1">
              {['ALL', 'APPLIED', 'APPROVED', 'REJECTED'].map(f => (
                <button key={f} onClick={() => setOnboardFilter(f)} className={cn("px-3 py-1 text-[9px] font-bold uppercase rounded-full transition-all", onboardFilter === f ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white')}>{f}</button>
              ))}
            </div>
            <button onClick={() => { setShowProvForm(!showProvForm); setProvisionResult(null); }} className="flex items-center gap-1.5 px-4 py-2 bg-yellow-500 text-black text-[10px] font-bold uppercase rounded-full hover:bg-yellow-400">
              {showProvForm ? <X className="w-3 h-3" /> : <Plus className="w-3 h-3" />}
              {showProvForm ? 'Cancel' : 'Provision New Team'}
            </button>
          </div>

          {/* Provision Success */}
          {provisionResult && (
            <div className="bg-green-500/10 border border-green-500/20 rounded-2xl p-8 space-y-6">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="p-3 bg-green-500/20 rounded-xl"><Check className="w-6 h-6 text-green-400"/></div>
                  <div>
                    <h4 className="text-xl font-black text-green-400 uppercase italic">Team Provisioned</h4>
                    <p className="text-sm text-green-400/80">Team <strong className="text-white">{provisionResult.teamName}</strong> is now live.</p>
                  </div>
                </div>
                <button onClick={() => setProvisionResult(null)} className="px-3 py-1 bg-zinc-800 rounded-full text-xs text-white">Dismiss</button>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                  <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">Coach Credentials</p>
                  <p className="text-zinc-300">Email: <span className="text-white">{provisionResult.coachEmail}</span></p>
                  <p className="text-zinc-300">Temp PW: <span className="text-yellow-500">{provisionResult.coachTempPassword}</span></p>
                </div>
                <div className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                  <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">Team Details</p>
                  <p className="text-zinc-300">Invite Code: <span className="text-yellow-500">{provisionResult.inviteCode}</span></p>
                </div>
                {provisionResult.managerCredentials?.map((m: any, i: number) => (
                  <div key={i} className="bg-black/20 p-4 rounded-xl border border-green-500/10 space-y-1 font-mono text-sm">
                    <p className="text-[10px] uppercase font-bold text-zinc-500 mb-2">Manager {i+1}</p>
                    <p className="text-zinc-300">Email: <span className="text-white">{m.email}</span></p>
                    <p className="text-zinc-300">Temp PW: <span className="text-yellow-500">{m.tempPassword}</span></p>
                  </div>
                ))}
              </div>
              <button onClick={copyCredentials} className="flex items-center gap-2 px-4 py-3 bg-yellow-500 text-black text-xs font-bold uppercase rounded-xl hover:bg-yellow-400 w-full justify-center"><Copy className="w-4 h-4" /> Copy All Credentials</button>
            </div>
          )}

          {/* Provision Form */}
          {showProvForm && !provisionResult && (
            <form onSubmit={submitProvisioning} className="bg-zinc-800/80 border border-zinc-700 rounded-2xl p-6 space-y-6">
              <div>
                <h4 className="text-xs font-black text-zinc-400 uppercase tracking-widest mb-4 flex items-center gap-2"><Trophy className="w-3.5 h-3.5" /> Team Details</h4>
                <div className="grid grid-cols-2 gap-4">
                  <input required placeholder="Team Name" className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.teamName} onChange={e => setProvForm({...provForm, teamName: e.target.value})} />
                  <select className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.type} onChange={e => setProvForm({...provForm, type: e.target.value})}><option value="7v7">7v7</option><option value="Flag">Flag</option><option value="Tackle">Tackle</option></select>
                  <input placeholder="City" className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.city} onChange={e => setProvForm({...provForm, city: e.target.value})} />
                  <input placeholder="Province/State" className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.provinceState} onChange={e => setProvForm({...provForm, provinceState: e.target.value})} />
                  <select className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.division} onChange={e => setProvForm({...provForm, division: e.target.value})}><option value="Elite">Elite</option><option value="Competitive">Competitive</option><option value="Recreational">Recreational</option></select>
                </div>
              </div>
              <div className="border-t border-zinc-700/50 pt-6">
                <h4 className="text-xs font-black text-zinc-400 uppercase tracking-widest mb-4 flex items-center gap-2"><Shield className="w-3.5 h-3.5" /> Head Coach</h4>
                <div className="grid grid-cols-2 gap-4">
                  <input required placeholder="First Name" className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.coachFirstName} onChange={e => setProvForm({...provForm, coachFirstName: e.target.value})} />
                  <input required placeholder="Last Name" className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.coachLastName} onChange={e => setProvForm({...provForm, coachLastName: e.target.value})} />
                  <input required type="email" placeholder="Email" className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.coachEmail} onChange={e => setProvForm({...provForm, coachEmail: e.target.value})} />
                  <input placeholder="Phone" className="bg-zinc-900 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white" value={provForm.coachPhone} onChange={e => setProvForm({...provForm, coachPhone: e.target.value})} />
                </div>
              </div>
              <div className="border-t border-zinc-700/50 pt-6">
                <div className="flex items-center justify-between mb-4">
                  <h4 className="text-xs font-black text-zinc-400 uppercase tracking-widest flex items-center gap-2"><Shield className="w-3.5 h-3.5" /> Team Managers</h4>
                  <select className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-xs text-white" value={provForm.managerCount} onChange={e => handleManagerCountChange(parseInt(e.target.value))}>
                    <option value={0}>0 Managers</option>
                    {[1,2,3,4,5].map(n => <option key={n} value={n}>{n} Manager{n>1?'s':''}</option>)}
                  </select>
                </div>
                <div className="space-y-3">
                  {provForm.managers.map((m, i) => (
                    <div key={i} className="flex gap-2">
                      <span className="bg-zinc-900 border border-zinc-700 rounded-xl px-3 py-2.5 text-xs text-zinc-500 font-black flex items-center border-dashed">M{i+1}</span>
                      <input required placeholder="First" className="flex-1 bg-zinc-900 border border-zinc-700 rounded-xl px-3 py-2 text-sm text-white" value={m.firstName} onChange={e => { const nm = [...provForm.managers]; nm[i].firstName = e.target.value; setProvForm({...provForm, managers: nm}) }} />
                      <input required placeholder="Last" className="flex-1 bg-zinc-900 border border-zinc-700 rounded-xl px-3 py-2 text-sm text-white" value={m.lastName} onChange={e => { const nm = [...provForm.managers]; nm[i].lastName = e.target.value; setProvForm({...provForm, managers: nm}) }} />
                      <input required type="email" placeholder="Email" className="flex-[1.5] bg-zinc-900 border border-zinc-700 rounded-xl px-3 py-2 text-sm text-white" value={m.email} onChange={e => { const nm = [...provForm.managers]; nm[i].email = e.target.value; setProvForm({...provForm, managers: nm}) }} />
                    </div>
                  ))}
                </div>
              </div>
              <button disabled={submitting} type="submit" className="w-full bg-yellow-500 text-black font-black uppercase tracking-widest py-4 rounded-xl hover:bg-yellow-400 disabled:opacity-50">{submitting ? 'Provisioning...' : 'Provision Team & Generate Credentials'}</button>
            </form>
          )}

          {/* Onboarding Request Cards */}
          {!showProvForm && !provisionResult && (filteredOnboard.length === 0 ? (
            <div className="text-center py-12"><ClipboardCheck className="w-12 h-12 text-zinc-700 mx-auto mb-3" /><p className="text-zinc-500 text-sm">No onboarding requests{onboardFilter !== 'ALL' ? ` with status "${onboardFilter}"` : ''}.</p></div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
              {filteredOnboard.map((req: any) => (
                <div key={req.id} className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-6">
                  <div className="flex justify-between items-start mb-4">
                    <div>
                      <h4 className="text-lg font-black text-white italic uppercase tracking-tighter">{req.teamName}</h4>
                      <div className="flex gap-2 text-xs mt-1">
                        <span className="text-yellow-500">{req.type}</span>
                        <span className="text-zinc-500">•</span>
                        <span className="text-zinc-400">{req.division}</span>
                        {req.city && <><span className="text-zinc-500">•</span><span className="text-zinc-400">{req.city}{req.provinceState ? `, ${req.provinceState}` : ''}</span></>}
                      </div>
                    </div>
                    <span className={cn("px-2 py-0.5 text-[9px] font-black uppercase rounded-full border", req.status === 'APPROVED' ? 'bg-green-500/10 text-green-400 border-green-500/20' : req.status === 'REJECTED' ? 'bg-red-500/10 text-red-400 border-red-500/20' : 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20')}>{req.status}</span>
                  </div>
                  <div className="bg-zinc-900/50 p-4 rounded-xl border border-zinc-800/50 text-xs">
                    <p className="text-zinc-400"><span className="text-zinc-600 block text-[9px] uppercase">Coach</span>{req.coachFirstName} {req.coachLastName} — {req.coachEmail}</p>
                    {req.requestedManagerCount > 0 && <p className="text-zinc-400 mt-2 pt-2 border-t border-zinc-800"><span className="text-zinc-600 block text-[9px] uppercase">Managers</span>{req.requestedManagerCount} / 5 slots</p>}
                  </div>
                  {req.status === 'APPLIED' && (
                    <div className="flex gap-2 pt-4 mt-4 border-t border-zinc-800/50">
                      <button onClick={() => prefillFromRequest(req)} className="flex-1 flex justify-center items-center gap-1.5 px-4 py-2.5 bg-yellow-500 text-black text-xs font-black uppercase rounded-xl hover:bg-yellow-400"><Check className="w-4 h-4" /> Provision</button>
                      <button onClick={() => rejectOnboarding(req.id)} className="flex justify-center items-center gap-1.5 px-4 py-2.5 bg-red-500/10 text-red-400 text-xs font-black uppercase rounded-xl border border-red-500/20 hover:bg-red-500/20"><X className="w-4 h-4" /> Reject</button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          ))}
        </div>
      )}

      {/* ═══════ COACH APPLICATIONS ═══════ */}
      {section === 'applications' && (
        <div className="space-y-6">
          <div className="flex gap-1 bg-zinc-900 border border-zinc-800 rounded-full p-1 w-fit">
            {['ALL', 'APPLIED', 'APPROVED', 'REJECTED'].map(f => (
              <button key={f} onClick={() => setAppFilter(f)} className={cn("px-3 py-1 text-[9px] font-bold uppercase rounded-full transition-all", appFilter === f ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white')}>{f}</button>
            ))}
          </div>

          {filteredApps.length === 0 ? (
            <div className="text-center py-12"><Shield className="w-12 h-12 text-zinc-700 mx-auto mb-3" /><p className="text-zinc-500 text-sm">No coach applications{appFilter !== 'ALL' ? ` with status "${appFilter}"` : ''}.</p></div>
          ) : (
            <div className="space-y-3">
              {filteredApps.map((app: any) => (
                <div key={app.id} className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-5">
                  <div className="flex items-center justify-between">
                    <div>
                      <p className="text-white font-bold">{app.firstName} {app.lastName}</p>
                      <p className="text-[10px] text-zinc-500">{app.email} • {app.phone || 'No phone'}</p>
                      {app.teamName && <p className="text-[10px] text-yellow-500 mt-0.5">Team: {app.teamName}</p>}
                      {app.experience && <p className="text-[10px] text-zinc-600 mt-1">{app.experience}</p>}
                    </div>
                    <div className="flex items-center gap-2">
                      <span className={cn("px-2 py-0.5 text-[9px] font-black uppercase rounded-full border", app.status === 'APPROVED' ? 'bg-green-500/10 text-green-400 border-green-500/20' : app.status === 'REJECTED' ? 'bg-red-500/10 text-red-400 border-red-500/20' : 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20')}>{app.status}</span>
                    </div>
                  </div>
                  {app.status === 'APPLIED' && (
                    <div className="flex gap-2 mt-4 pt-3 border-t border-zinc-800">
                      <button onClick={() => approveApplication(app.id)} className="flex items-center gap-1 px-4 py-2 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded-lg hover:bg-green-500/20"><CheckCircle className="w-3 h-3" /> Approve</button>
                      {rejectingId === app.id ? (
                        <div className="flex-1 flex gap-2">
                          <input placeholder="Rejection notes..." value={rejectNotes} onChange={e => setRejectNotes(e.target.value)} className="flex-1 bg-zinc-900 border border-zinc-700 rounded-lg px-3 py-1.5 text-xs text-white" />
                          <button onClick={() => rejectApplication(app.id)} className="px-3 py-1.5 bg-red-500 text-white text-[10px] font-bold uppercase rounded-lg">Confirm</button>
                          <button onClick={() => { setRejectingId(null); setRejectNotes(''); }} className="px-3 py-1.5 text-zinc-500 text-[10px] font-bold uppercase">Cancel</button>
                        </div>
                      ) : (
                        <button onClick={() => setRejectingId(app.id)} className="flex items-center gap-1 px-4 py-2 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-lg hover:bg-red-500/20"><XCircle className="w-3 h-3" /> Reject</button>
                      )}
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default TeamManagement;
