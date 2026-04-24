import { useEffect, useState } from 'react';
import { useLanguage } from '../../lib/LanguageContext';
import { publicRecapsApi, type EventRecap } from '../../lib/api/recap';
import { LoadingSpinner } from '../shared/LoadingSpinner';
import { ErrorBanner } from '../shared/ErrorBanner';

export default function PublicEventRecapPage({ slug }: { slug: string }) {
  const { t } = useLanguage();
  const [recap, setRecap] = useState<EventRecap | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    publicRecapsApi
      .byEventSlug(slug)
      .then((res) => {
        if (!cancelled) {
          setRecap(res);
          setError(null);
        }
      })
      .catch(() => {
        if (!cancelled) setError(t('public.recap.notFound'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [slug, t]);

  if (loading) {
    return (
      <div className="py-32 flex justify-center">
        <LoadingSpinner size="xl" />
      </div>
    );
  }

  if (error || !recap) {
    return (
      <div className="max-w-3xl mx-auto px-4 py-8">
        <ErrorBanner message={error ?? t('public.recap.notFound')} />
        <a
          href={`/events/${encodeURIComponent(slug)}`}
          className="mt-4 inline-block text-sm text-yellow-500 hover:text-yellow-400"
        >
          ← {t('public.recap.backToEvent')}
        </a>
      </div>
    );
  }

  const publishedLabel = recap.publishedAt
    ? new Date(recap.publishedAt).toLocaleDateString()
    : null;

  return (
    <article className="max-w-3xl mx-auto px-4 py-8 space-y-6">
      <header className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 lg:p-8">
        <a
          href={`/events/${encodeURIComponent(slug)}`}
          className="text-xs text-zinc-400 hover:text-yellow-500 uppercase tracking-wider"
        >
          ← {t('public.recap.backToEvent')}
        </a>
        <h1 className="mt-3 font-black uppercase italic tracking-tighter text-3xl lg:text-5xl text-white">
          {recap.title}
        </h1>
        {publishedLabel && (
          <p className="text-zinc-500 text-sm mt-2">
            {t('public.recap.published')} {publishedLabel}
          </p>
        )}
      </header>

      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 lg:p-8">
        <pre className="whitespace-pre-wrap font-sans text-zinc-100 text-base leading-relaxed">
          {recap.bodyMarkdown}
        </pre>
      </section>
    </article>
  );
}
