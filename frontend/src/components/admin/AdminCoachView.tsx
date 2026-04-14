import React, { useState, useEffect, useCallback } from 'react';
import {
  LayoutDashboard, Users, Ticket, UserPlus, CalendarCheck, Settings,
  Copy, RefreshCw, Lock, Unlock, Check, X, Shield, Edit3, Save,
  MapPin, Trophy, AlertTriangle, ChevronRight, Hash, Clock, Search, Heart, Camera,
  UserCog, ChevronDown, ArrowRightLeft, type LucideIcon
} from 'lucide-react';
import { api } from '../../lib/apiService';
import { formatStaffRole } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';

type Tab = 'overview' | 'profile' | 'invite' | 'roster' | 'requests' | 'events' | 'freeagents' | 'staff' | 'settings';

const TABS: { key: Tab; label: string; icon: LucideIcon }[] = [
  { key: 'overview', label: 'Overview', icon: LayoutDashboard },
  { key: 'profile', label: 'Team Profile', icon: Edit3 },
  { key: 'invite', label: 'Invite Code', icon: Ticket },
  { key: 'roster', label: 'Roster', icon: Users },
  { key: 'requests', label: 'Join Requests', icon: UserPlus },
  { key: 'freeagents', label: 'Free Agents', icon: Search },
  { key: 'events', label: 'Events', icon: CalendarCheck },
  { key: 'staff', label: 'Staff', icon: UserCog },
  { key: 'settings', label: 'Settings', icon: Settings },
];

import type { Player, TeamStaffMember, TeamJoinRequest, EventRegistration, TournamentEvent, FreeAgent } from '../../types';
import { useAuth } from '../../lib/AuthContext';

// Extracted tab components
import { InfoRow, ProfileField } from './coach-view/CoachViewComponents';
import FreeAgentSearch from './coach-view/FreeAgentSearch';
import { CoachOverviewTab } from './coach-view/CoachOverviewTab';
import { CoachStaffTab } from './coach-view/CoachStaffTab';
import { CoachJoinRequestsTab } from './coach-view/CoachJoinRequestsTab';

