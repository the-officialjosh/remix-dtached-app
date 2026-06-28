import { useCallback, useEffect, useState } from 'react';
import { Trophy } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { PublicScheduleGame } from '../../../lib/api/schedule';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';

interface ScoreRow { home: string; away: string; saving: boolean; saved: boolean; }

/**
 * Admin score entry for an event's games (#974). Lists every game with home/away
 * inputs; "Final" posts the score + marks the game FINAL, which recomputes the
 * standings. Reachable from the admin Schedule tab.
 */
export default function GameScoresEditor({ eventId }: { eventId: number }) {
  const { t, language } = useLanguage();
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';
  const [games, setGames] = useState<PublicScheduleGame[]>([]);
  const [rows, setRows] = useState<Record<number, ScoreRow>>({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await api.schedule.getSchedule(eventId);
      const flat = (data.days || []).flatMap((d) => d.games || []);
      flat.sort((a, b) => (a.startTime || '').localeCompare(b.startTime || ''));
      setGames(flat);
      const r: Record<number, ScoreRow> = {};
      flat.forEach((g) => {
        r[g.id] = {
          home: String(g.homeScore ?? ''),
          away: String(g.awayScore ?? ''),
          saving: false,
          saved: false,
        };
      });
      setRows(r);
    } catch (e) {
      setError((e as Error).message || t('admin.scores.error_load'));
    } finally {
      setLoading(false);
    }
  }, [eventId, t]);

  useEffect(() => { load(); }, [load]);

  const update = (id: number, patch: Partial<ScoreRow>) =>
    setRows((prev) => ({ ...prev, [id]: { ...prev[id], ...patch } }));

  const saveFinal = async (g: PublicScheduleGame) => {
    const row = rows[g.id];
    const home = parseInt(row.home, 10);
    const away = parseInt(row.away, 10);
    if (Number.isNaN(home) || Number.isNaN(away)) {
      setError(t('admin.scores.error_numbers'));
      return;
    }
    update(g.id, { saving: true, saved: false });
    setError(null);
    try {
      await api.adminGames.score(g.id, { homeScore: home, awayScore: away, status: 'FINAL' });
      update(g.id, { saving: false, saved: true });
    } catch (e) {
      update(g.id, { saving: false });
      setError((e as Error).message || t('admin.scores.error_save'));
    }
  };

  const fmtTime = (iso: string) => {
    try { return new Date(iso).toLocaleTimeString(locale, { hour: 'numeric', minute: '2-digit' }); }
    catch { return iso; }
  };

  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 space-y-3">
      <div className="flex items-center gap-2">
        <Trophy className="w-4 h-4 text-yellow-500" />
        <h3 className="text-sm font-black uppercase tracking-tighter text-white">{t('admin.scores.title')}</h3>
      </div>
      <p className="text-xs text-zinc-500">{t('admin.scores.subtitle')}</p>

      {loading ? (
        <LoadingSpinner size="sm" />
      ) : games.length === 0 ? (
        <p className="text-xs text-zinc-500">{t('admin.scores.no_games')}</p>
      ) : (
        <div className="space-y-2">
          {games.map((g) => {
            const row = rows[g.id];
            if (!row) return null;
            const isFinal = (g.status || '').toUpperCase() === 'FINAL';
            return (
              <div
                key={g.id}
                className="grid grid-cols-1 lg:grid-cols-12 gap-2 items-center p-3 rounded-xl bg-zinc-950/60 border border-zinc-800/50"
              >
                <div className="lg:col-span-3 text-xs text-zinc-400">
                  {fmtTime(g.startTime)} · {g.field?.name ?? '—'}{g.division?.name ? ` · ${g.division.name}` : ''}
                </div>
                <div className="lg:col-span-3 text-sm font-bold text-white truncate">{g.homeTeam?.name ?? '—'}</div>
                <input
                  type="number" min={0} aria-label={t('admin.scores.home')} value={row.home}
                  onChange={(e) => update(g.id, { home: e.target.value, saved: false })}
                  className="lg:col-span-1 w-full bg-zinc-900 border border-zinc-800 rounded-lg px-2 py-1.5 text-sm text-white text-center"
                />
                <div className="lg:col-span-1 text-center text-xs text-zinc-600 uppercase">{t('admin.scores.vs')}</div>
                <input
                  type="number" min={0} aria-label={t('admin.scores.away')} value={row.away}
                  onChange={(e) => update(g.id, { away: e.target.value, saved: false })}
                  className="lg:col-span-1 w-full bg-zinc-900 border border-zinc-800 rounded-lg px-2 py-1.5 text-sm text-white text-center"
                />
                <div className="lg:col-span-2 text-sm font-bold text-white truncate text-right">{g.awayTeam?.name ?? '—'}</div>
                <div className="lg:col-span-1 flex justify-end">
                  <button
                    type="button" onClick={() => saveFinal(g)} disabled={row.saving}
                    className="px-3 py-1.5 rounded-lg bg-yellow-500 hover:bg-yellow-400 text-xs font-black uppercase text-zinc-950 disabled:opacity-40"
                  >
                    {row.saving ? '…' : row.saved ? t('admin.scores.saved') : isFinal ? t('admin.scores.update') : t('admin.scores.final')}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
      {error && <ErrorBanner message={error} />}
    </div>
  );
}
