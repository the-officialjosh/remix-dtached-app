import { useEffect } from 'react';
import { X, ChevronLeft, ChevronRight } from 'lucide-react';
import type { PublicMediaCard } from '../../../lib/api/media';
import { useLanguage } from '../../../lib/LanguageContext';

interface MediaLightboxProps {
  items: PublicMediaCard[];
  index: number;
  onClose: () => void;
  onPrev: () => void;
  onNext: () => void;
}

export default function MediaLightbox({ items, index, onClose, onPrev, onNext }: MediaLightboxProps) {
  const { t } = useLanguage();
  const current = items[index];

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
      else if (e.key === 'ArrowLeft') onPrev();
      else if (e.key === 'ArrowRight') onNext();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose, onPrev, onNext]);

  if (!current) return null;

  const isVideo = current.type?.toUpperCase() === 'VIDEO';
  const hasPrev = index > 0;
  const hasNext = index < items.length - 1;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={t('public.media.lightbox.label')}
      className="fixed inset-0 z-[9999] flex items-center justify-center bg-black/95 backdrop-blur-sm"
      onClick={onClose}
    >
      <button
        type="button"
        onClick={onClose}
        aria-label={t('public.media.lightbox.close')}
        className="absolute right-4 top-4 rounded-full bg-black/60 p-2 text-white hover:bg-black/80"
      >
        <X className="h-5 w-5" />
      </button>

      {hasPrev && (
        <button
          type="button"
          onClick={(e) => { e.stopPropagation(); onPrev(); }}
          aria-label={t('public.media.lightbox.prev')}
          className="absolute left-4 top-1/2 -translate-y-1/2 rounded-full bg-black/60 p-3 text-white hover:bg-black/80"
        >
          <ChevronLeft className="h-6 w-6" />
        </button>
      )}

      {hasNext && (
        <button
          type="button"
          onClick={(e) => { e.stopPropagation(); onNext(); }}
          aria-label={t('public.media.lightbox.next')}
          className="absolute right-4 top-1/2 -translate-y-1/2 rounded-full bg-black/60 p-3 text-white hover:bg-black/80"
        >
          <ChevronRight className="h-6 w-6" />
        </button>
      )}

      <div
        className="max-h-[90vh] max-w-[90vw]"
        onClick={(e) => e.stopPropagation()}
      >
        {isVideo ? (
          <video
            src={current.url}
            controls
            autoPlay
            className="max-h-[90vh] max-w-[90vw] rounded-lg"
          />
        ) : (
          <img
            src={current.url}
            alt={current.caption ?? ''}
            className="max-h-[90vh] max-w-[90vw] rounded-lg object-contain"
          />
        )}
        {current.caption && (
          <p className="mt-3 text-center text-sm text-zinc-300">{current.caption}</p>
        )}
      </div>
    </div>
  );
}
