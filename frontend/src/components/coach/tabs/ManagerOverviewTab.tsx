import type { Team, EventRegistration, PaymentSummary } from '../../../types';
import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import {
  Users, ClipboardCheck, CreditCard, Calendar, DollarSign, Bell,
  ArrowRight, CalendarCheck, AlertTriangle
} from 'lucide-react';
import { cn } from '../../../lib/utils';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { useAuth } from '../../../lib/AuthContext';
import { ChecklistItem, MetricCard, ProgressBar, QuickActionGrid, AlertBanner, DashboardPanel } from '../../shared/DashboardWidgets';

export default function ManagerOverviewTab({ team, onNavigate }: { team: Team; onNavigate: (tab: string) => void }) {
  const { token } = useAuth();
  const { t } = useLanguage();

  const [myRegistrations, setMyRegistrations] = useState<EventRegistration[]>([]);
  const [summary, setSummary] = useState<PaymentSummary | null>(null);
  const [summaryFailed, setSummaryFailed] = useState(false);
  const [unreadNotifications, setUnreadNotifications] = useState(0);

  useEffect(() => {
    if (!token) return;
    if (sessionStorage.getItem('dtached_session_expired') === 'true') return;
    let cancelled = false;
    setMyRegistrations([]);
    setSummary(null);
    setSummaryFailed(false);
    api.events.getTeamRegistrations(team.id)
      .then(rows => { if (!cancelled) setMyRegistrations(rows); })
      .catch(() => { if (!cancelled) setMyRegistrations([]); });
    api.coach.getPaymentSummary(team.id)
      .then(data => {
        if (cancelled) return;
        if (data.teamId === team.id) setSummary(data);
        else setSummaryFailed(true);
      })
      .catch(() => { if (!cancelled) setSummaryFailed(true); });
    api.notifications.getUnreadCount()
      .then(data => { if (!cancelled) setUnreadNotifications(data.count); })
      .catch(() => { if (!cancelled) setUnreadNotifications(0); });
    return () => { cancelled = true; };
  }, [token, team.id]);

  const rosterPlayers = team.roster || [];
  const rosterCount = rosterPlayers.length;

  const paymentSummary = summary?.teamId === team.id ? summary : null;
  const outstanding = paymentSummary?.totalOutstandingCents;
  const money = (cents?: number) => typeof cents === 'number' ? '$' + (cents / 100).toFixed(2) : '...';
  const verified = paymentSummary?.verifiedRosterCount ?? 0;
  const total = paymentSummary?.rosterCount ?? 0;
  const verifiedPct = total > 0 ? Math.round(verified / total * 100) : 0;

  // Checklist items
  const hasRoster = rosterCount > 0;
  const hasRegistration = myRegistrations.length > 0;
  const paymentsCleared = outstanding === 0;

  return (
    <div className="space-y-6">

      {/* Stats Grid */}
      <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} className="grid grid-cols-2 md:grid-cols-4 gap-3">
        <MetricCard label="Roster" value={rosterCount} icon={Users} accentColor="blue" delay={0} />
        <MetricCard label="Registrations" value={myRegistrations.length} icon={CalendarCheck} accentColor="cyan" delay={0.05} />
        <MetricCard label={t('coach.payments.collected')} value={money(paymentSummary?.totalPaidCents)} icon={DollarSign} accentColor="green" delay={0.1} />
        <MetricCard label={t('coach.payments.outstanding')} value={money(outstanding)} icon={CreditCard} accentColor={outstanding > 0 ? 'red' : 'blue'} delay={0.15} />
      </motion.div>

      {summaryFailed && <p role="alert" className="text-sm text-red-400">{t('coach.payments.err_load')}</p>}
      {total > 0 && (
        <DashboardPanel delay={0.1}>
          <div className="flex items-center gap-2 mb-3">
            <CreditCard className="w-4 h-4 text-green-400" />
            <h4 className="text-3xs font-black text-zinc-400 uppercase tracking-[0.15em]">{t('coach.payments.verification')}</h4>
          </div>
          <ProgressBar
            label={`${t('coach.overview.verified')} ${verified} / ${total}`}
            value={verifiedPct}
            accentColor={verifiedPct >= 80 ? 'green' : verifiedPct >= 50 ? 'yellow' : 'amber'}
          />
        </DashboardPanel>
      )}

      {/* Admin Checklist */}
      <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.15 }}>
        <div className="flex items-center gap-2 mb-3">
          <ClipboardCheck className="w-4 h-4 text-yellow-500" />
          <h4 className="text-3xs font-black text-zinc-400 uppercase tracking-[0.15em]">Team Readiness</h4>
        </div>
        <div className="space-y-2">
          <ChecklistItem label="Roster submitted" done={hasRoster} detail={hasRoster ? `${rosterCount} player${rosterCount !== 1 ? 's' : ''} on roster` : 'Add players to your roster'} onClick={() => onNavigate('roster')} />
          <ChecklistItem label="Event registration" done={hasRegistration} detail={hasRegistration ? `${myRegistrations.length} active registration${myRegistrations.length !== 1 ? 's' : ''}` : 'Register for an upcoming event'} onClick={() => onNavigate('events')} />
          {paymentSummary && (
            <ChecklistItem label={t('coach.payments.balances')} done={paymentsCleared}
              detail={paymentsCleared ? t('coach.payments.cleared') : `${money(outstanding)} ${t('coach.payments.outstanding')}`}
              onClick={() => onNavigate('payments')} />
          )}
        </div>
      </motion.div>

      {/* Alerts */}
      {(outstanding > 0 || unreadNotifications > 0) && (
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.2 }} className="space-y-2">
          {outstanding > 0 && (
            <AlertBanner
              icon={AlertTriangle}
              text={`${money(outstanding)} ${t('coach.payments.outstanding')}`}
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
                <h4 className="text-3xs font-black text-zinc-400 uppercase tracking-[0.15em]">Registrations</h4>
              </div>
              <button onClick={() => onNavigate('events')} className="text-3xs text-yellow-500 font-bold uppercase hover:text-yellow-400 transition-colors flex items-center gap-1">View All <ArrowRight className="w-3 h-3" /></button>
            </div>
            <div className="space-y-1">
              {myRegistrations.slice(0, 4).map((reg) => (
                <div key={reg.id} className="flex items-center justify-between py-2 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
                  <div className="flex items-center gap-2.5">
                    <CalendarCheck className="w-4 h-4 text-cyan-400/60" />
                    <span className="text-xs text-white font-medium">{reg.eventName || 'Event'}</span>
                  </div>
                  <span className={cn(
                    "text-4xs font-bold uppercase px-2 py-0.5 rounded-full",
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
