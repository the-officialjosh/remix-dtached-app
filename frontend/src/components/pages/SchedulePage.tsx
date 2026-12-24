import React from 'react';
import { Calendar, Clock, MapPin, Flag } from 'lucide-react';
import { motion } from 'motion/react';
import type { Game, TournamentEvent } from '../../types';
import { nextPublishedEvent } from '../../lib/utils';
import FieldMap from '../game/FieldMap';
import GameRow from '../game/GameRow';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import { OfflineBanner, PageErrorState, PageListSkeleton } from '../shared/PageStateBanner';
import LiveScoreStrip from '../shared/LiveScoreStrip';
import FieldConditionBadge from '../shared/FieldConditionBadge';
import { api } from '../../lib/api';
import { useAsyncData } from '../../hooks/useAsyncData';
import type { PublicAgendaItem, PublicScheduleGame, PublicScheduleResponse } from '../../lib/api/schedule';

interface SchedulePageProps {
  /** Legacy skeleton mode: pre-fetched games injected by the parent. */
  games?: Game[];
  tournamentType?: '7v7' | 'Flag';
  /** L.9 (#853) — parent-driven live-data loading signal (legacy mode). */
  isLoading?: boolean;
  /** L.9 (#853) — parent-driven fetch-error message (legacy mode). */
  error?: string | null;
  /** L.9 (#853) — retry callback for the legacy error state. */
  onRetry?: () => void;
  /**
   * A.4 (#726) — opt into fetch mode: SchedulePage pulls its own data from
   * {@code /api/public/events/{eventId}/schedule} and renders the
   * mobile-first grouped layout. When omitted, the component keeps its
   * original "coming soon" / parent-driven behaviour.
   */
  eventId?: number;
  publishedEvents?: TournamentEvent[];
}

/**
 * Pick the accent colour for a game status badge. Accepts any casing.
 * LIVE=green, FINAL=zinc, SCHEDULED=yellow, HALFTIME=blue, everything else=zinc.
 */
function statusClasses(status: string | undefined): string {
  const key = (status ?? '').toUpperCase();
  switch (key) {
    case 'LIVE':
      return 'bg-green-500/15 text-green-300 border-green-500/30';
    case 'HALFTIME':
      return 'bg-blue-500/15 text-blue-300 border-blue-500/30';
    case 'SCHEDULED':
      return 'bg-yellow-500/15 text-yellow-300 border-yellow-500/30';
    case 'FINAL':
    case 'COMPLETED':
      return 'bg-zinc-700/40 text-zinc-200 border-zinc-600/40';
    default:
      return 'bg-zinc-800/50 text-zinc-400 border-zinc-700/40';
  }
}

function statusKey(status: string | undefined): string {
  const k = (status ?? '').toUpperCase();
  if (k === 'LIVE') return 'schedule.status.live';
  if (k === 'FINAL' || k === 'COMPLETED') return 'schedule.status.final';
  if (k === 'SCHEDULED') return 'schedule.status.scheduled';
  if (k === 'HALFTIME') return 'schedule.status.halftime';
  return 'schedule.status.default';
}

function formatTime(iso: string, locale: string): string {
  try {
    const d = new Date(iso);
    return d.toLocaleTimeString(locale, { hour: 'numeric', minute: '2-digit' });
  } catch {
    return iso;
  }
}

function formatDayHeader(iso: string, locale: string): string {
  try {
    // date-only strings like "2026-06-27" parse as UTC midnight; build a local
    // Date so the weekday is stable across timezones.
    const [y, m, d] = iso.split('-').map(Number);
    const dt = new Date(y, (m ?? 1) - 1, d ?? 1);
    return dt.toLocaleDateString(locale, {
      weekday: 'long',
      month: 'short',
      day: 'numeric',
    });
  } catch {
    return iso;
  }
}

