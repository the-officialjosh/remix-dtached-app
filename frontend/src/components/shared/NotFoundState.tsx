import { SearchX, ArrowLeft } from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';

/**
 * D.14 (#850) — Friendly not-found UI for public pages. Rendered when the
 * API returns a 404 without a "not_published" marker, meaning the resource
 * is genuinely absent (was never created, or was soft-deleted).
 *
 * Intentionally calm tone: most 404s on public pages happen when a user
 * follows a stale link — not when they've done something wrong.
 */
export function NotFoundState() {
  const { t } = useLanguage();
  return (
    <motion.div
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      className="flex flex-col items-center gap-4 py-20 px-6 bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl text-center"
    >
      <div className="flex items-center justify-center w-14 h-14 rounded-2xl bg-zinc-800/60">
        <SearchX className="w-7 h-7 text-zinc-400" aria-hidden="true" />
      </div>
      <div className="space-y-1">
        <h2 className="font-black uppercase italic tracking-tighter text-xl text-white">
          {t('public.notFound.title')}
        </h2>
        <p className="text-zinc-400 text-sm max-w-xs mx-auto">
          {t('public.notFound.body')}
        </p>
      </div>
      <a
        href="/"
        className="inline-flex items-center gap-2 mt-2 min-h-[44px] px-4 py-2 rounded-xl bg-zinc-800/60 hover:bg-zinc-700/60 border border-zinc-700/50 text-sm font-bold text-zinc-200 transition-colors"
      >
        <ArrowLeft className="w-4 h-4" aria-hidden="true" />
        {t('public.notFound.backHome')}
      </a>
    </motion.div>
  );
}
