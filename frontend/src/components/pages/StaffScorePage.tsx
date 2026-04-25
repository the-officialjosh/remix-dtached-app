import React, { useEffect, useRef, useState } from 'react';
import { motion } from 'motion/react';
import { Radio, WifiOff, CheckCircle, AlertTriangle } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { api } from '../../lib/api';
import type { StaffScorePayload } from '../../lib/api/admin';
import { LoadingSpinner } from '../shared/LoadingSpinner';
import { ErrorBanner } from '../shared/ErrorBanner';
import StatEntryPanel from '../staff/StatEntryPanel';
import type { PublicGame } from '../../types';

/**
 * Staff live-scoring portal (plan C.1 / #737).
 *
 * Subscribes to the C.14 SSE stream so two co-scorers see each other's
 * edits without refresh, and posts through the C.2 endpoint with a
 * per-submission idempotency key so double-tap / offline-retry never
 * double-applies the same score.
 */

interface StaffScorePageProps {
  gameId: number;
}

type Status = NonNullable<StaffScorePayload['status']>;

const STATUS_VALUES: Status[] = [
  'SCHEDULED',
  'LIVE',
  'HALFTIME',
  'FINAL',
  'POSTPONED',
  'CANCELLED',
  'FORFEIT',
  'NO_CONTEST',
];

type StreamState = 'connecting' | 'open' | 'closed';

// SSE `snapshot` and `update` events both carry PublicGameResponse JSON.
const STREAM_EVENTS = ['snapshot', 'update'] as const;

function newIdempotencyKey(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  // Fallback for older browsers / jsdom test environments.
  return `score-${Date.now()}-${Math.random().toString(36).slice(2)}`;
}

