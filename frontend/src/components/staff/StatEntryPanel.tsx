import { useEffect, useMemo, useState } from 'react';
import { Plus, RotateCcw, Loader2 } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';

/**
 * Staff stat-entry panel (E.5 / #763).
 *
 * Renders one row per roster player for each team in the game; the scorer
 * picks a stat from a single dropdown and taps the +1 button on the player
 * who earned it. Each successful POST is pushed onto an undo stack so a
 * mis-tap can be reverted without leaving the page.
 *
 * Wired to existing endpoints:
 *   GET  /teams/{id}/players                    — roster
 *   GET  /public/stat-definitions?format=...    — stat picker
 *   POST /games/{gameId}/stats                  — record
 *   DELETE /games/{gameId}/stats/{id}           — undo
 */

interface Props {
  gameId: number;
  homeTeamId: number | null;
  homeTeamName: string | null;
  awayTeamId: number | null;
  awayTeamName: string | null;
  /** "7v7" | "5v5_girls_flag" — null when unknown; falls back to all stats. */
  format?: string | null;
}

interface StatDef {
  id: number;
  code: string;
  label: string;
  sportFormat: string | null;
  side: string | null;
}

interface RosterPlayer {
  id: number;
  firstName: string | null;
  lastName: string | null;
  number?: string | null;
}

interface RecordedStat {
  id: number;
  playerId: number;
  playerName: string;
  statLabel: string;
  value: number;
}

function formatToEnum(format: string | null | undefined): string | null {
  if (!format) return null;
  const normalised = format.trim().toLowerCase();
  if (normalised === '7v7') return 'SEVEN_V_SEVEN';
  if (normalised === '5v5' || normalised.includes('girls')) return 'FIVE_V_FIVE_GIRLS_FLAG';
  return null;
}

function playerLabel(p: RosterPlayer): string {
  const name = `${p.firstName ?? ''} ${p.lastName ?? ''}`.trim() || `#${p.id}`;
  return p.number ? `#${p.number} ${name}` : name;
}

