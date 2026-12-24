import { isPresent } from '../../../lib/utils';
import React from 'react';
import { Calendar, MapPin, DollarSign, ChevronRight } from 'lucide-react';
import type { Division, EventPackage } from '../../../types';
import { StatusIndicator } from './StatusIndicator';

interface Event {
  id: number; name: string; nameFr?: string;
  description?: string; descriptionFr?: string;
  location?: string; city?: string; provinceState?: string;
  startDate: string; endDate: string;
  registrationDeadline?: string; format: string; status: string;
  maxTeams?: number; bannerUrl?: string;
  registeredTeams?: number; eventType?: string;
  requiredFields?: string; divisions?: Division[]; packages?: EventPackage[];
}

interface EventCardProps {
  event: Event;
  regStatus: 'open' | 'closing_soon' | 'closed';
  eventName: string;
  eventDesc?: string;
  formatDate: (d: string) => string;
  onClick: () => void;
  getEventIcon: (name: string, eventType?: string) => React.ElementType;
  t: (key: string) => string;
}

/** Glass-morphism event card */
export function EventCard({
  event, regStatus, eventName, eventDesc, formatDate, onClick, getEventIcon, t,
}: EventCardProps) {
  const Icon = getEventIcon(event.name, event.eventType);

  return (
    <button
      onClick={onClick}
      className="group w-full text-left bg-content-heading/[0.03] backdrop-blur-xl border border-white/[0.06] rounded-2xl overflow-hidden hover:border-yellow-500/20 transition-all duration-300 hover:shadow-[0_8px_40px_-12px_rgba(234,179,8,0.12)]"
    >
      {/* Card banner */}
      <div className="preserve-overlay relative h-40 sm:h-44 overflow-hidden">
        {(() => {
          const bannerSrc = event.bannerUrl || '/tournoi.png';
          return (
            <>
              <img
                src={bannerSrc}
                alt={event.name}
                className="absolute inset-0 w-full h-full object-cover transition-transform duration-500 group-hover:scale-105"
              />
              <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/20 to-transparent" />
            </>
          );
        })()}

        {/* Status indicator — top left */}
        <div className="absolute top-3 left-3">
          <StatusIndicator status={regStatus} t={t} size="sm" />
        </div>

        {/* Price — top right (from packages) */}
        {(() => {
          const pkgs = event.packages || [];
          const minPrice = pkgs.length > 0 ? Math.min(...pkgs.map(p => (p.priceCents || 0) / 100)) : undefined;
          return isPresent(minPrice) && minPrice > 0 ? (
            <div className="absolute top-3 right-3 bg-black/50 backdrop-blur-md rounded-lg px-2.5 py-1 flex items-center gap-1">
              <DollarSign className="w-3 h-3 text-yellow-500" />
              <span className="text-yellow-500 text-xs font-black">{minPrice}</span>
            </div>
          ) : null;
        })()}

        {/* Event name on banner */}
        <div className="absolute bottom-3 left-3 right-3">
          <h3 className="text-lg sm:text-xl font-black text-white uppercase italic tracking-tight leading-[1.05]">
            {eventName}
          </h3>
        </div>
      </div>

      {/* Card body */}
      <div className="p-4 space-y-3">
        {/* Description (truncated) */}
        {eventDesc && (
          <p className="text-zinc-500 text-xs leading-relaxed line-clamp-2">{eventDesc}</p>
        )}

        {/* Meta info */}
        <div className="space-y-1.5">
          <div className="flex items-center gap-2 text-xs text-zinc-400">
            <Calendar className="w-3.5 h-3.5 text-yellow-500/60 shrink-0" />
            <span>{formatDate(event.startDate)} — {formatDate(event.endDate)}</span>
          </div>
          {event.city && (
            <div className="flex items-center gap-2 text-xs text-zinc-400">
              <MapPin className="w-3.5 h-3.5 text-yellow-500/60 shrink-0" />
              <span>{event.city}{event.provinceState ? `, ${event.provinceState}` : ''}</span>
            </div>
          )}
        </div>

        {/* Divisions inline */}
        {event.divisions && event.divisions.length > 0 && (
          <div className="flex flex-wrap gap-1.5">
            {event.divisions.slice(0, 3).map((d: Division) => (
              <span
                key={d.id}
                className="text-[10px] text-zinc-400 font-semibold bg-content-heading/[0.05] rounded-lg px-2 py-0.5"
              >
                {d.name}
              </span>
            ))}
            {event.divisions.length > 3 && (
              <span className="text-[10px] text-zinc-500 font-semibold bg-content-heading/[0.05] rounded-lg px-2 py-0.5">
                +{event.divisions.length - 3}
              </span>
            )}
          </div>
        )}

        {/* CTA bar */}
        <div className="flex items-center justify-between pt-1">
          <span className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">
            {event.eventType || 'EVENT'}
          </span>
          <span className="flex items-center gap-1 text-yellow-500 text-xs font-bold group-hover:gap-2 transition-all">
            {t('events.view_details')} <ChevronRight className="w-3.5 h-3.5" />
          </span>
        </div>
      </div>
    </button>
  );
}
