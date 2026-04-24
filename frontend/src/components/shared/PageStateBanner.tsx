import { AlertTriangle, WifiOff, RefreshCcw } from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';
import { useOnlineStatus } from '../../lib/useOnlineStatus';

/**
 * L.9 (#853) — shared offline indicator for public read-only pages
 * (Standings, Schedule, Leaderboard, Live, Media).
 *
 * Mount once at the top of a page body. Silent when the browser is online;
 * shows a subtle amber banner when `navigator.onLine` flips to false. Does
 * not gate content — the user still sees whatever cached data the page has.
 */
export function OfflineBanner() {
  const { t } = useLanguage();
  const isOnline = useOnlineStatus();
  if (isOnline) return null;
  return (
    <motion.div
      initial={{ opacity: 0, y: -8 }}
      animate={{ opacity: 1, y: 0 }}
      role="status"
      aria-live="polite"
      className="flex items-center gap-2 p-3 bg-amber-500/10 border border-amber-500/20 rounded-xl text-xs text-amber-300"
    >
      <WifiOff className="w-4 h-4 shrink-0" aria-hidden="true" />
      <p className="flex-1">{t('page_state.offline')}</p>
    </motion.div>
  );
}

interface PageErrorStateProps {
  /** Already-localized error message. */
  message?: string;
  onRetry?: () => void;
  className?: string;
}

/**
 * L.9 (#853) — consistent fetch-error state with retry affordance for
 * public pages. Not a full-page blocker — renders inline under the hero
 * so partial state above still shows.
 */
export function PageErrorState({ message, onRetry, className = '' }: PageErrorStateProps) {
  const { t } = useLanguage();
  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      role="alert"
      className={`flex flex-col sm:flex-row sm:items-center gap-3 p-4 bg-red-500/10 border border-red-500/20 rounded-2xl ${className}`}
    >
      <div className="flex items-center gap-2 flex-1 text-sm text-red-300">
        <AlertTriangle className="w-4 h-4 shrink-0" aria-hidden="true" />
        <span>{message ?? t('page_state.fetch_failed')}</span>
      </div>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="inline-flex items-center justify-center gap-1.5 px-3 py-2 min-h-11 rounded-xl border border-red-500/30 hover:border-red-500/60 text-xs font-bold text-red-200 uppercase tracking-widest transition-colors"
        >
          <RefreshCcw className="w-3.5 h-3.5" aria-hidden="true" />
          {t('common.retry')}
        </button>
      )}
    </motion.div>
  );
}

interface RowSkeletonProps {
  /** Number of placeholder rows. */
  rows?: number;
  className?: string;
}

/**
 * Generic list skeleton for live-data loading states. Used when a public
 * page has already flipped its feature flag ON but the data fetch is still
 * in flight.
 */
export function PageListSkeleton({ rows = 5, className = '' }: RowSkeletonProps) {
  const { t } = useLanguage();
  return (
    <div
      role="status"
      aria-live="polite"
      aria-label={t('common.loading')}
      className={`bg-zinc-900/40 border border-zinc-800 rounded-2xl overflow-hidden ${className}`}
    >
      {Array.from({ length: rows }).map((_, i) => (
        <div
          key={i}
          className="flex items-center gap-3 px-4 py-3 border-b border-zinc-800/40 last:border-0"
        >
          <div className="w-6 h-6 rounded-full bg-zinc-800 animate-pulse" />
          <div className="flex-1 h-3 bg-zinc-800 rounded animate-pulse" />
          <div className="w-12 h-3 bg-zinc-800 rounded animate-pulse" />
        </div>
      ))}
    </div>
  );
}
