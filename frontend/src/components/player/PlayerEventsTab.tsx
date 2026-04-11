import { useState } from 'react';
import type { Player, EventRegistration } from '../../types';
import { Calendar, AlertTriangle, Plus } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API } from '../../lib/api';

export interface PlayerEventsTabProps {
  player: Player;
  registrations: EventRegistration[];
  token: string | null;
}

export default function PlayerEventsTab({ player, registrations, token }: PlayerEventsTabProps) {
  const { t } = useLanguage();
  const [payingId, setPayingId] = useState<number | null>(null);
  const [error, setError] = useState('');

  const handlePayEvent = async (regId: number) => {
    if (!token) return;
    setPayingId(regId);
    setError('');
    try {
      const res = await fetch(`${API}/payments/checkout/player-event`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ eventRegistrationId: regId }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || 'Unable to start checkout');
      if (data.url) { window.location.href = data.url; return; }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to start checkout');
    } finally {
      setPayingId(null);
    }
  };

  return (
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.my_events')}</h3>
      <p className="text-sm text-zinc-400 mb-6">{t('player.events_desc')}</p>

      {error && (
        <div className="flex items-start gap-3 p-4 bg-red-500/10 rounded-xl border border-red-500/20 text-xs text-red-400">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <p>{error}</p>
        </div>
      )}

      {registrations.length === 0 ? (
        <div className="p-8 rounded-2xl border border-dashed border-zinc-800 text-center space-y-4">
          <Calendar className="w-12 h-12 text-zinc-700 mx-auto" />
          <p className="text-sm text-zinc-500">{t('player.no_events')}</p>
          <a href="/events" className="inline-flex items-center gap-2 px-5 py-2.5 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 transition-all">
            <Plus className="w-4 h-4" /> {t('player.browse_available')}
          </a>
        </div>
      ) : (
        <div className="space-y-3">
          {registrations.map((reg: EventRegistration) => {
            const isConfirmed = reg.status === 'CONFIRMED' || reg.paymentStatus === 'PAID';
            const hasTeam = !!player.teamName;

            return (
              <div key={reg.id} className={`border rounded-2xl p-5 space-y-3 ${isConfirmed ? 'bg-green-500/5 border-green-500/20' : 'bg-zinc-800/30 border-zinc-800'}`}>
                <div className="flex items-start justify-between gap-4">
                  <div>
                    <p className="text-sm font-bold text-white">{reg.eventName || 'Event'}</p>
                    <p className="text-xs text-zinc-400 mt-0.5">
                      {reg.divisionName || 'Open'}
                      {reg.teamName && ` · ${reg.teamName}`}
                    </p>
                  </div>
                  {isConfirmed ? (
                    <span className="text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded text-green-400 bg-green-500/10">
                      Confirmed
                    </span>
                  ) : !hasTeam ? (
                    <span className="text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded text-yellow-500 bg-yellow-500/10">
                      Join a Team
                    </span>
                  ) : (
                    <span className="text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded text-orange-400 bg-orange-500/10">
                      Pending Payment
                    </span>
                  )}
                </div>

                {!isConfirmed && (
                  <div className={`w-full py-2.5 rounded-lg text-center text-[10px] font-bold uppercase tracking-widest ${!hasTeam ? 'bg-yellow-500/5 text-yellow-500 border border-yellow-500/10' : 'bg-zinc-800 text-zinc-400'}`}>
                    {!hasTeam
                      ? 'To participate, join a team using an invite code or contact a coach.'
                      : 'Your team must complete payment to confirm your participation.'}
                  </div>
                )}

                {isConfirmed && (
                  <div className="w-full py-2 bg-green-500/5 text-green-400 text-[10px] font-bold uppercase tracking-widest rounded-lg text-center border border-green-500/10">
                    You're in! Your team has confirmed your spot.
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