/**
 * Truncate free-form notes for card display (A.9 / #731). Schedule cards cap
 * the visible text at 50 chars + ellipsis so a single long note cannot blow
 * out the mobile layout; the full text remains on the game-detail page.
 */
function truncateNotes(notes: string | undefined, max = 50): string | null {
  if (!notes) return null;
  const trimmed = notes.trim();
  if (!trimmed) return null;
  return trimmed.length > max ? `${trimmed.slice(0, max)}…` : trimmed;
}

function GameCard({ game }: { game: PublicScheduleGame }) {
  const { t, language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';
  const showScore = game.status && ['LIVE', 'FINAL', 'HALFTIME', 'COMPLETED'].includes(game.status.toUpperCase());
  const notesPreview = truncateNotes(game.notes);

  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 space-y-3">
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-2 text-xs text-zinc-400">
          <Clock className="w-3.5 h-3.5 text-zinc-500" aria-hidden="true" />
          <span className="font-mono font-semibold text-zinc-200">{formatTime(game.startTime, locale)}</span>
          {game.roundLabel && (
            <span className="text-[10px] uppercase tracking-widest text-zinc-500">{game.roundLabel}</span>
          )}
          {game.gameNumber !== undefined && game.gameNumber !== null && (
            <span className="text-[10px] uppercase tracking-widest text-zinc-500">
              {t('schedule.game_number')}{game.gameNumber}
            </span>
          )}
        </div>
        <span
          className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded-full border ${statusClasses(game.status)}`}
        >
          {t(statusKey(game.status))}
        </span>
      </div>

      <div className="flex items-center justify-between gap-3">
        <div className="flex-1 flex items-center gap-2 min-w-0">
          {game.homeTeam?.logo ? (
            <img src={game.homeTeam.logo} alt="" className="w-7 h-7 rounded object-cover border border-zinc-800" />
          ) : (
            <div className="w-7 h-7 rounded bg-zinc-800 border border-zinc-700/40 shrink-0" aria-hidden="true" />
          )}
          <span className="text-sm font-bold text-white truncate">{game.homeTeam?.name ?? '—'}</span>
        </div>
        {showScore ? (
          <div className="text-sm font-mono font-black text-white tabular-nums">
            {game.homeScore ?? 0}<span className="text-zinc-600 mx-1">–</span>{game.awayScore ?? 0}
          </div>
        ) : (
          <div className="text-[10px] font-black text-zinc-600 uppercase tracking-widest">{t('schedule.vs')}</div>
        )}
        <div className="flex-1 flex items-center gap-2 min-w-0 justify-end">
          <span className="text-sm font-bold text-white truncate text-right">{game.awayTeam?.name ?? '—'}</span>
          {game.awayTeam?.logo ? (
            <img src={game.awayTeam.logo} alt="" className="w-7 h-7 rounded object-cover border border-zinc-800" />
          ) : (
            <div className="w-7 h-7 rounded bg-zinc-800 border border-zinc-700/40 shrink-0" aria-hidden="true" />
          )}
        </div>
      </div>

      <div className="flex items-center justify-between gap-3 text-[11px] text-zinc-500">
        <div className="flex items-center gap-2 min-w-0 flex-wrap">
          <div className="flex items-center gap-1.5 min-w-0">
            <MapPin className="w-3 h-3 shrink-0" aria-hidden="true" />
            {/* Mobile-first: never truncate the field name (#918). */}
            <span className="break-words">{game.field?.name ?? t('schedule.tbd_field')}</span>
          </div>
          {game.field?.condition && (
            <FieldConditionBadge condition={game.field.condition} />
          )}
        </div>
        {game.division?.name && (
          <span className="uppercase tracking-widest font-bold text-zinc-500 shrink-0">{game.division.name}</span>
        )}
      </div>
      {notesPreview && (
        <p className="text-[11px] text-zinc-400 italic leading-snug" title={game.notes}>
          <span className="uppercase tracking-widest text-zinc-600 mr-1.5">{t('schedule.notes')}</span>
          {notesPreview}
        </p>
      )}
    </div>
  );
}

function ScheduleTable({ games }: { games: PublicScheduleGame[] }) {
  const { t, language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';
  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
      <table className="w-full text-left text-sm">
        <thead className="bg-zinc-900/60 border-b border-zinc-800/50">
          <tr className="text-[10px] uppercase tracking-widest text-zinc-500 font-black">
            <th className="px-4 py-3">{t('schedule.col_time')}</th>
            <th className="px-4 py-3">{t('schedule.col_field')}</th>
            <th className="px-4 py-3">{t('schedule.col_division')}</th>
            <th className="px-4 py-3">{t('schedule.col_home')}</th>
            <th className="px-4 py-3">{t('schedule.col_away')}</th>
            <th className="px-4 py-3">{t('schedule.col_score')}</th>
            <th className="px-4 py-3">{t('schedule.col_status')}</th>
          </tr>
        </thead>
        <tbody>
          {games.map((g) => {
            const showScore = g.status && ['LIVE', 'FINAL', 'HALFTIME', 'COMPLETED'].includes(g.status.toUpperCase());
            return (
              <tr key={g.id} className="border-b border-zinc-800/40 last:border-0 text-zinc-200">
                <td className="px-4 py-3 font-mono text-zinc-100">{formatTime(g.startTime, locale)}</td>
                <td className="px-4 py-3 text-zinc-300">
                  <div className="flex items-center gap-2 flex-wrap">
                    <span>{g.field?.name ?? t('schedule.tbd_field')}</span>
                    {g.field?.condition && (
                      <FieldConditionBadge condition={g.field.condition} />
                    )}
                  </div>
                </td>
                <td className="px-4 py-3 text-zinc-400">{g.division?.name ?? '—'}</td>
                <td className="px-4 py-3 font-semibold">{g.homeTeam?.name ?? '—'}</td>
                <td className="px-4 py-3 font-semibold">{g.awayTeam?.name ?? '—'}</td>
                <td className="px-4 py-3 font-mono tabular-nums">
                  {showScore ? `${g.homeScore ?? 0} – ${g.awayScore ?? 0}` : '—'}
                </td>
                <td className="px-4 py-3">
                  <span
                    className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded-full border ${statusClasses(g.status)}`}
                  >
                    {t(statusKey(g.status))}
                  </span>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

/**
 * Non-match agenda for a day (#968) — registration, media day, 1on1 competitions.
 * Rendered as simple time + label rows (no teams), for both mobile and desktop.
 */
function AgendaList({ items }: { items: PublicAgendaItem[] }) {
  const { language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';
  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl divide-y divide-zinc-800/50">
      {items.map((it) => {
        const label = language === 'fr' && it.labelFr ? it.labelFr : it.label;
        return (
          <div key={it.id} className="flex items-center gap-3 px-4 py-3">
            <Clock className="w-3.5 h-3.5 text-zinc-500 shrink-0" aria-hidden="true" />
            <span className="font-mono font-semibold text-zinc-200 text-sm w-20 shrink-0">
              {formatTime(it.startTime, locale)}
            </span>
            <span className="text-sm font-bold text-white flex-1 min-w-0">{label}</span>
            {it.location && (
              <span className="flex items-center gap-1 text-xs text-zinc-500 shrink-0">
                <MapPin className="w-3 h-3" aria-hidden="true" />
                {it.location}
              </span>
            )}
          </div>
        );
      })}
    </div>
  );
}

/**
 * Fetch-mode body — used when {@code eventId} is supplied. Hits the public
 * schedule endpoint, groups by day, and renders mobile cards / desktop table.
 */
function FetchedSchedule({ eventId }: { eventId: number }) {
  const { t, language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';

  const { data, loading, error, refetch } = useAsyncData<PublicScheduleResponse>(
    () => api.schedule.getSchedule(eventId),
    [eventId],
  );

  if (loading && !data) {
    return (
      <div className="space-y-6">
        <PageListSkeleton rows={6} />
      </div>
    );
  }

  if (error) {
    return <PageErrorState message={error} onRetry={refetch} />;
  }

  if (!data || data.days.length === 0) {
    return (
      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center text-zinc-400">
        {t('schedule.empty')}
      </div>
    );
  }

  return (
    <div className="space-y-10">
      <LiveScoreStrip
        eventId={eventId}
        onSelectGame={(id) => {
          window.location.href = `/games/${id}`;
        }}
      />
      {data.days.map((day) => (
        <section key={day.date} className="space-y-4">
          <div className="flex items-center gap-3 px-1">
            <div className="w-1 h-6 rounded-full bg-gradient-to-b from-green-500 to-emerald-400" />
            <h3 className="text-lg font-black text-white uppercase tracking-tighter italic">
              {formatDayHeader(day.date, locale)}
            </h3>
            {day.games.length > 0 && (
              <span className="text-[10px] font-bold text-zinc-500 uppercase tracking-widest ml-auto">
                {day.games.length} {t('schedule.games_label')}
              </span>
            )}
          </div>

          {/* Non-match agenda (#968): registration, media day, 1on1 competitions… */}
          {day.agenda && day.agenda.length > 0 && <AgendaList items={day.agenda} />}

          {/* Mobile-first cards (hidden at lg+) */}
          {day.games.length > 0 && (
            <div className="space-y-3 lg:hidden">
              {day.games.map((g) => (
                <GameCard key={g.id} game={g} />
              ))}
            </div>
          )}

          {/* Desktop table */}
          {day.games.length > 0 && (
            <div className="hidden lg:block">
              <ScheduleTable games={day.games} />
            </div>
          )}
        </section>
      ))}
    </div>
  );
}

export default function SchedulePage({
  games = [],
  tournamentType = '7v7',
  isLoading,
  error,
  onRetry,
  eventId,
  publishedEvents = [],
}: SchedulePageProps) {
  const { t, language } = useLanguage();
  const flags = useFeatureFlags();
  const hasGames = flags.schedule && games.length > 0;
  const [selection, setSelection] = React.useState<string>();
  const showPicker = flags.schedule && eventId === undefined && publishedEvents.length > 0;
  const defaultId = showPicker ? nextPublishedEvent(publishedEvents)?.id : undefined;
  const selectedId = eventId ?? (selection === undefined ? defaultId : Number(selection) || undefined);

  const SKELETON_DAY1 = [
    { time: '8:00 AM', field: 'A1' },
    { time: '9:15 AM', field: 'B2' },
    { time: '10:30 AM', field: 'A1' },
    { time: '11:45 AM', field: 'C1' },
  ];
  const SKELETON_DAY2 = [
    { time: '8:30 AM', field: 'A1' },
    { time: '10:00 AM', field: 'B1' },
    { time: '12:00 PM', field: 'A1' },
  ];

  return (
    <div className="space-y-12">
      <div>
        <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('schedule.title')}</h2>
      </div>

      <OfflineBanner />

      {showPicker && (
        <label className="flex items-center gap-3 text-sm text-zinc-400">
          {t('schedule.select_event')}
          <select
            value={selectedId ?? ''}
            onChange={e => setSelection(e.target.value)}
            className="min-w-0 bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-2 text-white"
          >
            <option value="">{t('schedule.all_games')}</option>
            {publishedEvents.map(event => (
              <option key={event.id} value={event.id}>
                {language === 'fr' && event.nameFr ? event.nameFr : event.name}
              </option>
            ))}
          </select>
        </label>
      )}

      {/* A.4 fetch mode — self-contained data fetch from the public endpoint. */}
      {selectedId !== undefined ? (
        <FetchedSchedule key={selectedId} eventId={selectedId} />
      ) : (
        <>
          {error && <PageErrorState message={error} onRetry={onRetry} />}

          {isLoading && flags.schedule && games.length === 0 ? (
            <div className="space-y-6">
              <PageListSkeleton rows={6} />
            </div>
          ) : hasGames ? (
            <div className="space-y-10">
              {/* Field Map */}
              <div className="space-y-4">
                <div className="flex items-center gap-3 px-1">
                  <div className="w-1 h-6 rounded-full bg-gradient-to-b from-green-500 to-emerald-400" />
                  <h3 className="text-lg font-black text-white uppercase tracking-tighter italic">{t('schedule.field_map')}</h3>
                </div>
                <FieldMap tournamentType={tournamentType} activeField={games.find(g => g.status.toUpperCase() === 'LIVE')?.field} />
              </div>

              {/* Games */}
              <div className="space-y-4">
                <div className="flex items-center gap-3 px-1">
                  <div className="w-1 h-6 rounded-full bg-gradient-to-b from-yellow-500 to-amber-400" />
                  <h3 className="text-lg font-black text-white uppercase tracking-tighter italic">{t('schedule.upcoming')}</h3>
                  <span className="text-[9px] font-bold text-zinc-500 uppercase tracking-widest bg-zinc-800/50 px-2.5 py-0.5 rounded-full">{games.length} {t('schedule.games_label')}</span>
                </div>
                <div className="bg-zinc-900/60 border border-zinc-800 rounded-2xl overflow-hidden backdrop-blur-sm">
                  <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-green-500/30 to-transparent" />
                  {games.map((game) => (
                    <GameRow key={game.id} game={game} />
                  ))}
                </div>
              </div>
            </div>
          ) : (
            <div className="space-y-8">
              {/* Hero */}
              <motion.div
                initial={{ opacity: 0, y: 30 }}
                animate={{ opacity: 1, y: 0 }}
                className="relative overflow-hidden rounded-[2rem] border border-zinc-800"
              >
                <div className="absolute inset-0 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" />
                <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(34,197,94,0.07),_transparent_55%)]" />
                <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_left,_rgba(234,179,8,0.04),_transparent_50%)]" />
                <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-green-500/40 to-transparent" />

                <div className="absolute top-16 right-16 w-56 h-56 bg-green-500/5 rounded-full blur-[90px] animate-pulse" />
                <div className="absolute bottom-16 left-16 w-40 h-40 bg-yellow-500/4 rounded-full blur-[70px] animate-pulse" style={{ animationDelay: '2s' }} />

                <div className="relative px-8 py-16 md:px-16 md:py-24">
                  <div className="max-w-3xl mx-auto text-center space-y-8">
                    <motion.div
                      initial={{ scale: 0.8, opacity: 0 }}
                      animate={{ scale: 1, opacity: 1 }}
                      transition={{ delay: 0.2, type: 'spring', stiffness: 200 }}
                      className="relative w-24 h-24 mx-auto"
                    >
                      <div className="absolute inset-0 bg-green-500/20 rounded-3xl blur-xl animate-pulse" />
                      <div className="relative w-full h-full bg-gradient-to-br from-green-500/20 to-emerald-500/10 rounded-3xl border border-green-500/20 flex items-center justify-center backdrop-blur-sm">
                        <Calendar className="w-12 h-12 text-green-400" />
                      </div>
                    </motion.div>

                    <div className="space-y-4">
                      <motion.h2
                        initial={{ opacity: 0, y: 10 }}
                        animate={{ opacity: 1, y: 0 }}
                        transition={{ delay: 0.3 }}
                        className="text-4xl md:text-6xl font-black text-white uppercase tracking-tighter italic"
                      >
                        {t('schedule.coming_soon')}
                      </motion.h2>
                      <motion.p
                        initial={{ opacity: 0 }}
                        animate={{ opacity: 1 }}
                        transition={{ delay: 0.4 }}
                        className="text-base md:text-lg text-zinc-400 max-w-xl mx-auto leading-relaxed"
                      >
                        {t('schedule.coming_soon_desc')}
                      </motion.p>
                    </div>
                  </div>
                </div>
              </motion.div>

              {/* Event Info Row */}
              <motion.div
                initial={{ opacity: 0, y: 20 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.15 }}
                className="grid grid-cols-1 md:grid-cols-3 gap-4"
              >
                {[
                  { icon: Calendar, label: t('schedule.event_date'), value: t('schedule.date_pending'), color: 'text-green-400', bg: 'bg-green-500/10' },
                  { icon: MapPin, label: t('schedule.venue'), value: 'Montréal, QC', color: 'text-cyan-400', bg: 'bg-cyan-500/10' },
                  { icon: Flag, label: t('schedule.format'), value: t('schedule.format_detail'), color: 'text-yellow-500', bg: 'bg-yellow-500/10' },
                ].map((info, i) => (
                  <motion.div
                    key={i}
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: 0.4 + i * 0.08 }}
                    className="bg-zinc-900/40 border border-zinc-800 rounded-2xl p-5 flex items-center gap-4"
                  >
                    <div className={`w-12 h-12 ${info.bg} rounded-xl flex items-center justify-center shrink-0`}>
                      <info.icon className={`w-6 h-6 ${info.color}`} />
                    </div>
                    <div>
                      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{info.label}</p>
                      <p className="text-sm font-black text-white mt-0.5">{info.value}</p>
                    </div>
                  </motion.div>
                ))}
              </motion.div>

              {/* Two-Day Schedule Skeleton */}
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4 max-w-4xl mx-auto">
                {[{ label: t('schedule.day_one'), slots: SKELETON_DAY1 }, { label: t('schedule.day_two'), slots: SKELETON_DAY2 }].map((day, di) => (
                  <motion.div
                    key={di}
                    initial={{ opacity: 0, y: 20 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: 0.6 + di * 0.15 }}
                    className="bg-zinc-900/30 border border-zinc-800 rounded-2xl overflow-hidden"
                  >
                    <div className="px-5 py-3 bg-zinc-800/30 border-b border-zinc-800 flex items-center gap-3">
                      <Calendar className="w-4 h-4 text-green-400/50" />
                      <span className="text-xs font-black text-zinc-400 uppercase tracking-widest">{day.label}</span>
                      <span className="text-[10px] text-zinc-600 ml-auto">{day.slots.length} {t('schedule.games_label')}</span>
                    </div>
                    {day.slots.map((slot, i) => (
                      <motion.div
                        key={i}
                        initial={{ opacity: 0 }}
                        animate={{ opacity: 1 }}
                        transition={{ delay: 0.7 + di * 0.15 + i * 0.06 }}
                        className="flex items-center gap-3 px-5 py-3 border-b border-zinc-800/40 last:border-0"
                      >
                        <div className="w-14 shrink-0 flex items-center gap-1.5">
                          <Clock className="w-3 h-3 text-zinc-700" />
                          <span className="text-[10px] font-mono text-zinc-600">{slot.time}</span>
                        </div>
                        <div className="flex-1 flex items-center justify-center gap-2">
                          <div className="w-5 h-5 rounded bg-zinc-800 border border-zinc-700/30" />
                          <div className="w-16 h-2.5 bg-zinc-800 rounded" />
                          <span className="text-zinc-700 font-black text-[9px]">vs</span>
                          <div className="w-16 h-2.5 bg-zinc-800 rounded" />
                          <div className="w-5 h-5 rounded bg-zinc-800 border border-zinc-700/30" />
                        </div>
                        <span className="text-[8px] font-bold text-zinc-600 uppercase tracking-widest bg-zinc-800/60 px-2 py-0.5 rounded border border-zinc-700/20 shrink-0">{slot.field}</span>
                      </motion.div>
                    ))}
                  </motion.div>
                ))}
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
