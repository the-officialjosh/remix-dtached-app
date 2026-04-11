import type { Team, Player, TeamStaffMember, EventRegistration } from '../../../types';
import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import { cn } from '../../../lib/utils';
import {
  Users, UserPlus, UserCog, ChevronRight, Calendar, CalendarCheck, AlertTriangle,
  Search, Edit3, Ticket, Bell, CreditCard, CheckCircle, ArrowRight, TrendingUp
} from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { formatStaffRole } from '../../../lib/utils';
import { PieChart, Pie, Cell, ResponsiveContainer, Tooltip } from 'recharts';

/* ─── Position colors for donut ─── */
const POS_COLORS: Record<string, string> = {
  QB: '#eab308', WR: '#3b82f6', RB: '#22c55e', TE: '#f97316', DB: '#a855f7',
  LB: '#ec4899', DL: '#ef4444', OL: '#14b8a6', K: '#06b6d4', P: '#6366f1', ATH: '#84cc16',
};

export default function OverviewTab({ team, pendingJoins, onNavigate }: { team: Team, pendingJoins: { id: number }[], onNavigate: (tab: string) => void }) {
  if (!team) return null;

  const { token } = useAuth();
  const auth = { Authorization: `Bearer ${token}` };

  const rosterPlayers = team.roster || [];
  const rosterCount = rosterPlayers.length;

  const [staffList, setStaffList] = useState<TeamStaffMember[]>([]);
  const [myRegistrations, setMyRegistrations] = useState<EventRegistration[]>([]);
  const [paymentSummary, setPaymentSummary] = useState<{ outstandingBalance?: number; outstanding_balance?: number; totalCollected?: number; total_collected?: number } | null>(null);
  const [unreadNotifications, setUnreadNotifications] = useState(0);
  const [staffLoaded, setStaffLoaded] = useState(false);

  useEffect(() => {
    if (!token) return;
    fetch(`${API}/my/team/staff`, { headers: auth }).then(r => r.ok ? r.json() : []).then(d => { setStaffList(d); setStaffLoaded(true); }).catch((err) => { console.warn('Failed to load staff:', err.message); setStaffLoaded(true); });
    fetch(`${API}/events/my-registrations`, { headers: auth }).then(r => r.ok ? r.json() : []).then(setMyRegistrations).catch((err) => { console.warn('Failed to load registrations:', err.message); });
    fetch(`${API}/my/team/payment-summary`, { headers: auth }).then(r => r.ok ? r.json() : null).then(setPaymentSummary).catch((err) => { console.warn('Failed to load payment summary:', err.message); });
    fetch(`${API}/notifications/unread-count`, { headers: auth }).then(r => r.ok ? r.json() : { count: 0 }).then(d => setUnreadNotifications(d.count ?? 0)).catch((err) => { console.warn('Failed to load unread count:', err.message); });
  }, [token]);

  // Derived operational metrics
  const unverifiedCount = rosterPlayers.filter((p: Player) => !p.isVerified).length;
  const unconfirmedJerseys = rosterPlayers.filter((p: Player) => !p.jerseyConfirmed).length;
  const outstandingBalance = paymentSummary?.outstandingBalance ?? paymentSummary?.outstanding_balance ?? 0;
  const verifiedPct = rosterCount > 0 ? Math.round(((rosterCount - unverifiedCount) / rosterCount) * 100) : 0;
  const jerseyPct = rosterCount > 0 ? Math.round(((rosterCount - unconfirmedJerseys) / rosterCount) * 100) : 0;

  // Position breakdown for chart
  const posMap = rosterPlayers.reduce((acc: Record<string, number>, p: Player) => {
    const pos = p.position || 'N/A';
    acc[pos] = (acc[pos] || 0) + 1;
    return acc;
  }, {} as Record<string, number>);
  const posData = Object.entries(posMap).map(([name, value]) => ({ name, value })).sort((a, b) => b.value - a.value);

  // Division breakdown
  const divMap = rosterPlayers.reduce((acc: Record<string, number>, p: Player) => {
    const div = p.divisionName || 'Unassigned';
    acc[div] = (acc[div] || 0) + 1;
    return acc;
  }, {} as Record<string, number>);
  const ORDER: Record<string, number> = { 'Elite': 0, '18U': 1, '16U': 2, '14U': 3 };
  const divEntries = Object.entries(divMap).sort(([a], [b]) => (ORDER[a] ?? 99) - (ORDER[b] ?? 99));

  // Alert items
  const alerts = [
    pendingJoins.length > 0 && { icon: UserPlus, text: `${pendingJoins.length} pending join request${pendingJoins.length !== 1 ? 's' : ''}`, color: 'blue', tab: 'requests' },
    unverifiedCount > 0 && { icon: AlertTriangle, text: `${unverifiedCount} player${unverifiedCount !== 1 ? 's' : ''} awaiting verification`, color: 'amber', tab: 'roster' },
    unconfirmedJerseys > 0 && { icon: Ticket, text: `${unconfirmedJerseys} jersey${unconfirmedJerseys !== 1 ? 's' : ''} not confirmed`, color: 'purple', tab: 'roster' },
    outstandingBalance > 0 && { icon: AlertTriangle, text: `$${outstandingBalance.toFixed(2)} outstanding balance`, color: 'red', tab: 'payments' },
    unreadNotifications > 0 && { icon: Bell, text: `${unreadNotifications} unread notification${unreadNotifications !== 1 ? 's' : ''}`, color: 'cyan', tab: null },
  ].filter(Boolean) as { icon: React.ElementType; text: string; color: string; tab: string | null }[];

  const ALERT_STYLES: Record<string, { bg: string; border: string; text: string }> = {
    blue: { bg: 'bg-blue-500/5', border: 'border-blue-500/20', text: 'text-blue-400' },
    amber: { bg: 'bg-amber-500/5', border: 'border-amber-500/20', text: 'text-amber-400' },
    purple: { bg: 'bg-purple-500/5', border: 'border-purple-500/20', text: 'text-purple-400' },
    red: { bg: 'bg-red-500/5', border: 'border-red-500/20', text: 'text-red-400' },
    cyan: { bg: 'bg-cyan-500/5', border: 'border-cyan-500/20', text: 'text-cyan-400' },
  };

  return (
    <div className="space-y-6">

      {/* ── First-time Invite Hero (empty roster) ── */}
      {rosterCount === 0 && (
        <motion.div
          data-tour="coach-invite-hero"
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          className="relative overflow-hidden rounded-2xl border border-yellow-500/20 bg-gradient-to-br from-yellow-500/10 via-zinc-900 to-zinc-900 p-6 sm:p-8"
        >
          <div className="relative z-10 flex flex-col sm:flex-row items-start sm:items-center gap-4 sm:gap-6">
            <div className="w-14 h-14 rounded-2xl bg-yellow-500/15 border border-yellow-500/20 flex items-center justify-center flex-shrink-0">
              <UserPlus className="w-7 h-7 text-yellow-500" />
            </div>
            <div className="flex-1 min-w-0">
              <h3 className="text-base font-black text-white uppercase tracking-tight">
                Start Building Your Roster
              </h3>
              <p className="text-xs text-zinc-400 mt-1 leading-relaxed max-w-md">
                Your team is approved! Invite players into your divisions using invite codes or search by player tag.
              </p>
            </div>
            <button
              onClick={() => onNavigate('divisions')}
              className="flex items-center gap-2 px-6 py-3 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all whitespace-nowrap"
            >
              <UserPlus className="w-4 h-4" />
              Invite Players
              <ArrowRight className="w-4 h-4" />
            </button>
          </div>
          {/* Decorative glow */}
          <div className="absolute -top-12 -right-12 w-40 h-40 bg-yellow-500/5 rounded-full blur-3xl" />
        </motion.div>
      )}

      {/* Stats Grid — 4 columns */}
      <motion.div data-tour="coach-stats" initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} className="grid grid-cols-2 md:grid-cols-4 gap-3">
        {[
          { label: 'Roster', value: rosterCount, icon: Users, color: 'text-blue-400', accent: 'bg-blue-500/8 border-blue-500/15' },
          { label: 'Pending', value: pendingJoins.length, icon: UserPlus, color: 'text-yellow-500', accent: 'bg-yellow-500/8 border-yellow-500/15' },
          { label: 'Staff', value: staffList.length, icon: UserCog, color: 'text-purple-400', accent: 'bg-purple-500/8 border-purple-500/15' },
          { label: 'Events', value: myRegistrations.length, icon: CalendarCheck, color: 'text-cyan-400', accent: 'bg-cyan-500/8 border-cyan-500/15' },
        ].map((stat, i) => (
          <motion.div
            key={stat.label}
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: i * 0.05, duration: 0.35 }}
            className={cn("rounded-2xl border p-3 md:p-5", stat.accent)}
          >
            <div className="flex items-center justify-between mb-2 md:mb-3">
              <div className={cn("w-8 h-8 md:w-10 md:h-10 rounded-xl flex items-center justify-center", `${stat.accent.split(' ')[0]}`)}>
                <stat.icon className={cn("w-4 h-4 md:w-5 md:h-5", stat.color)} />
              </div>
            </div>
            <p className="text-2xl md:text-3xl font-black text-white tracking-tight">{stat.value}</p>
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{stat.label}</p>
          </motion.div>
        ))}
      </motion.div>

      {/* Quick Info + Alerts — single row */}
      <motion.div data-tour="coach-teaminfo" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.1 }}
        className="flex flex-wrap gap-2 items-center"
      >
        <InfoPill label="Team Tag" value={team.teamTag || '—'} mono />
        <InfoPill label="Location" value={[team.city, team.provinceState].filter(Boolean).join(', ') || 'N/A'} />
        {/* Alerts inline */}
        <span data-tour="coach-alerts" className="contents">
          {alerts.length > 0 ? alerts.map((alert, i) => {
            const s = ALERT_STYLES[alert.color] || ALERT_STYLES.amber;
            const Wrapper = alert.tab ? 'button' : 'div';
            return (
              <Wrapper
                key={i}
                onClick={alert.tab ? () => onNavigate(alert.tab!) : undefined}
                className={cn("inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg border text-[10px] font-bold transition-all", s.bg, s.border, s.text, alert.tab && "hover:brightness-125 cursor-pointer")}
              >
                <alert.icon className="w-3 h-3" />
                {alert.text}
              </Wrapper>
            );
          }) : (
            <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg border bg-green-500/5 border-green-500/20 text-[10px] text-green-400 font-bold">
              <CheckCircle className="w-3 h-3" />
              All clear
            </div>
          )}
        </span>
        {/* Invite Players — primary CTA, last in row */}
        <button
          onClick={() => onNavigate('divisions')}
          className="ml-auto flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black text-[10px] font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all shadow-lg shadow-yellow-500/20"
        >
          <UserPlus className="w-3.5 h-3.5" />
          Invite Players
          <ArrowRight className="w-3 h-3" />
        </button>
      </motion.div>

      {/* Roster Intelligence — single full-width panel */}
      {rosterCount > 0 && (
        <motion.div data-tour="coach-rosterintel" initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.2 }}>
          <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
            <div className="flex items-center gap-2 mb-5">
              <TrendingUp className="w-4 h-4 text-blue-400" />
              <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">Roster Intelligence</h4>
            </div>

            <div className="flex flex-col lg:flex-row gap-6">
              {/* Donut + legend */}
              <div className="flex items-center gap-5 shrink-0">
                <div className="w-[120px] h-[120px] shrink-0">
                  <ResponsiveContainer width="100%" height="100%">
                    <PieChart>
                      <Pie data={posData} cx="50%" cy="50%" innerRadius={32} outerRadius={54} paddingAngle={2} dataKey="value" stroke="none">
                        {posData.map(entry => (
                          <Cell key={entry.name} fill={POS_COLORS[entry.name] || '#52525b'} />
                        ))}
                      </Pie>
                      <Tooltip />
                    </PieChart>
                  </ResponsiveContainer>
                </div>
                <div className="space-y-1.5">
                  {posData.map(p => (
                    <div key={p.name} className="flex items-center gap-2">
                      <div className="w-2 h-2 rounded-full shrink-0" style={{ backgroundColor: POS_COLORS[p.name] || '#52525b' }} />
                      <span className="text-[10px] text-zinc-500 font-bold w-7">{p.name}</span>
                      <span className="text-[10px] text-white font-black">{p.value}</span>
                    </div>
                  ))}
                </div>
              </div>

              {/* Divider */}
              <div className="hidden lg:block w-px bg-zinc-800/60 self-stretch" />

              {/* Health stats + divisions */}
              <div className="flex-1 space-y-4">
                {/* Stats row */}
                <div className="grid grid-cols-2 gap-3">
                  <HealthStat label="Verified" count={rosterCount - unverifiedCount} total={rosterCount} pct={verifiedPct} />
                  <HealthStat label="Jersey Confirmed" count={rosterCount - unconfirmedJerseys} total={rosterCount} pct={jerseyPct} />
                </div>

                {/* Division breakdown */}
                {divEntries.length > 0 && (
                  <div>
                    <p className="text-[10px] text-zinc-600 uppercase font-bold tracking-widest mb-2">By Division</p>
                    <div className="flex flex-wrap gap-2">
                      {divEntries.map(([div, count]) => (
                        <div key={div} className="flex items-center gap-2 bg-zinc-800/40 px-3 py-1.5 rounded-lg">
                          <span className="text-[10px] text-zinc-400 font-bold">{div}</span>
                          <span className="text-xs text-white font-black">{count}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            </div>
          </div>
        </motion.div>
      )}

      {/* Two-column: Staff + Events */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {/* Team Staff */}
        <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.26 }}>
          <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5 h-full">
            <div className="flex items-center justify-between mb-4">
              <div className="flex items-center gap-2">
                <UserCog className="w-4 h-4 text-purple-400" />
                <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">Team Staff</h4>
              </div>
              <button onClick={() => onNavigate('team')} className="text-[10px] text-yellow-500 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1">Manage <ArrowRight className="w-3 h-3" /></button>
            </div>
            {staffList.length === 0 ? (
              <p className="text-xs text-zinc-600 italic text-center py-6">{staffLoaded ? 'No staff assigned yet' : 'Loading staff...'}</p>
            ) : (
              <div className="space-y-1">
                {staffList.map((s: TeamStaffMember) => (
                  <div key={s.id} className="flex items-center justify-between py-2 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
                    <div className="flex items-center gap-2.5">
                      <div className="w-7 h-7 rounded-full bg-zinc-800/80 flex items-center justify-center border border-zinc-700/50">
                        <span className="text-[9px] text-yellow-500 font-black">
                          {(s.firstName || '?')[0]}{(s.lastName || '?')[0]}
                        </span>
                      </div>
                      <span className="text-xs text-white font-bold">{s.firstName} {s.lastName}</span>
                    </div>
                    <span className="text-[9px] text-zinc-500 font-bold uppercase px-2 py-0.5 rounded-full bg-zinc-800/50">{formatStaffRole(s.role)}</span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </motion.div>

        {/* Events & Registrations */}
        <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.28 }}>
          <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5 h-full">
            <div className="flex items-center justify-between mb-4">
              <div className="flex items-center gap-2">
                <CalendarCheck className="w-4 h-4 text-cyan-400" />
                <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">Events & Registrations</h4>
              </div>
              <button onClick={() => onNavigate('events')} className="text-[10px] text-yellow-500 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1">View All <ArrowRight className="w-3 h-3" /></button>
            </div>
            {myRegistrations.length === 0 ? (
              <p className="text-xs text-zinc-600 italic text-center py-6">No event registrations yet</p>
            ) : (
              <div className="space-y-1">
                {myRegistrations.slice(0, 5).map((reg: EventRegistration) => (
                  <div key={reg.id} className="flex items-center justify-between py-2 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
                    <div className="flex items-center gap-2.5">
                      <CalendarCheck className="w-4 h-4 text-cyan-400/60" />
                      <span className="text-xs text-white font-medium">{reg.eventName || 'Event'}</span>
                    </div>
                    <span className={cn(
                      "text-[9px] font-bold uppercase px-2 py-0.5 rounded-full",
                      reg.status === 'APPROVED' ? 'bg-green-500/10 text-green-400' : 'bg-orange-500/10 text-orange-400'
                    )}>{reg.status}</span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </motion.div>
      </div>

      {/* Quick Actions */}
      <motion.div data-tour="coach-quickactions" initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.3 }}>
        <div className="flex flex-wrap gap-2 pt-2">
          {[
            { label: 'View Roster', icon: Users, color: 'text-blue-400', tab: 'roster' },
            { label: 'Find Free Agents', icon: Search, color: 'text-green-400', tab: 'freeagents' },
            { label: 'Events', icon: Calendar, color: 'text-pink-400', tab: 'events' },
            { label: 'Payments', icon: CreditCard, color: 'text-yellow-500', tab: 'payments' },
            { label: 'Team Profile', icon: Edit3, color: 'text-zinc-400', tab: 'team' },
          ].map(action => (
            <button
              key={action.label}
              onClick={() => onNavigate(action.tab)}
              className="flex items-center gap-2 px-4 py-2.5 bg-zinc-800/50 border border-zinc-700/50 rounded-xl text-xs font-bold text-zinc-300 hover:border-zinc-600 hover:text-white transition-all group"
            >
              <action.icon className={cn("w-3.5 h-3.5", action.color)} />
              {action.label}
              <ArrowRight className="w-3 h-3 text-zinc-700 group-hover:text-zinc-400 transition-colors" />
            </button>
          ))}
        </div>
      </motion.div>
    </div>
  );
}

/* ─── Sub-components ─── */

function InfoPill({ label, value, mono }: { label: string; value: string; mono?: boolean }) {
  return (
    <div className="flex items-center gap-2 bg-zinc-800/50 border border-zinc-700/30 px-3 py-1.5 rounded-lg">
      <span className="text-[9px] text-zinc-600 uppercase font-bold tracking-widest">{label}</span>
      <span className={cn("text-xs font-bold", mono ? 'font-mono text-yellow-500' : 'text-white')}>{value}</span>
    </div>
  );
}

function HealthStat({ label, count, total, pct }: { label: string; count: number; total: number; pct: number }) {
  const color = pct >= 80 ? 'green' : pct >= 50 ? 'yellow' : 'red';
  const DOT: Record<string, string> = { green: 'bg-green-400', yellow: 'bg-yellow-500', red: 'bg-red-400' };
  const TEXT: Record<string, string> = { green: 'text-green-400', yellow: 'text-yellow-500', red: 'text-red-400' };
  return (
    <div className="bg-zinc-800/40 rounded-xl p-3 space-y-1.5">
      <div className="flex items-center gap-2">
        <div className={cn("w-2 h-2 rounded-full", DOT[color])} />
        <span className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{label}</span>
      </div>
      <div className="flex items-baseline gap-1">
        <span className="text-lg font-black text-white">{count}</span>
        <span className="text-[10px] text-zinc-600">/ {total}</span>
      </div>
      <span className={cn("text-[10px] font-black", TEXT[color])}>{pct}%</span>
    </div>
  );
}