export default function StaffScorePage({ gameId }: StaffScorePageProps) {
  const { t } = useLanguage();
  const [game, setGame] = useState<PublicGame | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [streamState, setStreamState] = useState<StreamState>('connecting');

  // Form state — initialised from `game` once it loads, then kept in sync
  // on each live-stream update unless the user is mid-edit (focused field).
  const [homeScore, setHomeScore] = useState<number>(0);
  const [awayScore, setAwayScore] = useState<number>(0);
  const [period, setPeriod] = useState<string>('');
  const [clockSeconds, setClockSeconds] = useState<string>('');
  const [status, setStatus] = useState<Status | ''>('');
  const [reason, setReason] = useState<string>('');

  const [submitting, setSubmitting] = useState(false);
  const [submitMessage, setSubmitMessage] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);

  // Users actively editing form fields shouldn't have their typing clobbered
  // by incoming SSE updates. We track focus state in a ref so the SSE
  // handler can consult it without re-rendering the whole page.
  const editingRef = useRef(false);

  // ── Initial load + SSE subscription ─────────────────────────────
  useEffect(() => {
    let cancelled = false;
    setLoadError(null);
    setGame(null);

    api.public
      .game(gameId)
      .then((g) => {
        if (cancelled) return;
        setGame(g);
        hydrateForm(g);
      })
      .catch((err: Error & { status?: number }) => {
        if (cancelled) return;
        setLoadError(err.status === 404 ? t('staff.score.not_found') : err.message);
      });

    return () => {
      cancelled = true;
    };
    // hydrateForm is stable — defined below and only reads setters.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameId]);

  useEffect(() => {
    if (typeof window === 'undefined' || typeof EventSource === 'undefined') return;
    const url = api.public.streamGameUrl(gameId);
    const source = new EventSource(url);
    setStreamState('connecting');

    const handleMessage = (ev: MessageEvent) => {
      try {
        const payload = JSON.parse(ev.data) as PublicGame;
        setGame(payload);
        if (!editingRef.current) hydrateForm(payload);
      } catch {
        // Malformed frame — ignore; next event will correct state.
      }
    };

    source.onopen = () => setStreamState('open');
    source.onerror = () => setStreamState('closed');
    STREAM_EVENTS.forEach((name) => source.addEventListener(name, handleMessage));

    return () => {
      STREAM_EVENTS.forEach((name) => source.removeEventListener(name, handleMessage));
      source.close();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameId]);

  function hydrateForm(g: PublicGame) {
    setHomeScore(g.homeScore ?? 0);
    setAwayScore(g.awayScore ?? 0);
    setPeriod(g.period != null ? String(g.period) : '');
    setClockSeconds(g.clockSeconds != null ? String(g.clockSeconds) : '');
    setStatus((g.status as Status) ?? '');
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setSubmitMessage(null);
    setSubmitError(null);
    setSubmitting(true);

    const payload: StaffScorePayload = {
      homeScore,
      awayScore,
    };
    if (period.trim() !== '') payload.period = Number(period);
    if (clockSeconds.trim() !== '') payload.clockSeconds = Number(clockSeconds);
    if (status !== '') payload.status = status;
    if (reason.trim() !== '') payload.reason = reason.trim();

    try {
      const updated = await api.staff.applyScore(gameId, payload, newIdempotencyKey());
      setGame(updated);
      setSubmitMessage(t('staff.score.applied'));
      setReason('');
    } catch (err) {
      const e = err as Error & { status?: number };
      setSubmitError(
        e.status === 409 ? t('staff.score.error_conflict') : e.message || t('staff.score.error_generic'),
      );
    } finally {
      setSubmitting(false);
    }
  }

  if (loadError) {
    return (
      <div className="min-h-screen bg-surface px-4 py-8 lg:px-8">
        <div className="max-w-2xl mx-auto">
          <ErrorBanner message={loadError} />
        </div>
      </div>
    );
  }

  if (!game) {
    return (
      <div className="min-h-screen bg-surface flex items-center justify-center">
        <LoadingSpinner size="xl" />
        <span className="sr-only">{t('staff.score.loading')}</span>
      </div>
    );
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      className="min-h-screen bg-surface px-4 py-6 lg:px-8 lg:py-10"
    >
      <div className="max-w-2xl mx-auto space-y-6">
        <header className="space-y-2">
          <div className="flex items-center justify-between">
            <h1 className="font-black uppercase italic tracking-tighter text-2xl lg:text-3xl text-zinc-100">
              {t('staff.score.title')}
            </h1>
            <StreamBadge state={streamState} t={t} />
          </div>
          <p className="text-sm text-zinc-400">
            {game.homeTeam ?? '—'} <span className="text-zinc-600">vs</span> {game.awayTeam ?? '—'}
          </p>
          {game.lastUpdatedAt && (
            <p className="text-xs text-zinc-500">
              {t('staff.score.last_updated')}: {new Date(game.lastUpdatedAt).toLocaleString()}
            </p>
          )}
        </header>

        <form
          onSubmit={handleSubmit}
          onFocus={() => {
            editingRef.current = true;
          }}
          onBlur={(e) => {
            if (!e.currentTarget.contains(e.relatedTarget as Node | null)) {
              editingRef.current = false;
            }
          }}
          className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 lg:p-6 space-y-5"
        >
          <div className="grid grid-cols-2 gap-4">
            <ScoreControl
              label={t('staff.score.home')}
              teamName={game.homeTeam}
              value={homeScore}
              onChange={setHomeScore}
              incLabel={t('staff.score.increment_home')}
              decLabel={t('staff.score.decrement_home')}
            />
            <ScoreControl
              label={t('staff.score.away')}
              teamName={game.awayTeam}
              value={awayScore}
              onChange={setAwayScore}
              incLabel={t('staff.score.increment_away')}
              decLabel={t('staff.score.decrement_away')}
            />
          </div>

          <div className="grid grid-cols-2 gap-4">
            <NumberField
              label={t('staff.score.period')}
              value={period}
              onChange={setPeriod}
              min={1}
              max={9}
            />
            <NumberField
              label={t('staff.score.clock_seconds')}
              value={clockSeconds}
              onChange={setClockSeconds}
              min={0}
              max={7200}
            />
          </div>

          <label className="block space-y-1">
            <span className="text-xs uppercase tracking-wider text-zinc-400">
              {t('staff.score.status')}
            </span>
            <select
              value={status}
              onChange={(e) => setStatus(e.target.value as Status | '')}
              className="w-full bg-zinc-950/60 border border-zinc-800 rounded-lg px-3 py-3 min-h-[44px] text-base text-zinc-100 focus:outline-none focus:border-yellow-500"
            >
              <option value="">—</option>
              {STATUS_VALUES.map((s) => (
                <option key={s} value={s}>
                  {t(`staff.score.status.${s}`)}
                </option>
              ))}
            </select>
          </label>

          <label className="block space-y-1">
            <span className="text-xs uppercase tracking-wider text-zinc-400">
              {t('staff.score.reason')}
            </span>
            <input
              type="text"
              maxLength={255}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              className="w-full bg-zinc-950/60 border border-zinc-800 rounded-lg px-3 py-3 min-h-[44px] text-base text-zinc-100 focus:outline-none focus:border-yellow-500"
            />
          </label>

          {submitError && <ErrorBanner message={submitError} />}
          {submitMessage && (
            <div className="flex items-center gap-2 p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-xs text-green-400">
              <CheckCircle className="w-4 h-4 shrink-0" />
              <p>{submitMessage}</p>
            </div>
          )}

          <button
            type="submit"
            disabled={submitting}
            className="w-full bg-yellow-500 hover:bg-yellow-400 disabled:bg-yellow-500/40 text-zinc-950 font-black uppercase tracking-wider py-3 rounded-xl transition"
          >
            {submitting ? t('staff.score.submitting') : t('staff.score.submit')}
          </button>
        </form>

        <section className="space-y-3">
          <h2 className="font-black uppercase italic tracking-tighter text-zinc-100 text-lg">
            {t('staff.stats.title')}
          </h2>
          <StatEntryPanel
            gameId={gameId}
            homeTeamId={game.homeTeamId}
            homeTeamName={game.homeTeam}
            awayTeamId={game.awayTeamId}
            awayTeamName={game.awayTeam}
            format={game.type}
          />
        </section>
      </div>
    </motion.div>
  );
}

interface StreamBadgeProps {
  state: StreamState;
  t: (key: string) => string;
}

function StreamBadge({ state, t }: StreamBadgeProps) {
  if (state === 'open') {
    return (
      <span className="flex items-center gap-1.5 text-xs text-green-400">
        <Radio className="w-3.5 h-3.5 animate-pulse" aria-hidden />
        {t('staff.score.live_badge')}
      </span>
    );
  }
  if (state === 'closed') {
    return (
      <span className="flex items-center gap-1.5 text-xs text-red-400">
        <WifiOff className="w-3.5 h-3.5" aria-hidden />
        {t('staff.score.stream_off')}
      </span>
    );
  }
  return (
    <span className="flex items-center gap-1.5 text-xs text-zinc-500">
      <AlertTriangle className="w-3.5 h-3.5" aria-hidden />
      {t('staff.score.connecting')}
    </span>
  );
}

interface ScoreControlProps {
  label: string;
  teamName: string | null;
  value: number;
  onChange: (n: number) => void;
  incLabel: string;
  decLabel: string;
}

function ScoreControl({ label, teamName, value, onChange, incLabel, decLabel }: ScoreControlProps) {
  function bump(delta: number) {
    onChange(Math.max(0, Math.min(999, value + delta)));
  }
  return (
    <div className="bg-zinc-950/40 border border-zinc-800/50 rounded-xl p-3 space-y-2">
      <div>
        <p className="text-xs uppercase tracking-wider text-zinc-400">{label}</p>
        <p className="text-sm text-zinc-200 truncate">{teamName ?? '—'}</p>
      </div>
      <div className="flex items-center justify-between gap-2">
        <button
          type="button"
          aria-label={decLabel}
          onClick={() => bump(-1)}
          className="min-h-[44px] min-w-[44px] rounded-lg bg-zinc-800 hover:bg-zinc-700 active:bg-zinc-600 text-zinc-100 text-2xl font-bold flex items-center justify-center select-none touch-manipulation"
        >
          −
        </button>
        <input
          type="number"
          inputMode="numeric"
          min={0}
          max={999}
          value={value}
          onChange={(e) => onChange(Math.max(0, Math.min(999, Number(e.target.value) || 0)))}
          className="flex-1 text-center text-3xl font-black text-zinc-100 bg-transparent border-none focus:outline-none tabular-nums"
          aria-label={label}
        />
        <button
          type="button"
          aria-label={incLabel}
          onClick={() => bump(1)}
          className="min-h-[44px] min-w-[44px] rounded-lg bg-yellow-500 hover:bg-yellow-400 active:bg-yellow-300 text-zinc-950 font-bold text-2xl flex items-center justify-center select-none touch-manipulation"
        >
          +
        </button>
      </div>
    </div>
  );
}

interface NumberFieldProps {
  label: string;
  value: string;
  onChange: (v: string) => void;
  min: number;
  max: number;
}

function NumberField({ label, value, onChange, min, max }: NumberFieldProps) {
  return (
    <label className="block space-y-1">
      <span className="text-xs uppercase tracking-wider text-zinc-400">{label}</span>
      <input
        type="number"
        inputMode="numeric"
        min={min}
        max={max}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="w-full bg-zinc-950/60 border border-zinc-800 rounded-lg px-3 py-3 min-h-[44px] text-base text-zinc-100 focus:outline-none focus:border-yellow-500"
      />
    </label>
  );
}
