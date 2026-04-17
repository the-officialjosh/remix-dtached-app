import React from 'react';
import { motion } from 'motion/react';
import { Calendar, MapPin, ChevronDown } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import type { Division, Field, EventPackage, EventRegistration } from '../../../types';
import { cn } from '../../../lib/utils';

export interface TournamentEvent {
  id: number; name: string; nameFr?: string; description?: string; descriptionFr?: string; location?: string; address?: string;
  city?: string; provinceState?: string; startDate: string; endDate: string;
  registrationDeadline?: string; format: string; status: string; maxTeams?: number;
  bannerUrl?: string; createdAt: string; eventType?: string;
  divisions?: Division[]; fields?: Field[]; packages?: EventPackage[]; registrations?: EventRegistration[]; playerRegistrations?: EventRegistration[]; registeredTeams?: number; registeredPlayers?: number;
}

interface EventListItemProps {
  event: TournamentEvent;
  expanded: boolean;
  onToggle: () => void;
  statusColors: Record<string, string>;
  typeIcons: Record<string, LucideIcon>;
}

export function EventListItem({ event, expanded, onToggle, statusColors, typeIcons }: EventListItemProps) {
  const Icon = typeIcons[event.eventType || 'TOURNAMENT'];

  return (
    <button onClick={onToggle} className="w-full flex items-center gap-4 p-4 md:p-5 text-left hover:bg-zinc-800/20 transition-all group">
      {event.bannerUrl ? (
        <div className="w-12 h-12 rounded-xl overflow-hidden border border-zinc-700/50 shrink-0">
          <img src={event.bannerUrl} alt="" className="w-full h-full object-cover" />
        </div>
      ) : (
        <div className="w-12 h-12 rounded-xl bg-pink-500/8 border border-pink-500/15 flex items-center justify-center shrink-0">
          {Icon && <Icon className="w-5 h-5 text-pink-400" />}
        </div>
      )}
      <div className="flex-1 min-w-0">
        <div className="flex items-center gap-2.5 flex-wrap">
          <h4 className="text-white font-bold text-sm truncate">{event.name}</h4>
          <span className={cn('px-2 py-0.5 rounded-md text-[8px] font-black uppercase tracking-wider shrink-0', statusColors[event.status] || 'bg-zinc-700 text-zinc-300')}>{event.status.replace(/_/g, ' ')}</span>
        </div>
        <div className="flex items-center gap-2 text-[11px] text-zinc-500 mt-1">
          <span className="flex items-center gap-1"><Calendar className="w-3 h-3 text-zinc-600" /> {event.startDate}</span>
          <span className="text-zinc-700">&mdash;</span>
          <span>{event.endDate}</span>
          {event.city && <><span className="text-zinc-700">|</span><span className="flex items-center gap-1"><MapPin className="w-3 h-3 text-zinc-600" /> {event.city}</span></>}
        </div>
      </div>
      <div className="flex items-center gap-3 shrink-0">
        <div className="hidden md:flex items-center gap-2 text-[10px] text-zinc-600">
          <span>{event.format}</span>
          {event.eventType && <><span>&middot;</span><span>{event.eventType}</span></>}
        </div>
        <motion.div
          animate={{ rotate: expanded ? 180 : 0 }}
          transition={{ duration: 0.2 }}
          className="w-7 h-7 rounded-lg bg-zinc-800/50 flex items-center justify-center group-hover:bg-zinc-700/50 transition-colors"
        >
          <ChevronDown className="w-4 h-4 text-zinc-500" />
        </motion.div>
      </div>
    </button>
  );
}
