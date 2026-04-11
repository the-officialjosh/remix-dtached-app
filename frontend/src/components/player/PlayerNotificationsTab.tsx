import type { Player, TeamJoinRequest, Payment, EventRegistration } from '../../types';
import { Bell, Calendar, CreditCard, AlertTriangle, type LucideIcon } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';

export interface PlayerNotificationsTabProps {
  player: Player;
  teamRequests: TeamJoinRequest[];
  registrations: EventRegistration[];
  payments: Payment[];
}

export default function PlayerNotificationsTab({ player, teamRequests, registrations, payments }: PlayerNotificationsTabProps) {
  const { t } = useLanguage();
  const items: { id: string; icon: LucideIcon; color: string; title: string; body: string }[] = [];

  if (!player.isVerified) {
    items.push({
      id: 'player-card',
      icon: AlertTriangle,
      color: 'text-orange-400',
      title: t('player.notif_card_required'),
      body: t('player.notif_card_body'),
    });
  }

  teamRequests
    .filter((request: TeamJoinRequest) => (request.status || '').toUpperCase() === 'PENDING')
    .forEach((request: TeamJoinRequest) => {
      items.push({
        id: `request-${request.id}`,
        icon: Bell,
        color: 'text-blue-400',
        title: t('player.notif_team_request'),
        body: `${request.team?.name || t('player.a_team')} ${t('player.notif_team_request_body')}`,
      });
    });

  registrations.slice(0, 3).forEach((registration: EventRegistration) => {
    items.push({
      id: `registration-${registration.id}`,
      icon: Calendar,
      color: 'text-yellow-500',
      title: registration.eventName || 'Event Registration',
      body: `Status: ${registration.status || 'PENDING'}${registration.paymentStatus ? ` \u2022 Payment: ${registration.paymentStatus}` : ''}`,
    });
  });

  payments
    .filter((payment: Payment) => (payment.status || '').toUpperCase() === 'PENDING')
    .slice(0, 2)
    .forEach((payment: Payment) => {
      items.push({
        id: `payment-${payment.id}`,
        icon: CreditCard,
        color: 'text-amber-400',
        title: t('player.notif_payment_pending'),
        body: payment.description || t('player.notif_payment_body'),
      });
    });

  return (
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.tab.notifications')}</h3>
      {items.length === 0 ? (
        <div className="p-4 rounded-xl border border-zinc-800 bg-zinc-800/30 text-sm text-zinc-500">
          {t('player.no_notifications')}
        </div>
      ) : (
        <div className="space-y-3">
          {items.map((item) => (
            <div key={item.id} className="p-4 rounded-xl border border-zinc-800 bg-zinc-800/30 flex items-start gap-4">
              <div className="w-8 h-8 rounded-full bg-zinc-900 flex items-center justify-center shrink-0">
                <item.icon className={`w-4 h-4 ${item.color}`} />
              </div>
              <div>
                <p className="text-sm font-bold text-white">{item.title}</p>
                <p className="text-xs text-zinc-400 mt-1">{item.body}</p>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