export default function StatEntryPanel({
  gameId,
  homeTeamId,
  homeTeamName,
  awayTeamId,
  awayTeamName,
  format,
}: Props) {
  const { t } = useLanguage();

  const [definitions, setDefinitions] = useState<StatDef[]>([]);
  const [selectedDefId, setSelectedDefId] = useState<number | null>(null);
  const [homeRoster, setHomeRoster] = useState<RosterPlayer[]>([]);
  const [awayRoster, setAwayRoster] = useState<RosterPlayer[]>([]);
  const [loading, setLoading] = useState(true);
  const [pending, setPending] = useState<Set<number>>(new Set());
  const [recent, setRecent] = useState<RecordedStat[]>([]);
  const [toast, setToast] = useState<string | null>(null);

  const formatEnum = useMemo(() => formatToEnum(format), [format]);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    const defsUrl = formatEnum ? `?format=${formatEnum}` : '';
    Promise.all([
      api.gameStats.list(gameId).catch(() => [] as unknown[]),
      // stat-definitions catalog (added with this commit)
      fetch(`/api/public/stat-definitions${defsUrl}`).then((r) => (r.ok ? r.json() : [])),
      homeTeamId ? api.teams.getPlayers(homeTeamId).catch(() => []) : Promise.resolve([]),
      awayTeamId ? api.teams.getPlayers(awayTeamId).catch(() => []) : Promise.resolve([]),
    ]).then(([_existing, defs, home, away]) => {
      if (cancelled) return;
      const definitionList = (defs as StatDef[]) ?? [];
      setDefinitions(definitionList);
      if (definitionList.length > 0) setSelectedDefId(definitionList[0].id);
      setHomeRoster((home as RosterPlayer[]) ?? []);
      setAwayRoster((away as RosterPlayer[]) ?? []);
      setLoading(false);
    });
    return () => {
      cancelled = true;
    };
  }, [gameId, homeTeamId, awayTeamId, formatEnum]);

  function flashToast(msg: string) {
    setToast(msg);
    window.setTimeout(() => setToast(null), 1800);
  }

  async function record(player: RosterPlayer) {
    if (!selectedDefId) return;
    const def = definitions.find((d) => d.id === selectedDefId);
    if (!def) return;
    setPending((prev) => new Set(prev).add(player.id));
    try {
      const created = (await api.gameStats.record(gameId, {
        playerId: player.id,
        statDefinitionId: def.id,
        value: 1,
      })) as { id: number };
      setRecent((prev) => [
        {
          id: created.id,
          playerId: player.id,
          playerName: playerLabel(player),
          statLabel: def.label,
          value: 1,
        },
        ...prev,
      ].slice(0, 20));
      flashToast(t('staff.stats.recorded'));
    } catch (err) {
      console.warn('record stat failed', err);
      flashToast(t('staff.stats.error_record'));
    } finally {
      setPending((prev) => {
        const next = new Set(prev);
        next.delete(player.id);
        return next;
      });
    }
  }

  async function undo(stat: RecordedStat) {
    try {
      await api.gameStats.delete(gameId, stat.id);
      setRecent((prev) => prev.filter((s) => s.id !== stat.id));
      flashToast(t('staff.stats.undone'));
    } catch (err) {
      console.warn('undo stat failed', err);
      flashToast(t('staff.stats.error_undo'));
    }
  }

  if (loading) {
    return (
      <div className="flex items-center gap-2 text-zinc-400 text-sm py-8 justify-center">
        <Loader2 className="w-4 h-4 animate-spin" />
        {t('staff.stats.loading')}
      </div>
    );
  }

  if (definitions.length === 0) {
    return <p className="text-sm text-zinc-500 py-4">{t('staff.stats.no_definitions')}</p>;
  }

  return (
    <div className="space-y-4">
      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-3">
        <label className="block text-xs uppercase tracking-wider text-zinc-400 mb-1">
          {t('staff.stats.pick_stat')}
        </label>
        <select
          value={selectedDefId ?? ''}
          onChange={(e) => setSelectedDefId(Number(e.target.value))}
          className="w-full bg-zinc-950/60 border border-zinc-800 rounded-lg px-3 py-2 text-sm text-zinc-100 focus:outline-none focus:border-yellow-500"
        >
          {definitions.map((d) => (
            <option key={d.id} value={d.id}>
              {d.label} {d.side ? `(${d.side.toLowerCase()})` : ''}
            </option>
          ))}
        </select>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <RosterColumn
          teamName={homeTeamName ?? '—'}
          roster={homeRoster}
          pending={pending}
          onRecord={record}
          tEmpty={t('staff.stats.no_players')}
        />
        <RosterColumn
          teamName={awayTeamName ?? '—'}
          roster={awayRoster}
          pending={pending}
          onRecord={record}
          tEmpty={t('staff.stats.no_players')}
        />
      </div>

      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-3">
        <h3 className="text-xs uppercase tracking-wider text-zinc-400 mb-2">
          {t('staff.stats.recent')}
        </h3>
        {recent.length === 0 ? (
          <p className="text-xs text-zinc-500">{t('staff.stats.empty_recent')}</p>
        ) : (
          <ul className="space-y-1">
            {recent.map((s) => (
              <li
                key={s.id}
                className="flex items-center justify-between gap-2 text-sm text-zinc-200 py-1"
              >
                <span className="truncate">
                  +{s.value} {s.statLabel} — {s.playerName}
                </span>
                <button
                  type="button"
                  onClick={() => undo(s)}
                  className="flex items-center gap-1 text-xs text-zinc-400 hover:text-yellow-400"
                >
                  <RotateCcw className="w-3 h-3" />
                  {t('staff.stats.undo')}
                </button>
              </li>
            ))}
          </ul>
        )}
      </div>

      {toast && (
        <div className="fixed bottom-4 left-1/2 -translate-x-1/2 bg-zinc-800 text-zinc-100 text-xs px-3 py-2 rounded-lg shadow-lg z-50">
          {toast}
        </div>
      )}
    </div>
  );
}

function RosterColumn({
  teamName,
  roster,
  pending,
  onRecord,
  tEmpty,
}: {
  teamName: string;
  roster: RosterPlayer[];
  pending: Set<number>;
  onRecord: (p: RosterPlayer) => void;
  tEmpty: string;
}) {
  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-3">
      <h3 className="font-black uppercase italic tracking-tighter text-zinc-100 text-sm mb-2 truncate">
        {teamName}
      </h3>
      {roster.length === 0 ? (
        <p className="text-xs text-zinc-500">{tEmpty}</p>
      ) : (
        <ul className="space-y-1">
          {roster.map((p) => (
            <li key={p.id} className="flex items-center justify-between gap-2 py-1">
              <span className="text-sm text-zinc-200 truncate">{playerLabel(p)}</span>
              <button
                type="button"
                disabled={pending.has(p.id)}
                onClick={() => onRecord(p)}
                aria-label={`+1 ${playerLabel(p)}`}
                className="w-9 h-9 rounded-lg bg-yellow-500 hover:bg-yellow-400 disabled:opacity-40 text-zinc-950 font-bold flex items-center justify-center"
              >
                {pending.has(p.id) ? <Loader2 className="w-4 h-4 animate-spin" /> : <Plus className="w-4 h-4" />}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
