import { useEffect, useState, useCallback } from 'react';
import { motion } from 'motion/react';
import { Users } from 'lucide-react';
import { api } from '../../lib/api';
import type {
  PublicStandingsResponse,
  DivisionStandings,
  StandingsRow,
} from '../../lib/api/standings';
import type { TournamentEvent } from '../../types';
import { useLanguage } from '../../lib/LanguageContext';
import { LoadingSpinner } from '../shared/LoadingSpinner';
import { OfflineBanner, PageErrorState } from '../shared/PageStateBanner';

interface StandingsPageProps {
  /** Optional event to render. Undefined = backend picks the most recently
   *  published event. */
  eventId?: number;
  /** Fired when a standings row is clicked. Receives the team id. */
  onTeamClick?: (teamId: number) => void;
}

interface ApiErrorLike {
  status?: number;
}

/**
 * Public standings page. Self-fetches live data from
 * {@code /api/public/standings} and renders a per-division table.
 *
 * <p>Falls back to the existing {@code standings.coming_soon} placeholder
 * when the backend reports {@code no_published_event} (HTTP 404). Issue #748.
 */
export default function StandingsPage({ eventId, onTeamClick }: StandingsPageProps) {
  const { t } = useLanguage();

  const [selectedEventId, setSelectedEventId] = useState<number | undefined>(eventId);
  const [standings, setStandings] = useState<PublicStandingsResponse | null>(null);
  const [events, setEvents] = useState<TournamentEvent[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [notPublished, setNotPublished] = useState<boolean>(false);

  const loadStandings = useCallback(async (id?: number) => {
    setLoading(true);
    setError(null);
    setNotPublished(false);
    try {
      const res = await api.standings.getStandings(id);
      setStandings(res);
    } catch (e) {
      const err = e as ApiErrorLike;
      if (err.status === 404) {
        setStandings(null);
        setNotPublished(true);
      } else {
        setStandings(null);
        setError(t('standings.error_load'));
      }
    } finally {
      setLoading(false);
    }
  }, [t]);

  // Initial + on-change fetch.
  useEffect(() => {
    void loadStandings(selectedEventId);
  }, [selectedEventId, loadStandings]);

  // Pre-populate event dropdown.
  useEffect(() => {
    let active = true;
    api.events.getPublished()
      .then((list) => {
        if (active && Array.isArray(list)) setEvents(list as TournamentEvent[]);
      })
      .catch(() => {
        // Non-fatal: dropdown just won't render.
      });
    return () => { active = false; };
  }, []);

  return (
    <div className="space-y-8">
      <OfflineBanner />
      <div>
        <h2 className="text-3xl lg:text-5xl font-black text-white tracking-tighter italic uppercase mb-2">
          {t('standings.title')}
        </h2>
        <p className="text-zinc-500 font-medium">{t('standings.subtitle')}</p>
      </div>

      {events.length > 1 && (
        <div className="flex items-center gap-3">
          <label
            htmlFor="standings-event-select"
            className="text-xs font-black uppercase tracking-widest text-zinc-400"
          >
            {t('standings.select_event')}
          </label>
          <select
            id="standings-event-select"
            data-testid="standings-event-select"
            value={selectedEventId ?? standings?.eventId ?? ''}
            onChange={(e) => {
              const val = e.target.value;
              setSelectedEventId(val ? Number(val) : undefined);
            }}
            className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl px-4 py-2 text-sm text-white focus:outline-none focus:border-cyan-500/40"
          >
            {events.map((ev) => (
              <option key={ev.id} value={ev.id}>{ev.name}</option>
            ))}
          </select>
        </div>
      )}

      {loading && (
        <div className="flex items-center gap-3 text-zinc-400 text-sm" role="status">
          <LoadingSpinner size="sm" />
          <span>{t('standings.loading')}</span>
        </div>
      )}

      {!loading && error && (
        <PageErrorState message={error} onRetry={() => void loadStandings(selectedEventId)} />
      )}

      {!loading && !error && notPublished && <ComingSoon t={t} />}

      {!loading && !error && !notPublished && standings && (
        <StandingsContent
          response={standings}
          onTeamClick={onTeamClick}
          emptyLabel={t('standings.no_standings_yet')}
          noDivisionLabel={t('standings.no_division')}
          t={t}
        />
      )}
    </div>
  );
}

function ComingSoon({ t }: { t: (k: string) => string }) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      className="relative overflow-hidden rounded-[2rem] border border-zinc-800 bg-zinc-900/40 backdrop-blur-sm"
    >
      <div className="absolute inset-0 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" />
      <div className="relative px-6 py-10 md:px-16 md:py-20 text-center space-y-6">
        <div className="relative w-20 h-20 mx-auto">
          <div className="absolute inset-0 bg-cyan-500/20 rounded-3xl blur-xl animate-pulse" />
          <div className="relative w-full h-full bg-gradient-to-br from-cyan-500/20 to-blue-500/10 rounded-3xl border border-cyan-500/20 flex items-center justify-center">
            <Users className="w-10 h-10 text-cyan-400" />
          </div>
        </div>
        <h3 className="text-3xl md:text-5xl font-black text-white uppercase tracking-tighter italic">
          {t('standings.coming_soon')}
        </h3>
        <p className="text-base md:text-lg text-zinc-400 max-w-xl mx-auto leading-relaxed">
          {t('standings.coming_soon_desc')}
        </p>
      </div>
    </motion.div>
  );
}

interface StandingsContentProps {
  response: PublicStandingsResponse;
  onTeamClick?: (teamId: number) => void;
  emptyLabel: string;
  noDivisionLabel: string;
  t: (k: string) => string;
}

