import React, { useState, useEffect } from 'react';
import { Users, UserPlus, UserCog, Lock, Unlock, Check, Clock, ChevronRight, Copy, Calendar, CalendarCheck, AlertTriangle, Search, Edit3, Ticket, Bell, CreditCard, CheckCircle } from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
import { formatStaffRole } from '../../../lib/utils';

export default function OverviewTab({ team, pendingJoins, onNavigate }: { team: any, pendingJoins: any[], onNavigate: (tab: any) => void }) {
  if (!team) return null;

  const token = localStorage.getItem('dtached_token');
  const auth = { Authorization: `Bearer ${token}` };

  const rosterPlayers = team.roster || [];
  const rosterCount = rosterPlayers.length;
  const isLocked = team.rosterLocked || false;
  const teamStatus = team.status || 'PENDING';

  // Staff state
  const [staffList, setStaffList] = useState<any[]>([]);
  const [events, setEvents] = useState<any[]>([]);
  const [myRegistrations, setMyRegistrations] = useState<any[]>([]);
  const [paymentSummary, setPaymentSummary] = useState<any>(null);
  const [unreadNotifications, setUnreadNotifications] = useState(0);
  const [staffLoaded, setStaffLoaded] = useState(false);

  useEffect(() => {
    if (!token) return;
    // Load staff
    fetch(`${API}/my/team/staff`, { headers: auth }).then(r => r.ok ? r.json() : []).then(d => { setStaffList(d); setStaffLoaded(true); }).catch(() => setStaffLoaded(true));
    // Load events
    fetch(`${API}/events/published`, { headers: auth }).then(r => r.ok ? r.json() : []).then(setEvents).catch(() => {});
    fetch(`${API}/events/my-registrations`, { headers: auth }).then(r => r.ok ? r.json() : []).then(setMyRegistrations).catch(() => {});
    // Load payment summary
    fetch(`${API}/my/team/payment-summary`, { headers: auth }).then(r => r.ok ? r.json() : null).then(setPaymentSummary).catch(() => {});
    // Load unread notification count
    fetch(`${API}/notifications/unread-count`, { headers: auth }).then(r => r.ok ? r.json() : { count: 0 }).then(d => setUnreadNotifications(d.count ?? 0)).catch(() => {});
  }, [token]);

  const copyCode = (code: string) => { if (code) navigator.clipboard.writeText(code); };

  // Derived operational metrics
  const unverifiedCount = rosterPlayers.filter((p: any) => !(p.isVerified || p.is_verified)).length;
  const unconfirmedJerseys = rosterPlayers.filter((p: any) => !(p.jerseyConfirmed || p.jersey_confirmed)).length;
  const outstandingBalance = paymentSummary?.outstandingBalance ?? paymentSummary?.outstanding_balance ?? 0;

  return (
    <div className="space-y-8">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Team Overview</h3>

      {/* Stat Cards */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
        <StatCard label="Roster" value={rosterCount} icon={Users} color="text-blue-400" />
        <StatCard label="Pending" value={pendingJoins.length} icon={UserPlus} color="text-yellow-500" />
        <StatCard label="Staff" value={staffList.length} icon={UserCog} color="text-purple-400" />
        <StatCard
          label="Lock Status"
          value={isLocked ? 'Locked' : 'Open'}
          icon={isLocked ? Lock : Unlock}
          color={isLocked ? 'text-red-400' : 'text-green-400'}
        />
        <StatCard label="Events" value={myRegistrations.length} icon={CalendarCheck} color="text-cyan-400" />
        <StatCard
          label="Status"
          value={teamStatus}
          icon={teamStatus === 'APPROVED' ? Check : Clock}
          color={teamStatus === 'APPROVED' ? 'text-green-400' : 'text-orange-400'}
        />
      </div>

      {/* Quick Info */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        <InfoRow label="Team Tag" value={team.teamTag || ''} mono />
        <div className="flex items-center justify-between py-2 border-b border-zinc-800/50 last:border-0">
          <span className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Invite Code</span>
          <div className="flex items-center gap-2">
            <span className="text-sm font-bold font-mono text-yellow-500">{team.inviteCode || 'N/A'}</span>
            {team.inviteCode && (
              <button onClick={() => copyCode(team.inviteCode)} className="p-1 bg-zinc-800 rounded hover:bg-zinc-700 transition-colors" title="Copy">
                <Copy className="w-3 h-3 text-zinc-400" />
              </button>
            )}
          </div>
        </div>
        <InfoRow label="Division" value={team.division || 'N/A'} />
        <InfoRow label="Location" value={[team.city, team.provinceState || team.province_state].filter(Boolean).join(', ') || 'N/A'} />
      </div>

      {/* Operational Alerts — all clickable */}
      <div className="space-y-3">
        {pendingJoins.length > 0 && (
          <button
            onClick={() => onNavigate('requests')}
            className="w-full flex items-center justify-between bg-blue-500/5 border border-blue-500/20 px-4 py-3 rounded-xl hover:bg-blue-500/10 transition-all"
          >
            <span className="text-sm text-blue-400 font-bold">
              <UserPlus className="w-4 h-4 inline mr-2" />
              {pendingJoins.length} pending join request{pendingJoins.length !== 1 ? 's' : ''}
            </span>
            <ChevronRight className="w-4 h-4 text-blue-400" />
          </button>
        )}

        {unverifiedCount > 0 && (
          <button
            onClick={() => onNavigate('roster')}
            className="w-full flex items-center justify-between bg-amber-500/5 border border-amber-500/20 px-4 py-3 rounded-xl hover:bg-amber-500/10 transition-all"
          >
            <span className="text-sm text-amber-400 font-bold">
              <AlertTriangle className="w-4 h-4 inline mr-2" />
              {unverifiedCount} player{unverifiedCount !== 1 ? 's' : ''} awaiting verification
            </span>
            <ChevronRight className="w-4 h-4 text-amber-400" />
          </button>
        )}

        {unconfirmedJerseys > 0 && (
          <button
            onClick={() => onNavigate('roster')}
            className="w-full flex items-center justify-between bg-purple-500/5 border border-purple-500/20 px-4 py-3 rounded-xl hover:bg-purple-500/10 transition-all"
          >
            <span className="text-sm text-purple-400 font-bold">
              <Ticket className="w-4 h-4 inline mr-2" />
              {unconfirmedJerseys} jersey{unconfirmedJerseys !== 1 ? 's' : ''} not confirmed
            </span>
            <ChevronRight className="w-4 h-4 text-purple-400" />
          </button>
        )}

        {outstandingBalance > 0 && (
          <button
            onClick={() => onNavigate('payments')}
            className="w-full flex items-center justify-between bg-red-500/5 border border-red-500/20 px-4 py-3 rounded-xl hover:bg-red-500/10 transition-all"
          >
            <span className="text-sm text-red-400 font-bold">
              <AlertTriangle className="w-4 h-4 inline mr-2" />
              ${outstandingBalance.toFixed(2)} outstanding balance
            </span>
            <ChevronRight className="w-4 h-4 text-red-400" />
          </button>
        )}

        {unreadNotifications > 0 && (
          <div className="flex items-center justify-between bg-cyan-500/5 border border-cyan-500/20 px-4 py-3 rounded-xl">
            <span className="text-sm text-cyan-400 font-bold">
              <Bell className="w-4 h-4 inline mr-2" />
              {unreadNotifications} unread notification{unreadNotifications !== 1 ? 's' : ''}
            </span>
          </div>
        )}

        {/* Green all-clear when nothing needs attention */}
        {pendingJoins.length === 0 && unverifiedCount === 0 && unconfirmedJerseys === 0 && outstandingBalance <= 0 && unreadNotifications === 0 && (
          <div className="flex items-center gap-2 bg-green-500/5 border border-green-500/20 px-4 py-3 rounded-xl">
            <CheckCircle className="w-4 h-4 text-green-400" />
            <span className="text-sm text-green-400 font-bold">All clear — no items need attention</span>
          </div>
        )}
      </div>

      {/* Two-Column: Staff + Roster */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {/* Team Staff */}
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Team Staff</p>
            <button onClick={() => onNavigate('team')} className="text-[9px] text-yellow-500 font-bold uppercase hover:text-yellow-400">Manage →</button>
          </div>
          {staffList.length === 0 ? (
            <p className="text-xs text-zinc-600 italic">{staffLoaded ? 'No staff assigned yet' : 'Loading staff...'}</p>
          ) : (
            <div className="space-y-2">
              {staffList.map((s: any) => (
                <div key={s.id} className="flex items-center justify-between bg-zinc-800/50 px-3 py-2 rounded-xl">
                  <div className="flex items-center gap-2">
                    <div className="w-6 h-6 rounded-full bg-zinc-700 flex items-center justify-center">
                      <span className="text-[8px] text-yellow-500 font-black">
                        {(s.firstName || s.first_name || '?')[0]}{(s.lastName || s.last_name || '?')[0]}
                      </span>
                    </div>
                    <span className="text-xs text-white font-bold">{s.firstName || s.first_name} {s.lastName || s.last_name}</span>
                  </div>
                  <span className="text-[9px] text-zinc-500 font-bold uppercase">{formatStaffRole(s.role)}</span>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Roster Breakdown */}
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Roster Breakdown</p>
            <button onClick={() => onNavigate('roster')} className="text-[9px] text-yellow-500 font-bold uppercase hover:text-yellow-400">View All →</button>
          </div>
          {rosterCount === 0 ? (
            <p className="text-xs text-zinc-600 italic">No players on roster</p>
          ) : (
            <div className="space-y-1">
              <div className="flex gap-4 text-sm mb-2">
                <span className="text-green-400 font-bold">
                  {rosterPlayers.filter((p: any) => p.is_verified || p.isVerified).length} Verified
                </span>
                <span className="text-zinc-400">·</span>
                <span className="text-red-400 font-bold">
                  {rosterPlayers.filter((p: any) => !p.is_verified && !p.isVerified).length} Unverified
                </span>
              </div>
              {Object.entries(
                rosterPlayers.reduce((acc: any, p: any) => {
                  const pos = p.teamPosition || p.team_position || p.position || 'Unassigned';
                  acc[pos] = (acc[pos] || 0) + 1;
                  return acc;
                }, {} as Record<string, number>)
              ).sort(([,a]: any, [,b]: any) => b - a).map(([pos, count]: any) => (
                <div key={pos} className="flex items-center justify-between bg-zinc-800/30 px-3 py-1.5 rounded-lg">
                  <span className="text-xs text-zinc-300">{pos}</span>
                  <span className="text-xs text-white font-bold">{count}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Events */}
      {(events.length > 0 || myRegistrations.length > 0) && (
        <div className="space-y-3">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Events & Registrations</p>
          {myRegistrations.length > 0 ? (
            <div className="space-y-2">
              {myRegistrations.slice(0, 4).map((reg: any) => (
                <div key={reg.id} className="flex items-center justify-between bg-zinc-800/50 px-4 py-2.5 rounded-xl">
                  <div className="flex items-center gap-3">
                    <CalendarCheck className="w-4 h-4 text-cyan-400" />
                    <span className="text-sm text-white">{reg.eventName || reg.event_name || 'Event'}</span>
                  </div>
                  <span className={`text-[9px] font-bold uppercase px-2 py-0.5 rounded-full ${
                    reg.status === 'APPROVED' ? 'bg-green-500/10 text-green-400'
                    : 'bg-orange-500/10 text-orange-400'
                  }`}>{reg.status}</span>
                </div>
              ))}
            </div>
          ) : (
            <div className="bg-zinc-800/30 border border-zinc-800 px-4 py-3 rounded-xl">
              <p className="text-xs text-zinc-500">{events.length} event{events.length !== 1 ? 's' : ''} available — <button onClick={() => onNavigate('events')} className="text-yellow-500 font-bold">View Events</button></p>
            </div>
          )}
        </div>
      )}

      {/* Quick Actions */}
      <div className="flex flex-wrap gap-2 pt-2 border-t border-zinc-800">
        <button onClick={() => onNavigate('roster')} className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all">
          <Users className="w-3 h-3" /> View Roster
        </button>
        <button onClick={() => onNavigate('freeagents')} className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all">
          <Search className="w-3 h-3" /> Find Free Agents
        </button>
        <button onClick={() => onNavigate('events')} className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all">
          <Calendar className="w-3 h-3" /> Events
        </button>
        <button onClick={() => onNavigate('payments')} className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all">
          <CreditCard className="w-3 h-3" /> Payments
        </button>
        <button onClick={() => onNavigate('team')} className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all">
          <Edit3 className="w-3 h-3" /> Team Profile
        </button>
      </div>
    </div>
  );
}

function StatCard({ label, value, icon: Icon, color }: { label: string; value: string | number; icon: any; color: string }) {
  return (
    <div className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-4 text-center">
      <Icon className={`w-5 h-5 mx-auto mb-1.5 ${color}`} />
      <p className="text-xl font-black text-white">{value}</p>
      <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-0.5">{label}</p>
    </div>
  );
}

function InfoRow({ label, value, mono }: { label: string; value: string; mono?: boolean }) {
  return (
    <div className="flex items-center justify-between py-2 border-b border-zinc-800/50 last:border-0">
      <span className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{label}</span>
      <span className={`text-sm font-bold ${mono ? 'font-mono text-yellow-500' : 'text-white'}`}>{value}</span>
    </div>
  );
}
