import React from 'react';
import { Users, Check, X } from 'lucide-react';
import type { EventRegistration } from '../../../types';
import type { TournamentEvent } from './EventListItem';
import { cn } from '../../../lib/utils';
import { useLanguage } from '../../../lib/LanguageContext';

interface RegistrationSectionProps {
  event: TournamentEvent;
  onUpdateRegStatus: (regId: number, status: string) => void;
  onUpdatePlayerRegStatus: (regId: number, status: string) => void;
}

export function RegistrationSection({ event, onUpdateRegStatus, onUpdatePlayerRegStatus }: RegistrationSectionProps) {
  const { t } = useLanguage();
  return (
    <>
      {/* Team Registrations Section */}
      <div>
        <div className="flex items-center gap-2.5 mb-3">
          <div className="p-1.5 bg-purple-500/10 border border-purple-500/20 rounded-lg">
            <Users className="w-3.5 h-3.5 text-purple-400" />
          </div>
          <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">{t('admin.events_reg.team_registrations')}</h5>
          <span className="text-[10px] text-zinc-600 bg-zinc-800/50 px-1.5 py-0.5 rounded">{event.registrations?.length ?? 0}</span>
        </div>
        {(!event.registrations || event.registrations.length === 0) ? (
          <p className="text-zinc-600 text-xs italic">{t('admin.events_reg.no_teams')}</p>
        ) : (
          <div className="space-y-1.5">
            {event.registrations.map((r: EventRegistration) => (
              <div key={r.id} className="flex items-center justify-between bg-zinc-900/40 border border-zinc-800/30 rounded-xl px-4 py-3 hover:border-zinc-700/40 transition-colors">
                <div className="flex items-center gap-2 flex-wrap">
                  <span className="text-white font-medium text-sm">{r.teamName}</span>
                  {r.divisionName && <span className="text-zinc-500 text-[11px]">({r.divisionName})</span>}
                  <span className={cn('px-2 py-0.5 rounded-lg text-[9px] font-bold uppercase', r.status === 'APPROVED' ? 'bg-green-500/15 text-green-400 border border-green-500/20' : r.status === 'REJECTED' ? 'bg-red-500/15 text-red-400 border border-red-500/20' : 'bg-amber-500/15 text-amber-400 border border-amber-500/20')}>{r.status}</span>
                </div>
                {r.status === 'PENDING' && (
                  <div className="flex gap-1.5">
                    <button onClick={() => onUpdateRegStatus(r.id, 'APPROVED')} className="p-1.5 bg-green-500/10 text-green-400 rounded-lg hover:bg-green-500/20 border border-green-500/15 transition-all"><Check className="w-3.5 h-3.5" /></button>
                    <button onClick={() => onUpdateRegStatus(r.id, 'REJECTED')} className="p-1.5 bg-red-500/10 text-red-400 rounded-lg hover:bg-red-500/20 border border-red-500/15 transition-all"><X className="w-3.5 h-3.5" /></button>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Player Registrations Section */}
      <div>
        <div className="flex items-center gap-2.5 mb-3">
          <div className="p-1.5 bg-cyan-500/10 border border-cyan-500/20 rounded-lg">
            <Users className="w-3.5 h-3.5 text-cyan-400" />
          </div>
          <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">{t('admin.events_reg.player_registrations')}</h5>
          <span className="text-[10px] text-zinc-600 bg-zinc-800/50 px-1.5 py-0.5 rounded">{event.playerRegistrations?.length ?? 0}</span>
        </div>
        {(!event.playerRegistrations || event.playerRegistrations.length === 0) ? (
          <p className="text-zinc-600 text-xs italic">{t('admin.events_reg.no_players')}</p>
        ) : (
          <div className="space-y-1.5">
            {event.playerRegistrations.map((r: EventRegistration) => (
              <div key={r.id} className="flex items-center justify-between bg-zinc-900/40 border border-zinc-800/30 rounded-xl px-4 py-3 hover:border-zinc-700/40 transition-colors">
                <div className="flex items-center gap-2 flex-wrap">
                  <span className="text-white font-medium text-sm">{r.userName}</span>
                  {r.packageName && <span className="text-zinc-500 text-[11px]">({r.packageName})</span>}
                  {r.divisionName && <span className="text-zinc-600 text-[11px]">· {r.divisionName}</span>}
                  <span className={cn('px-2 py-0.5 rounded-lg text-[9px] font-bold uppercase', r.status === 'APPROVED' ? 'bg-green-500/15 text-green-400 border border-green-500/20' : r.status === 'REJECTED' ? 'bg-red-500/15 text-red-400 border border-red-500/20' : 'bg-amber-500/15 text-amber-400 border border-amber-500/20')}>{r.status}</span>
                </div>
                {r.status === 'PENDING' && (
                  <div className="flex gap-1.5">
                    <button onClick={() => onUpdatePlayerRegStatus(r.id, 'APPROVED')} className="p-1.5 bg-green-500/10 text-green-400 rounded-lg hover:bg-green-500/20 border border-green-500/15 transition-all"><Check className="w-3.5 h-3.5" /></button>
                    <button onClick={() => onUpdatePlayerRegStatus(r.id, 'REJECTED')} className="p-1.5 bg-red-500/10 text-red-400 rounded-lg hover:bg-red-500/20 border border-red-500/15 transition-all"><X className="w-3.5 h-3.5" /></button>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </>
  );
}
