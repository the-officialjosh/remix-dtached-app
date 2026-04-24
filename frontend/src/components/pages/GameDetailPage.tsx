import React from 'react';
import { Clock, MapPin, Flag } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { useGamePolling } from '../../hooks/useGamePolling';
import { PageErrorState, PageListSkeleton } from '../shared/PageStateBanner';
import type {
  PublicGameDetail,
  PublicGameStatusHistoryEntry,
} from '../../lib/api/game';

/**
 * Pick the accent colour for a game status badge. Accepts any casing.
 * LIVE=green, FINAL=zinc, SCHEDULED=yellow, HALFTIME=blue, everything else=zinc.
 *
 * Shared visual contract with SchedulePage (A.4 / #726) — keep the palettes
 * in sync.
 */
export function gameStatusClasses(status: string | undefined): string {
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

export function gameStatusTranslationKey(status: string | undefined): string {
  const k = (status ?? '').toUpperCase();
  if (k === 'LIVE') return 'schedule.status.live';
  if (k === 'FINAL' || k === 'COMPLETED') return 'schedule.status.final';
  if (k === 'SCHEDULED') return 'schedule.status.scheduled';
  if (k === 'HALFTIME') return 'schedule.status.halftime';
  return 'schedule.status.default';
}

interface GameDetailPageProps {
  gameId: number;
}

function formatDateTime(iso: string | undefined, locale: string): string {
  if (!iso) return '—';
  try {
    const d = new Date(iso);
    return d.toLocaleString(locale, {
      weekday: 'short',
      month: 'short',
      day: 'numeric',
      hour: 'numeric',
      minute: '2-digit',
    });
  } catch {
    return iso;
  }
}

function showScore(status: string | undefined): boolean {
  const key = (status ?? '').toUpperCase();
  return ['LIVE', 'FINAL', 'HALFTIME', 'COMPLETED'].includes(key);
}

/**
 * Public game detail page (A.7 / #729). Mobile-first glass-morphism layout
 * surfacing matchup header, score, metadata, and the status-transition
 * timeline.
 *
 * TODO(A.7-followup): countdown timer to kickoff, roster tabs, share
 * buttons, play-by-play, SSE live subscription, stream-slot placeholder.
 */
export default function GameDetailPage({ gameId }: GameDetailPageProps) {
  const { t, language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';

  const { game: data, loading, error } = useGamePolling(gameId);

  if (loading && !data) {
    return (
      <div className="space-y-6" aria-busy="true" aria-live="polite">
        <p className="sr-only">{t('game.detail.loading')}</p>
        <PageListSkeleton rows={4} />
      </div>
    );
  }

  if (error && !data) {
    return <PageErrorState message={error} onRetry={() => window.location.reload()} />;
  }

  if (!data) {
    return (
      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center text-zinc-400">
        {t('game.detail.not_found')}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <GameDetailHeader data={data} locale={locale} />
      <GameDetailMetadata data={data} locale={locale} />
      <StatusTimelineCard
        entries={data.statusHistory ?? []}
        locale={locale}
        variant="public"
      />
    </div>
  );
}

interface HeaderProps {
  data: PublicGameDetail;
  locale: string;
}

export function GameDetailHeader({ data, locale }: HeaderProps) {
  const { t } = useLanguage();
  const live = showScore(data.status);

  return (
    <section
      aria-labelledby="game-detail-heading"
      className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5"
    >
      <div className="flex items-center justify-between gap-3">
        <span className="text-[10px] font-bold uppercase tracking-widest text-zinc-500">
          {data.type ?? '7v7'}
        </span>
        <span
          className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded-full border inline-flex items-center gap-1.5 ${gameStatusClasses(data.status)}`}
        >
          {(data.status ?? '').toUpperCase() === 'LIVE' && (
            <span
              aria-hidden="true"
              className="w-1.5 h-1.5 rounded-full bg-green-400 animate-pulse"
            />
          )}
          {t(gameStatusTranslationKey(data.status))}
        </span>
      </div>

      <h1
        id="game-detail-heading"
        className="text-2xl md:text-4xl font-black text-white uppercase tracking-tighter italic text-center leading-tight"
      >
        <span>{data.homeTeam ?? '—'}</span>
        <span className="text-zinc-600 mx-3">{t('game.detail.vs')}</span>
        <span>{data.awayTeam ?? '—'}</span>
      </h1>

      {live ? (
        <div className="flex items-center justify-center gap-4 text-5xl md:text-6xl font-black text-white font-mono tabular-nums">
          <span>{data.homeScore ?? 0}</span>
          <span className="text-zinc-600">–</span>
          <span>{data.awayScore ?? 0}</span>
        </div>
      ) : (
        <div className="text-center text-sm text-zinc-400 font-mono">
          {formatDateTime(data.startTime, locale)}
        </div>
      )}
    </section>
  );
}

interface MetaProps {
  data: Pick<
    PublicGameDetail,
    'startTime' | 'field' | 'status'
  > & {
    roundLabel?: string;
    gameNumber?: number;
    divisionName?: string;
  };
  locale: string;
}

export function GameDetailMetadata({ data, locale }: MetaProps) {
  const { t } = useLanguage();
  return (
    <section
      aria-label={t('game.detail.status')}
      className="grid grid-cols-1 sm:grid-cols-2 gap-3"
    >
      <MetaItem
        icon={<Clock className="w-4 h-4" aria-hidden="true" />}
        label={t('game.detail.kickoff')}
        value={formatDateTime(data.startTime, locale)}
      />
      <MetaItem
        icon={<MapPin className="w-4 h-4" aria-hidden="true" />}
        label={t('game.detail.field')}
        value={data.field ?? '—'}
      />
      {data.roundLabel && (
        <MetaItem
          icon={<Flag className="w-4 h-4" aria-hidden="true" />}
          label={t('game.detail.round')}
          value={data.roundLabel}
        />
      )}
      {data.divisionName && (
        <MetaItem
          icon={<Flag className="w-4 h-4" aria-hidden="true" />}
          label={t('game.detail.division')}
          value={data.divisionName}
        />
      )}
      {data.gameNumber !== undefined && data.gameNumber !== null && (
        <MetaItem
          icon={<Flag className="w-4 h-4" aria-hidden="true" />}
          label={t('game.detail.game_number')}
          value={String(data.gameNumber)}
        />
      )}
    </section>
  );
}

function MetaItem({
  icon,
  label,
  value,
}: {
  icon: React.ReactNode;
  label: string;
  value: string;
}) {
  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 flex items-center gap-3">
      <div className="w-9 h-9 rounded-lg bg-zinc-800/70 border border-zinc-700/40 flex items-center justify-center text-zinc-300 shrink-0">
        {icon}
      </div>
      <div className="min-w-0">
        <p className="text-[10px] uppercase tracking-widest font-bold text-zinc-500">
          {label}
        </p>
        <p className="text-sm font-semibold text-white truncate">{value}</p>
      </div>
    </div>
  );
}

interface TimelineProps {
  entries: Array<PublicGameStatusHistoryEntry & { changedByUserId?: number }>;
  locale: string;
  /**
   * {@code admin} variant shows the {@code changedByUserId} fallback label
   * when a name cannot be resolved. {@code public} variant hides the id.
   */
  variant: 'public' | 'admin';
}

export function StatusTimelineCard({ entries, locale, variant }: TimelineProps) {
  const { t } = useLanguage();
  return (
    <section
      aria-labelledby="game-timeline-heading"
      className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 space-y-4"
    >
      <h2
        id="game-timeline-heading"
        className="text-lg font-black text-white uppercase tracking-tighter italic"
      >
        {t('game.detail.timeline_title')}
      </h2>
      {entries.length === 0 ? (
        <p className="text-sm text-zinc-500">{t('game.detail.timeline_empty')}</p>
      ) : (
        <ol className="space-y-3">
          {entries.map((entry) => {
            const actor =
              entry.changedByName ??
              (variant === 'admin' && entry.changedByUserId
                ? `${t('game.detail.user_id_fallback')} #${entry.changedByUserId}`
                : t('game.detail.system_actor'));
            return (
              <li
                key={entry.id}
                className="border-l-2 border-zinc-700/50 pl-4 py-1"
              >
                <div className="flex items-center gap-2 text-sm">
                  {entry.from && (
                    <>
                      <span
                        className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded-full border ${gameStatusClasses(entry.from)}`}
                      >
                        {t(gameStatusTranslationKey(entry.from))}
                      </span>
                      <span className="text-zinc-600">→</span>
                    </>
                  )}
                  <span
                    className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded-full border ${gameStatusClasses(entry.to)}`}
                  >
                    {t(gameStatusTranslationKey(entry.to))}
                  </span>
                </div>
                <div className="mt-1 text-xs text-zinc-500 font-mono">
                  {formatDateTime(entry.changedAt, locale)}
                </div>
                <div className="mt-1 text-xs text-zinc-400">
                  <span className="font-semibold">{t('game.detail.timeline_changed_by')}:</span>{' '}
                  {actor}
                </div>
                {entry.reason && (
                  <div className="mt-1 text-xs text-zinc-400">
                    <span className="font-semibold">{t('game.detail.timeline_reason')}:</span>{' '}
                    {entry.reason}
                  </div>
                )}
              </li>
            );
          })}
        </ol>
      )}
    </section>
  );
}
