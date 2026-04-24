import { useCallback, useEffect, useState } from 'react';
import { Play } from 'lucide-react';
import { publicApi, type PublicMediaCard, type PublicMediaPage } from '../../../lib/api/media';
import { useLanguage } from '../../../lib/LanguageContext';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import MediaLightbox from './MediaLightbox';

export type MediaEntityType = 'event' | 'team' | 'player';

interface PublicMediaGalleryProps {
  entityType: MediaEntityType;
  slug: string;
  pageSize?: number;
}

function fetchPage(entityType: MediaEntityType, slug: string, page: number, size: number) {
  switch (entityType) {
    case 'event': return publicApi.eventMedia(slug, page, size);
    case 'team': return publicApi.teamMedia(slug, page, size);
    case 'player': return publicApi.playerMedia(slug, page, size);
  }
}

export default function PublicMediaGallery({ entityType, slug, pageSize = 20 }: PublicMediaGalleryProps) {
  const { t } = useLanguage();
  const [items, setItems] = useState<PublicMediaCard[]>([]);
  const [page, setPage] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(0);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [lightboxIndex, setLightboxIndex] = useState<number | null>(null);

  const load = useCallback(async (nextPage: number, append: boolean) => {
    setLoading(true);
    try {
      const res = (await fetchPage(entityType, slug, nextPage, pageSize)) as PublicMediaPage;
      setItems((prev) => append ? [...prev, ...res.content] : res.content);
      setTotalPages(res.totalPages);
      setPage(res.page);
      setError(null);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setLoading(false);
    }
  }, [entityType, slug, pageSize]);

  useEffect(() => {
    setItems([]);
    setPage(0);
    load(0, false);
  }, [load]);

  if (loading && items.length === 0) {
    return (
      <div className="py-10 flex justify-center">
        <LoadingSpinner size="md" />
      </div>
    );
  }

  if (error && items.length === 0) {
    return (
      <div className="py-10 text-center text-sm text-red-400">
        {t('public.media.error')}
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <div className="py-10 text-center text-sm text-zinc-500">
        {t('public.media.empty')}
      </div>
    );
  }

  const hasMore = page + 1 < totalPages;

  return (
    <>
      <ul className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
        {items.map((m, i) => {
          const isVideo = m.type?.toUpperCase() === 'VIDEO';
          return (
            <li key={m.id}>
              <button
                type="button"
                onClick={() => setLightboxIndex(i)}
                className="group relative block aspect-square w-full overflow-hidden rounded-lg border border-zinc-800/50 bg-zinc-900/40 hover:border-yellow-500/50"
                aria-label={m.caption ?? t('public.media.item.label')}
              >
                {isVideo ? (
                  <>
                    <video
                      src={m.url}
                      muted
                      preload="metadata"
                      className="h-full w-full object-cover"
                    />
                    <span className="absolute inset-0 flex items-center justify-center bg-black/40 group-hover:bg-black/20">
                      <Play className="h-10 w-10 text-white drop-shadow-lg" />
                    </span>
                  </>
                ) : (
                  <img
                    src={m.url}
                    alt={m.caption ?? ''}
                    loading="lazy"
                    className="h-full w-full object-cover transition group-hover:scale-105"
                  />
                )}
              </button>
            </li>
          );
        })}
      </ul>

      {hasMore && (
        <div className="mt-4 flex justify-center">
          <button
            type="button"
            onClick={() => load(page + 1, true)}
            disabled={loading}
            className="rounded-md border border-zinc-700 bg-zinc-900/60 px-4 py-2 text-sm font-bold uppercase tracking-wider text-zinc-200 hover:border-yellow-500/60 hover:text-yellow-500 disabled:opacity-50"
          >
            {loading ? t('common.loading') : t('public.media.loadMore')}
          </button>
        </div>
      )}

      {lightboxIndex !== null && (
        <MediaLightbox
          items={items}
          index={lightboxIndex}
          onClose={() => setLightboxIndex(null)}
          onPrev={() => setLightboxIndex((i) => (i === null || i === 0 ? i : i - 1))}
          onNext={() => setLightboxIndex((i) => (i === null || i >= items.length - 1 ? i : i + 1))}
        />
      )}
    </>
  );
}