function StandingsContent({ response, onTeamClick, emptyLabel, noDivisionLabel, t }: StandingsContentProps) {
  const divisions = response.divisions ?? [];
  const hasAnyRows = divisions.some((d) => d.entries.length > 0);

  return (
    <div className="space-y-6">
      <div>
        <h3 className="text-2xl md:text-3xl font-black text-white uppercase tracking-tighter italic">
          {response.eventName}
        </h3>
      </div>

      {!hasAnyRows && (
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-8 text-center text-zinc-400 text-sm">
          {emptyLabel}
        </div>
      )}

      {hasAnyRows && (
        <div className="space-y-6">
          {divisions.map((div, i) => (
            <DivisionTable
              key={div.divisionId ?? `no-div-${i}`}
              division={div}
              onTeamClick={onTeamClick}
              noDivisionLabel={noDivisionLabel}
              t={t}
            />
          ))}
        </div>
      )}
    </div>
  );
}

interface DivisionTableProps {
  division: DivisionStandings;
  onTeamClick?: (teamId: number) => void;
  noDivisionLabel: string;
  t: (k: string) => string;
}

function DivisionTable({ division, onTeamClick, noDivisionLabel, t }: DivisionTableProps) {
  if (division.entries.length === 0) return null;

  const title = division.divisionName ?? noDivisionLabel;

  return (
    <section
      aria-label={title}
      className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden"
    >
      <div className="px-5 py-4 border-b border-zinc-800/70 flex items-center gap-3">
        <span className="text-sm font-black text-white uppercase tracking-widest">{title}</span>
      </div>
      {/*
        L.3 / #826 — mobile standings horizontally scroll with the team
        cell pinned via `sticky left-0` so the row identity stays visible
        as the user pans through GP/W/L/T/PF/PA/PD/PTS/PCT on a 360 px
        viewport. The min-w forces overflow on phones; on lg+ the table
        is wide enough to render without scroll.
      */}
      <div className="overflow-x-auto">
        <table className="w-full text-left min-w-[640px]">
          <thead>
            <tr className="text-[10px] font-black text-zinc-500 uppercase tracking-widest">
              <th scope="col" className="px-4 py-3 w-10 sticky left-0 bg-zinc-900/95 backdrop-blur-sm z-10">#</th>
              <th scope="col" className="px-2 py-3 sticky left-10 bg-zinc-900/95 backdrop-blur-sm z-10">{t('standings.col_team')}</th>
              <th scope="col" className="px-2 py-3 w-12 text-center">{t('standings.col_gp')}</th>
              <th scope="col" className="px-2 py-3 w-10 text-center">{t('standings.col_w')}</th>
              <th scope="col" className="px-2 py-3 w-10 text-center">{t('standings.col_l')}</th>
              <th scope="col" className="px-2 py-3 w-10 text-center">{t('standings.col_t')}</th>
              <th scope="col" className="px-2 py-3 w-14 text-center">{t('standings.col_pf')}</th>
              <th scope="col" className="px-2 py-3 w-14 text-center">{t('standings.col_pa')}</th>
              <th scope="col" className="px-2 py-3 w-14 text-center">{t('standings.col_pd')}</th>
              <th scope="col" className="px-2 py-3 w-14 text-center">{t('standings.col_pts')}</th>
              <th scope="col" className="px-2 py-3 w-16 text-center">{t('standings.col_pct')}</th>
            </tr>
          </thead>
          <tbody>
            {division.entries.map((row) => (
              <StandingsRowItem
                key={row.teamId}
                row={row}
                onTeamClick={onTeamClick}
              />
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

interface StandingsRowItemProps {
  row: StandingsRow;
  onTeamClick?: (teamId: number) => void;
}

function StandingsRowItem({ row, onTeamClick }: StandingsRowItemProps) {
  const clickable = Boolean(onTeamClick);
  const pct = formatPct(row.winPct);

  return (
    <tr
      className={`group border-t border-zinc-800/40 text-sm text-zinc-200 ${clickable ? 'cursor-pointer hover:bg-zinc-800/30' : ''}`}
      onClick={clickable ? () => onTeamClick?.(row.teamId) : undefined}
      data-testid={`standings-row-${row.teamId}`}
    >
      <td className="px-4 py-3 font-black text-zinc-400 w-10 sticky left-0 bg-zinc-900/95 backdrop-blur-sm group-hover:bg-zinc-800/95 z-10">{row.rank}</td>
      <td className="px-2 py-3 font-semibold text-white sticky left-10 bg-zinc-900/95 backdrop-blur-sm group-hover:bg-zinc-800/95 z-10 min-h-[44px]">{row.teamName}</td>
      <td className="px-2 py-3 text-center">{row.gamesPlayed}</td>
      <td className="px-2 py-3 text-center">{row.wins}</td>
      <td className="px-2 py-3 text-center">{row.losses}</td>
      <td className="px-2 py-3 text-center">{row.ties}</td>
      <td className="px-2 py-3 text-center">{row.pointsFor}</td>
      <td className="px-2 py-3 text-center">{row.pointsAgainst}</td>
      <td className="px-2 py-3 text-center">{formatDiff(row.pointsDifferential)}</td>
      <td className="px-2 py-3 text-center font-black text-white">{row.tournamentPoints}</td>
      <td className="px-2 py-3 text-center">{pct}</td>
    </tr>
  );
}

function formatDiff(v: number): string {
  if (v > 0) return `+${v}`;
  return String(v);
}

function formatPct(raw: string | number): string {
  const n = typeof raw === 'string' ? Number(raw) : raw;
  if (!Number.isFinite(n)) return '—';
  return `${(n * 100).toFixed(1)}%`;
}
