import type { Team, RegistrationView } from '../../../types';
import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import {
  Users, ClipboardCheck, CreditCard, Calendar, DollarSign, Bell,
  ArrowRight, CalendarCheck, AlertTriangle
} from 'lucide-react';
import { cn } from '../../../lib/utils';
import { api } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';
import { ChecklistItem, MetricCard, ProgressBar, QuickActionGrid, AlertBanner, DashboardPanel } from '../../shared/DashboardWidgets';

export default function ManagerOverviewTab({ team, onNavigate }: { team: Team; onNavigate: (tab: string) => void }) {
  const { token } = useAuth();

  const [myRegistrations, setMyRegistrations] = useState<RegistrationView[]>([]);
  const [paymentSummary, setPaymentSummary] = useState<{ outstandingBalance?: number; outstanding_balance?: number; totalCollected?: number; total_collected?: number; paidCount?: number; paid_count?: number; totalPlayers?: number; total_players?: number } | null>(null);
  const [unreadNotifications, setUnreadNotifications] = useState(0);

  useEffect(() => {
    if (!token) return;
    if (sessionStorage.getItem('dtached_session_expired') === 'true') return;
    // 401s during this window are the expected "auth dropped" path — let
    // AuthContext handle logout silently instead of shouting from each call.
    const warnIfReal = (label: string) => (err: { status?: number; message?: string }) => {
      if (err.status !== 401) console.warn(label, err.message);
    };
    api.events.getMyRegistrations().then(setMyRegistrations).catch(warnIfReal('Failed to load registrations:'));
    api.coach.getPaymentSummary().then(setPaymentSummary).catch(warnIfReal('Failed to load payment summary:'));
    api.notifications.getUnreadCount().then(d => setUnreadNotifications(d.count ?? 0)).catch(warnIfReal('Failed to load unread count:'));
  }, [token]);

  if (!team) return null;

  const rosterPlayers = team.roster || [];
  const rosterCount = rosterPlayers.length;

  const outstanding = paymentSummary?.outstandingBalance ?? paymentSummary?.outstanding_balance ?? 0;
  const collected = paymentSummary?.totalCollected ?? paymentSummary?.total_collected ?? 0;
  const paidCount = paymentSummary?.paidCount ?? paymentSummary?.paid_count ?? 0;
  const totalForPayment = paymentSummary?.totalPlayers ?? paymentSummary?.total_players ?? rosterCount;
  const paymentPct = totalForPayment > 0 ? Math.round((paidCount / totalForPayment) * 100) : 0;

  // Checklist items
  const hasRoster = rosterCount > 0;
  const hasRegistration = myRegistrations.length > 0;
  const paymentsCleared = outstanding <= 0;

  return (
    <div className="space-y-6">

      {/* Stats Grid */}
      <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} className="grid grid-cols-2 md:grid-cols-4 gap-3">
        <MetricCard label="Roster" value={rosterCount} icon={Users} accentColor="blue" delay={0} />
        <MetricCard label="Registrations" value={myRegistrations.length} icon={CalendarCheck} accentColor="cyan" delay={0.05} />
        <MetricCard label="Collected" value={`$${collected.toFixed(0)}`} icon={DollarSign} accentColor="green" delay={0.1} />
        <MetricCard label="Outstanding" value={outstanding > 0 ? `$${outstanding.toFixed(0)}` : '—'} icon={CreditCard} accentColor={outstanding > 0 ? 'red' : 'blue'} delay={0.15} />
      </motion.div>

      {/* Payment Progress */}
      {totalForPayment > 0 && (
        <DashboardPanel delay={0.1}>
          <div className="flex items-center gap-2 mb-3">
            <CreditCard className="w-4 h-4 text-green-400" />
            <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">Payment Collection</h4>
          </div>
          <ProgressBar
            label={`${paidCount} of ${totalForPayment} players paid`}
            value={paymentPct}
            accentColor={paymentPct >= 80 ? 'green' : paymentPct >= 50 ? 'yellow' : 'amber'}
          />
        </DashboardPanel>
      )}

      {/* Admin Checklist */}
      <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.15 }}>
        <div className="flex items-center gap-2 mb-3">
          <ClipboardCheck className="w-4 h-4 text-yellow-500" />
          <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">Team Readiness</h4>
        </div>
        <div className="space-y-2">
          <ChecklistItem label="Roster submitted" done={hasRoster} detail={hasRoster ? `${rosterCount} player${rosterCount !== 1 ? 's' : ''} on roster` : 'Add players to your roster'} onClick={() => onNavigate('roster')} />
          <ChecklistItem label="Event registration" done={hasRegistration} detail={hasRegistration ? `${myRegistrations.length} active registration${myRegistrations.length !== 1 ? 's' : ''}` : 'Register for an upcoming event'} onClick={() => onNavigate('events')} />
          <ChecklistItem label="Payments collected" done={paymentsCleared} detail={paymentsCleared ? 'All balances cleared' : `$${outstanding.toFixed(2)} outstanding`} onClick={() => onNavigate('payments')} />
        </div>
      </motion.div>

      {/* Alerts */}
      {(outstanding > 0 || unreadNotifications > 0) && (
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.2 }} className="space-y-2">
          {outstanding > 0 && (
            <AlertBanner
              icon={AlertTriangle}
              text={`$${outstanding.toFixed(2)} outstanding balance`}
              accentColor="red"
              onClick={() => onNavigate('payments')}
            />
          )}
          {unreadNotifications > 0 && (
            <div className="flex items-center gap-2 bg-cyan-500/5 border border-cyan-500/20 px-4 py-3 rounded-xl">
              <Bell className="w-4 h-4 text-cyan-400" />
              <span className="text-sm text-cyan-400 font-bold">{unreadNotifications} unread notification{unreadNotifications !== 1 ? 's' : ''}</span>
            </div>
          )}
        </motion.div>
      )}

      {/* Event Registrations */}
      {myRegistrations.length > 0 && (
        <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.25 }}>
          <div className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5">
            <div className="flex items-center justify-between mb-4">
              <div className="flex items-center gap-2">
                <Calendar className="w-4 h-4 text-cyan-400" />
                <h4 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.15em]">Registrations</h4>
              </div>
              <button onClick={() => onNavigate('events')} className="text-[10px] text-yellow-500 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1">View All <ArrowRight className="w-3 h-3" /></button>
            </div>
            <div className="space-y-1">
              {myRegistrations.slice(0, 4).map((reg) => (
                <div key={`${reg.kind}-${reg.id}`} className="flex items-center justify-between py-2 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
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
          </div>
        </motion.div>
      )}

      {/* Quick Actions */}
      <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.3 }}>
        <QuickActionGrid actions={[
          { label: 'View Roster', icon: Users, iconColor: 'text-blue-400', onClick: () => onNavigate('roster') },
          { label: 'Payments', icon: CreditCard, iconColor: 'text-green-400', onClick: () => onNavigate('payments') },
          { label: 'Events', icon: Calendar, iconColor: 'text-pink-400', onClick: () => onNavigate('events') },
        ]} />
      </motion.div>
    </div>
  );
}