export default function AdminCoachView({ onUpdate, players }: { onUpdate: () => void, players?: Player[] }) {
  const { t } = useLanguage();
  const { user } = useAuth();
  const [tab, setTab] = useState<Tab>('overview');
  const [team, setTeam] = useState<any>(null);
  const [loading, setLoading] = useState(true);
  const [pendingJoins, setPendingJoins] = useState<any[]>([]);
  const [events, setEvents] = useState<any[]>([]);
  const [myRegistrations, setMyRegistrations] = useState<any[]>([]);
  const [copied, setCopied] = useState(false);
  const [regStatus, setRegStatus] = useState<Record<number, 'idle' | 'success' | 'error'>>({});
  const [regError, setRegError] = useState<Record<number, string>>({});

  // Multi-team + staff state
  const [myTeams, setMyTeams] = useState<any[]>([]);
  const [showTeamSwitcher, setShowTeamSwitcher] = useState(false);
  const [staffList, setStaffList] = useState<any[]>([]);
  const [staffLoading, setStaffLoading] = useState(false);

  // Team profile edit state
  const [editing, setEditing] = useState(false);
  const [profileForm, setProfileForm] = useState({ name: '', bio: '', city: '', provinceState: '', division: '' });
  const [saveMsg, setSaveMsg] = useState('');

  const loadTeam = useCallback(async () => {
    try {
      const t = await api.coach.getMyTeam();
      setTeam(t);
      setProfileForm({
        name: t.name || '',
        bio: t.bio || '',
        city: t.city || '',
        provinceState: t.provinceState || '',
        division: t.division || 'Elite',
      });
    } catch (err) { console.warn('Failed to load team:', (err as Error).message); setTeam(null); }
    setLoading(false);
  }, []);

  const loadPendingJoins = useCallback(async () => {
    try {
      const data = await api.coach.getTeamRequests();
      setPendingJoins(data);
    } catch (err) { console.warn('Failed to load pending joins:', (err as Error).message); }
  }, []);

  const loadEvents = useCallback(async () => {
    try {
      const [evData, regData] = await Promise.all([
        api.events.getPublished().catch((err) => { console.warn('Failed to load published events:', err.message); return []; }),
        api.events.getMyRegistrations().catch((err) => { console.warn('Failed to load registrations:', err.message); return []; }),
      ]);
      setEvents(evData);
      setMyRegistrations(regData);
    } catch (err) { console.warn('Failed to load events:', (err as Error).message); }
  }, []);

  const loadMyTeams = useCallback(async () => {
    try {
      const data = await api.coach.getMyTeams();
      setMyTeams(data);
    } catch (err) { console.warn('Failed to load teams:', (err as Error).message); }
  }, []);

  const loadStaff = useCallback(async () => {
    setStaffLoading(true);
    try {
      const data = await api.coach.getStaff();
      setStaffList(data);
    } catch (err) { console.warn('Failed to load staff:', (err as Error).message); }
    setStaffLoading(false);
  }, []);

  useEffect(() => {
    loadTeam();
    loadPendingJoins();
    loadEvents();
    loadMyTeams();
  }, [loadTeam, loadPendingJoins, loadEvents, loadMyTeams]);

  useEffect(() => {
    if ((tab === 'staff' || tab === 'overview') && team) loadStaff();
  }, [tab, team, loadStaff]);

  // Staff management actions
  const changeStaffRole = async (staffId: number, newRole: string) => {
    try {
      await api.coach.updateStaffRole(staffId, { role: newRole });
      loadStaff();
    } catch (err) { console.warn('Failed to change staff role:', (err as Error).message); }
  };

  const removeStaffMember = async (staffId: number) => {
    if (!confirm('Remove this staff member?')) return;
    try {
      await api.coach.removeStaff(staffId);
      loadStaff();
    } catch (err) { console.warn('Failed to remove staff member:', (err as Error).message); }
  };

  const transferLeadership = async (staffId: number) => {
    if (!confirm('Transfer Head Coach role? You will become a Coach.')) return;
    try {
      await api.coach.promoteHeadCoach(staffId);
      loadStaff();
      loadTeam();
    } catch (err) { console.warn('Failed to transfer leadership:', (err as Error).message); }
  };

  // --- Actions ---
  const copyCode = () => {
    const code = team?.teamTag;
    if (code) {
      navigator.clipboard.writeText(code);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  };

  const toggleRosterLock = async () => {
    const isCurrentlyLocked = team?.rosterLocked;
    await (isCurrentlyLocked ? api.coach.unlockRoster() : api.coach.lockRoster());
    setTeam({ ...team, rosterLocked: !team.rosterLocked });
    onUpdate();
  };

  const approveJoin = async (id: number) => {
    await api.coach.approveTeamRequest(id);
    setPendingJoins(prev => prev.filter(r => r.id !== id));
    loadTeam();
    onUpdate();
  };

  const rejectJoin = async (id: number) => {
    await api.coach.rejectTeamRequest(id);
    setPendingJoins(prev => prev.filter(r => r.id !== id));
  };

  const releasePlayer = async (playerId: number) => {
    if (!confirm('Remove this player from the roster?')) return;
    await api.coach.removePlayer(playerId);
    loadTeam();
    onUpdate();
  };

  const handleLogoChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      setSaveMsg('Error: Image must be less than 5MB');
      return;
    }
    const formData = new FormData();
    formData.append('file', file);
    try {
      const { url } = await api.uploads.image(formData);
      setProfileForm(prev => ({ ...prev, logoUrl: url }));
      setSaveMsg('Logo uploaded — click Save to apply.');
    } catch {
      setSaveMsg('Error: Failed to upload logo');
    }
  };

  const saveProfile = async () => {
    setSaveMsg('');
    try {
      await api.coach.updateTeam({
        name: profileForm.name,
        bio: profileForm.bio,
        city: profileForm.city,
        provinceState: profileForm.provinceState,
        division: profileForm.division,
        ...(profileForm.logoUrl ? { logoUrl: profileForm.logoUrl } : {}),
      });
      setSaveMsg('Profile updated successfully!');
      setEditing(false);
      loadTeam();
      onUpdate();
    } catch {
      setSaveMsg('Error: Failed to save profile');
    }
  };

  // --- Helpers ---
  const teamTag = team?.teamTag || '';
  const rosterCount = team?.roster?.length || 0;
  const isLocked = team?.rosterLocked || false;
  const teamStatus = team?.status || 'PENDING';

  // No team yet
  if (loading) {
    return (
      <div className="flex justify-center py-16">
        <div className="w-8 h-8 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  if (!team) {
    return (
      <div className="max-w-xl mx-auto py-16 text-center space-y-6">
        <Shield className="w-16 h-16 text-zinc-700 mx-auto" />
        <h2 className="text-2xl font-black text-white uppercase italic tracking-tighter">Join a Team</h2>
        <p className="text-zinc-400">
          Use an invite code shared by the Head Coach to join a team. Visit the <a href="/invite" className="text-yellow-500 hover:text-yellow-400 underline">invite page</a> to redeem your code.
        </p>

        <p className="text-[11px] text-zinc-600">
          Don't have an invite code? Contact your platform administrator to provision a new team.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <div className="flex items-center gap-3">
            <h2 className="text-3xl font-black text-white tracking-tighter italic uppercase">{team.name}</h2>
            {/* Team switcher */}
            {myTeams.length > 1 && (
              <div className="relative">
                <button
                  onClick={() => setShowTeamSwitcher(!showTeamSwitcher)}
                  className="flex items-center gap-1 px-2 py-1 bg-zinc-800 hover:bg-zinc-700 rounded-lg transition-colors"
                >
                  <ArrowRightLeft className="w-3 h-3 text-yellow-500" />
                  <ChevronDown className="w-3 h-3 text-zinc-400" />
                </button>
                {showTeamSwitcher && (
                  <div className="absolute top-full left-0 mt-1 bg-zinc-800 border border-zinc-700 rounded-xl shadow-xl z-50 min-w-[200px]">
                    <p className="px-3 py-2 text-[9px] text-zinc-500 uppercase font-bold border-b border-zinc-700">Switch Team</p>
                    {myTeams.map(t => (
                      <button
                        key={t.teamId}
                        onClick={() => {
                          // To switch teams, we'd need to set active team context.
                          // For now, reload the page with a different team context.
                          setShowTeamSwitcher(false);
                        }}
                        className={`w-full px-3 py-2 text-left text-sm hover:bg-zinc-700 transition-colors flex items-center justify-between ${
                          t.teamId === team.id ? 'text-yellow-500 font-bold' : 'text-white'
                        }`}
                      >
                        <span>{t.teamName}</span>
                        <span className="text-[9px] text-zinc-500 uppercase">{formatStaffRole(t.role)}</span>
                      </button>
                    ))}
                  </div>
                )}
              </div>
            )}
          </div>
          <div className="flex items-center gap-3 mt-2">
            {teamTag && (
              <button
                onClick={() => { navigator.clipboard.writeText(teamTag); setCopied(true); setTimeout(() => setCopied(false), 2000); }}
                title="Click to copy Team Tag"
                className="group flex items-center gap-1.5 bg-zinc-800 hover:bg-zinc-700 text-zinc-300 px-3 py-1 rounded-lg transition-colors cursor-pointer"
              >
                <Hash className="w-3 h-3 text-blue-400" />
                <span className="text-[10px] font-mono font-bold uppercase tracking-wider">{teamTag}</span>
              </button>
            )}
            <span className={`px-2 py-0.5 rounded-full text-[9px] font-black uppercase tracking-widest ${
              teamStatus === 'APPROVED' ? 'bg-green-500/10 text-green-400 border border-green-500/20'
              : 'bg-orange-500/10 text-orange-400 border border-orange-500/20'
            }`}>
              {teamStatus}
            </span>
          </div>
        </div>
        <Shield className="w-8 h-8 text-yellow-500/30" />
      </div>

      {/* Tab bar */}
      <div className="flex gap-1 bg-zinc-900 p-1 rounded-2xl border border-zinc-800 overflow-x-auto">
        {TABS.map(t => (
          <button
            key={t.key}
            onClick={() => setTab(t.key)}
            className={`flex items-center gap-1.5 px-3 py-2 rounded-xl text-[10px] font-black uppercase tracking-widest transition-all whitespace-nowrap ${
              tab === t.key ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white'
            }`}
          >
            <t.icon className="w-3.5 h-3.5" />
            {t.label}
            {t.key === 'requests' && pendingJoins.length > 0 && (
              <span className="ml-1 px-1.5 py-0.5 bg-blue-500 text-white text-[8px] rounded-full">{pendingJoins.length}</span>
            )}
          </button>
        ))}
      </div>

      {/* Content */}
      <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-8">

        {/* ═══════════ OVERVIEW ═══════════ */}
        {tab === 'overview' && (
          <CoachOverviewTab
            team={team}
            teamTag={teamTag}
            rosterCount={rosterCount}
            isLocked={isLocked}
            teamStatus={teamStatus}
            pendingJoins={pendingJoins}
            staffList={staffList}
            myRegistrations={myRegistrations}
            events={events}
            setTab={setTab}
          />
        )}

        {/* ═══════════ TEAM PROFILE ═══════════ */}
        {tab === 'profile' && (
          <div className="space-y-6">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Team Profile</h3>
              {!editing ? (
                <button onClick={() => setEditing(true)} className="flex items-center gap-1.5 px-3 py-1.5 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-full hover:bg-zinc-700 transition-all">
                  <Edit3 className="w-3 h-3" /> Edit
                </button>
              ) : (
                <div className="flex gap-2">
                  <button onClick={() => setEditing(false)} className="px-3 py-1.5 bg-zinc-800 text-zinc-400 text-[10px] font-bold uppercase rounded-full hover:bg-zinc-700">Cancel</button>
                  <button onClick={saveProfile} className="flex items-center gap-1 px-3 py-1.5 bg-yellow-500 text-black text-[10px] font-bold uppercase rounded-full hover:bg-yellow-400">
                    <Save className="w-3 h-3" /> Save
                  </button>
                </div>
              )}
            </div>

            {saveMsg && <p className={`text-sm ${saveMsg.includes('Error') ? 'text-red-400' : 'text-green-400'}`}>{saveMsg}</p>}

            {/* Logo Upload */}
            <div className="flex items-center gap-6 mb-6">
              <div className="relative group">
                <div className="w-24 h-24 rounded-2xl bg-zinc-800 border-2 border-dashed border-zinc-700 flex items-center justify-center overflow-hidden">
                  {profileForm.logoUrl ? (
                    <img src={profileForm.logoUrl} alt="Team Logo" className="w-full h-full object-cover" />
                  ) : (
                    <div className="flex flex-col items-center text-zinc-600">
                      <Shield className="w-8 h-8 text-yellow-500/40" />
                    </div>
                  )}
                </div>
                {editing && (
                  <>
                    <input
                      type="file"
                      accept="image/*"
                      onChange={handleLogoChange}
                      className="absolute inset-0 opacity-0 cursor-pointer z-10"
                    />
                    <div className="absolute inset-0 bg-black/50 rounded-2xl flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none">
                      <Camera className="w-6 h-6 text-white" />
                    </div>
                  </>
                )}
              </div>
              <div>
                <p className="text-sm font-bold text-white uppercase tracking-widest">Team Logo</p>
                {editing ? (
                  <p className="text-xs text-zinc-500 mt-1">Click image to upload (max 5MB)</p>
                ) : (
                  <p className="text-xs text-zinc-500 mt-1">Click Edit to change logo</p>
                )}
              </div>
            </div>

            <div className="space-y-4">
              <ProfileField label="Team Name" value={profileForm.name} editing={editing}
                onChange={v => setProfileForm({ ...profileForm, name: v })} />
              <ProfileField label="Division" value={profileForm.division} editing={editing}
                onChange={v => setProfileForm({ ...profileForm, division: v })} />
              <div className="grid grid-cols-2 gap-4">
                <ProfileField label="City" value={profileForm.city} editing={editing}
                  onChange={v => setProfileForm({ ...profileForm, city: v })} />
                <ProfileField label="Province/State" value={profileForm.provinceState} editing={editing}
                  onChange={v => setProfileForm({ ...profileForm, provinceState: v })} />
              </div>
              <ProfileField label="Description" value={profileForm.bio} editing={editing} multiline
                onChange={v => setProfileForm({ ...profileForm, bio: v })} />
            </div>

            <div className="space-y-3 border-t border-zinc-800 pt-4">
              <InfoRow label="Team Tag" value={teamTag} mono />
              <InfoRow label="Type" value={team.type || 'N/A'} />
              <InfoRow label="Status" value={teamStatus} />
            </div>
          </div>
        )}

        {/* ═══════════ INVITE CODE ═══════════ */}
        {tab === 'invite' && (
          <div className="space-y-6">
            <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Invite Codes</h3>
            <p className="text-sm text-zinc-400">Invite codes are now managed per division. Go to the Divisions tab to view and share division-specific player and coach invite codes.</p>

            <div className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-8 text-center space-y-4">
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Division Invite Codes</p>
              <p className="text-sm text-zinc-400">Each division has its own player and coach invite codes. Manage them in the <strong className="text-white">Divisions</strong> tab.</p>
              <button
                onClick={() => setTab('divisions')}
                className="flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold uppercase bg-zinc-700 text-white hover:bg-zinc-600 transition-all mx-auto"
              >
                Go to Divisions
              </button>
            </div>

            <div className="bg-zinc-800/30 border border-zinc-800 rounded-xl p-4 space-y-2">
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">How It Works</p>
              <div className="space-y-1.5 text-sm text-zinc-400">
                <p>1. Go to the Divisions tab and copy a division invite code</p>
                <p>2. Share the code with players</p>
                <p>3. Players enter the code on their dashboard to join</p>
                <p>4. A join request appears in your <strong className="text-white">Join Requests</strong> tab</p>
              </div>
            </div>

            {isLocked && (
              <div className="flex items-center gap-2 bg-red-500/5 border border-red-500/20 px-4 py-3 rounded-xl">
                <AlertTriangle className="w-4 h-4 text-red-400 shrink-0" />
                <p className="text-sm text-red-400">Your roster is locked. No new players can join until you unlock it.</p>
              </div>
            )}
          </div>
        )}

        {/* ═══════════ ROSTER ═══════════ */}
        {tab === 'roster' && (
          <div className="space-y-6">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">
                Roster <span className="text-zinc-500 text-sm ml-2">({rosterCount})</span>
              </h3>
              <button
                onClick={toggleRosterLock}
                className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold uppercase transition-all ${
                  isLocked
                    ? 'bg-green-500/10 text-green-400 border border-green-500/20 hover:bg-green-500/20'
                    : 'bg-red-500/10 text-red-400 border border-red-500/20 hover:bg-red-500/20'
                }`}
              >
                {isLocked ? <><Unlock className="w-3.5 h-3.5" /> Unlock Roster</> : <><Lock className="w-3.5 h-3.5" /> Lock Roster</>}
              </button>
            </div>

            {isLocked && (
              <div className="flex items-center gap-2 bg-red-500/5 border border-red-500/20 px-4 py-3 rounded-xl">
                <Lock className="w-4 h-4 text-red-400 shrink-0" />
                <p className="text-sm text-red-400">Roster is locked. No new joins or modifications allowed. Unlock to make changes.</p>
              </div>
            )}

            {rosterCount === 0 ? (
              <div className="text-center py-12">
                <Users className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
                <p className="text-zinc-500 text-sm">No players on the roster yet.</p>
                <button onClick={() => setTab('invite')} className="mt-3 text-yellow-500 text-sm font-bold hover:underline">
                  Share your invite code →
                </button>
              </div>
            ) : (
              <div className="space-y-2">
                {(team.roster || []).map(( p: Player) => (
                  <div key={p.id} className="flex items-center justify-between bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl group">
                    <div className="flex items-center gap-3">
                      <div className="w-8 h-8 rounded-full bg-zinc-700 flex items-center justify-center text-[10px] font-bold text-zinc-400">
                        {p.number || '#'}
                      </div>
                      <div>
                        <p className="text-sm font-bold text-white">{p.name}</p>
                        <div className="flex items-center gap-2 text-[10px] text-zinc-500">
                          {p.playerTag && <span className="font-mono">{p.playerTag}</span>}
                          {p.position && <span>• {p.position}</span>}
                          {p.city && <span>• {p.city}</span>}
                          {(p.divisionName || p.division) && (
                            <span className="text-[9px] font-bold text-blue-400 bg-blue-500/10 border border-blue-500/20 px-1.5 py-0.5 rounded-full">
                              {p.divisionName || p.division}
                            </span>
                          )}
                        </div>
                      </div>
                    </div>
                    {!isLocked && (
                      <button
                        onClick={() => releasePlayer(p.id)}
                        className="opacity-0 group-hover:opacity-100 px-3 py-1 bg-red-500/10 text-red-400 text-[10px] font-bold uppercase rounded-full hover:bg-red-500/20 transition-all"
                      >
                        Remove
                      </button>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {/* ═══════════ JOIN REQUESTS ═══════════ */}
        {tab === 'requests' && (
          <CoachJoinRequestsTab
            pendingJoins={pendingJoins}
            isLocked={isLocked}
            onApprove={approveJoin}
            onReject={rejectJoin}
          />
        )}

        {/* ═══════════ FREE AGENTS ═══════════ */}
        {tab === 'freeagents' && (
          <FreeAgentSearch teamId={team.id} />
        )}

        {/* ═══════════ EVENTS ═══════════ */}
        {tab === 'events' && (
          <div className="space-y-6">
            <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Event Registration</h3>

            {/* My Registrations */}
            {myRegistrations.length > 0 && (
              <div className="space-y-3">
                <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Your Registrations</p>
                {myRegistrations.map((reg: EventRegistration) => (
                  <div key={reg.id} className="flex items-center justify-between bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl">
                    <div>
                      <p className="text-sm font-bold text-white">{reg.eventName || reg.eventName || 'Event'}</p>
                      <p className="text-[10px] text-zinc-500">{reg.divisionName || reg.divisionName || ''}</p>
                    </div>
                    <span className={`text-[9px] font-bold uppercase px-2 py-0.5 rounded-full ${
                      reg.status === 'APPROVED' ? 'bg-green-500/10 text-green-400'
                      : reg.status === 'REJECTED' ? 'bg-red-500/10 text-red-400'
                      : 'bg-orange-500/10 text-orange-400'
                    }`}>{reg.status}</span>
                  </div>
                ))}
              </div>
            )}

            {/* Available Events */}
            <div className="space-y-3">
              <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Available Events</p>
              {events.length === 0 ? (
                <p className="text-zinc-600 text-sm py-4 text-center">No events available right now.</p>
              ) : (
                events.map((ev: TournamentEvent) => (
                  <div key={ev.id} className="flex items-center justify-between bg-zinc-800/50 border border-zinc-800 px-4 py-3 rounded-xl">
                    <div>
                      <p className="text-sm font-bold text-white">{ev.name}</p>
                      <p className="text-[10px] text-zinc-500">{ev.eventType || ev.eventType || ''} • {ev.location || ''}</p>
                    </div>
                    <button
                      onClick={async () => {
                        try {
                          await api.events.registerTeam(ev.id, { teamId: team.id });
                          loadEvents();
                          setRegStatus(s => ({ ...s, [ev.id]: 'success' }));
                          setTimeout(() => setRegStatus(s => ({ ...s, [ev.id]: 'idle' })), 2000);
                        } catch (err: unknown) {
                          setRegStatus(s => ({ ...s, [ev.id]: 'error' }));
                          setRegError(s => ({ ...s, [ev.id]: err instanceof Error ? err.message : 'Failed' }));
                          setTimeout(() => setRegStatus(s => ({ ...s, [ev.id]: 'idle' })), 3000);
                        }
                      }}
                      className={`px-3 py-1.5 text-[10px] font-bold uppercase rounded-full transition-all border ${
                        regStatus[ev.id] === 'success' ? 'bg-green-500/10 text-green-500 border-green-500/20'
                        : regStatus[ev.id] === 'error' ? 'bg-red-500/10 text-red-400 border-red-500/20'
                        : 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20 hover:bg-yellow-500/20'
                      }`}
                    >
                      {regStatus[ev.id] === 'success' ? '\u2713 Registered'
                        : regStatus[ev.id] === 'error' ? (regError[ev.id] || 'Failed')
                        : 'Register'}
                    </button>
                  </div>
                ))
              )}
            </div>
          </div>
        )}

        {/* ═══════════ STAFF MANAGEMENT ═══════════ */}
        {tab === 'staff' && (
          <CoachStaffTab
            staffList={staffList}
            staffLoading={staffLoading}
            teamTag={teamTag}
            copied={copied}
            currentUserId={user?.id}
            onRefresh={loadStaff}
            onCopyTag={() => { navigator.clipboard.writeText(teamTag); setCopied(true); setTimeout(() => setCopied(false), 2000); }}
            onChangeRole={changeStaffRole}
            onRemove={removeStaffMember}
            onTransferLeadership={transferLeadership}
          />
        )}

        {/* ═══════════ SETTINGS ═══════════ */}
        {tab === 'settings' && (
          <div className="space-y-6">
            <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Team Settings</h3>

            <div className="space-y-4">
              {/* Roster Lock Control */}
              <div className="bg-zinc-800/50 border border-zinc-800 rounded-xl p-5 space-y-3">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="text-sm font-bold text-white">Roster Lock</p>
                    <p className="text-xs text-zinc-500 mt-0.5">
                      {isLocked
                        ? 'Roster is locked. No new players can join or be removed.'
                        : 'Roster is open. Players can join via invite code.'}
                    </p>
                  </div>
                  <button
                    onClick={toggleRosterLock}
                    className={`flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-bold uppercase transition-all ${
                      isLocked
                        ? 'bg-green-500/10 text-green-400 hover:bg-green-500/20'
                        : 'bg-red-500/10 text-red-400 hover:bg-red-500/20'
                    }`}
                  >
                    {isLocked ? <><Unlock className="w-3.5 h-3.5" /> Unlock</> : <><Lock className="w-3.5 h-3.5" /> Lock</>}
                  </button>
                </div>
              </div>

              {/* Team Info */}
              <div className="bg-zinc-800/50 border border-zinc-800 rounded-xl p-5 space-y-3">
                <p className="text-sm font-bold text-white">Team Identity</p>
                <div className="space-y-2 text-sm">
                  <div className="flex justify-between">
                    <span className="text-zinc-500">Team Tag</span>
                    <span className="font-mono text-white">{teamTag}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-zinc-500">Type</span>
                    <span className="text-white">{team.type || 'N/A'}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-zinc-500">Division</span>
                    <span className="text-white">{team.division || 'N/A'}</span>
                  </div>
                </div>
              </div>

            </div>
          </div>
        )}

      </div>
    </div>
  );
}
