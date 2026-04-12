import { useState } from 'react';
import { motion } from 'motion/react';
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
    <div className="space-y-8">
      {/* Page Header */}
      <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="flex items-center gap-4">
        <div className="w-11 h-11 rounded-2xl bg-pink-500/10 border border-pink-500/20 flex items-center justify-center">
          <Calendar className="w-5 h-5 text-pink-400" />
        </div>
        <div>
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.my_events')}</h3>
          <p className="text-xs text-zinc-500">{t('player.events_desc')}</p>
        </div>
      </motion.div>

      {error && (
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} className="flex items-start gap-3 p-4 bg-red-500/10 backdrop-blur-sm rounded-2xl border border-red-500/20 text-xs text-red-400">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <p>{error}</p>
        </motion.div>
      )}

      {registrations.length === 0 ? (
        <motion.div initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.06 }}>
          <div className="p-10 rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 text-center space-y-5">
            <div className="w-16 h-16 rounded-2xl bg-zinc-800/60 border border-zinc-700/40 flex items-center justify-center mx-auto">
              <Calendar className="w-8 h-8 text-zinc-600" />
            </div>
            <div className="space-y-1">
              <p className="text-sm font-bold text-zinc-400">{t('player.no_events')}</p>
              <p className="text-xs text-zinc-600">Browse upcoming events and tournaments to get started.</p>
            </div>
            <a
              href="/events"
              className="inline-flex items-center gap-2 px-6 py-3 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 transition-all shadow-[0_0_20px_rgba(234,179,8,0.15)]"
            >
              <Plus className="w-4 h-4" /> {t('player.browse_available')}
            </a>
          </div>
        </motion.div>
      ) : (
        <div className="space-y-3">
          {registrations.map((reg: EventRegistration, index: number) => {
            const isConfirmed = reg.status === 'CONFIRMED' || reg.paymentStatus === 'PAID';
            const hasTeam = !!player.teamName;

            return (
              <motion.div
                key={reg.id}
                initial={{ opacity: 0, y: 12 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: index * 0.05 }}
              >
                <div className={`bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 space-y-3 border-l-[3px] ${
                  isConfirmed ? 'border-l-green-500' : hasTeam ? 'border-l-orange-400' : 'border-l-yellow-500'
                }`}>
                  <div className="flex items-start justify-between gap-4">
                    <div>
                      <p className="text-sm font-bold text-white">{reg.eventName || 'Event'}</p>
                      <p className="text-xs text-zinc-400 mt-0.5">
                        {reg.divisionName || 'Open'}
                        {reg.teamName && ` · ${reg.teamName}`}
                      </p>
                      {(reg as Record<string, unknown>).eventDate && (
                        <p className="text-[10px] text-zinc-600 mt-1">
                          {new Date((reg as Record<string, unknown>).eventDate as string).toLocaleDateString()}
                        </p>
                      )}
                    </div>
                    {isConfirmed ? (
                      <span className="flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-widest px-2.5 py-1 rounded-lg text-green-400 bg-green-500/10 border border-green-500/20">
                        <span className="w-1.5 h-1.5 rounded-full bg-green-400" />
                        Confirmed
                      </span>
                    ) : !hasTeam ? (
                      <span className="flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-widest px-2.5 py-1 rounded-lg text-yellow-500 bg-yellow-500/10 border border-yellow-500/20">
                        <span className="w-1.5 h-1.5 rounded-full bg-yellow-500" />
                        Join a Team
                      </span>
                    ) : (
                      <span className="flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-widest px-2.5 py-1 rounded-lg text-orange-400 bg-orange-500/10 border border-orange-500/20">
                        <span className="w-1.5 h-1.5 rounded-full bg-orange-400" />
                        Pending Payment
                      </span>
                    )}
                  </div>

                  {!isConfirmed && (
                    <div className={`w-full py-2.5 rounded-lg text-center text-[10px] font-bold uppercase tracking-widest ${!hasTeam ? 'bg-yellow-500/5 text-yellow-500 border border-yellow-500/10' : 'bg-zinc-800/60 text-zinc-400 border border-zinc-700/30'}`}>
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
              </motion.div>
            );
          })}
        </div>
      )}
    </div>
  );
}
