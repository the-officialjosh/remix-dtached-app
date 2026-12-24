import React, { useState, useEffect, useCallback, useRef } from 'react';
import {
  Camera, ChevronLeft, ChevronRight, X, Download, Image as ImageIcon, LogIn,
} from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import { useAuth } from '../../lib/AuthContext';
import { api } from '../../lib/api';
import { OfflineBanner, PageErrorState } from '../shared/PageStateBanner';

/* ──────────────────────────── Types ──────────────────────────── */

interface MediaPhoto {
  id: number;
  url: string;
  caption?: string;
  album?: string;
  tags?: string;
  uploadedAt: string;
}

interface MediaAlbum {
  eventId: number;
  eventName: string;
  eventBannerUrl?: string;
  mediaCount: number;
  photos: MediaPhoto[];
}

/* ──────────────────────────── Helpers ─────────────────────────── */

const stagger = (i: number) => i * 0.07;

/* ──────────────────────────── Component ──────────────────────── */

export default function MediaPage() {
  const { t } = useLanguage();
  const flags = useFeatureFlags();
  const { isAuthenticated } = useAuth();

  const [albums, setAlbums] = useState<MediaAlbum[]>([]);
  const [selectedAlbum, setSelectedAlbum] = useState<MediaAlbum | null>(null);
  const [lightboxIndex, setLightboxIndex] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [fetchError, setFetchError] = useState<string | null>(null);
  // L.9 (#853) — manual retry counter re-runs the fetch effect.
  const [retryNonce, setRetryNonce] = useState(0);

  /* ── Fetch gallery data ── */
  useEffect(() => {
    if (!flags.mediaGallery) return;
    let cancelled = false;
    setLoading(true);
    setFetchError(null);
    api.media.getGallery()
      .then((data: MediaAlbum[]) => {
        if (!cancelled) {
          setAlbums(data);
          setFetchError(null);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setAlbums([]);
          // Message resolved via PageErrorState fallback translation.
          setFetchError('');
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => { cancelled = true; };
  }, [flags.mediaGallery, retryNonce]);

  /* ── Lightbox keyboard nav ── */
  const lightboxPhotos = selectedAlbum?.photos ?? [];
  const lightboxKeyHandler = useCallback(
    (e: KeyboardEvent) => {
      if (lightboxIndex === null) return;
      if (e.key === 'Escape') setLightboxIndex(null);
      if (e.key === 'ArrowRight')
        setLightboxIndex(prev => (prev !== null && prev < lightboxPhotos.length - 1 ? prev + 1 : prev));
      if (e.key === 'ArrowLeft')
        setLightboxIndex(prev => (prev !== null && prev > 0 ? prev - 1 : prev));
    },
    [lightboxIndex, lightboxPhotos.length],
  );

  useEffect(() => {
    window.addEventListener('keydown', lightboxKeyHandler);
    return () => window.removeEventListener('keydown', lightboxKeyHandler);
  }, [lightboxKeyHandler]);

  /* ── Lock body scroll when lightbox is open ── */
  useEffect(() => {
    if (lightboxIndex !== null) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = '';
    }
    return () => { document.body.style.overflow = ''; };
  }, [lightboxIndex]);

  /* ── L.10 (#873): focus management — trap focus inside the lightbox
     while it is open, and restore focus to the trigger on close. ── */
  const lightboxRef = useRef<HTMLDivElement | null>(null);
  const lastFocusedRef = useRef<HTMLElement | null>(null);
  useEffect(() => {
    if (lightboxIndex === null) return;
    lastFocusedRef.current = (document.activeElement as HTMLElement | null) ?? null;
    // Defer to next tick so motion/react can mount the dialog first.
    const t = setTimeout(() => {
      const focusables = lightboxRef.current?.querySelectorAll<HTMLElement>(
        'button, [href], [tabindex]:not([tabindex="-1"])',
      );
      focusables?.[0]?.focus();
    }, 0);
    return () => {
      clearTimeout(t);
      lastFocusedRef.current?.focus?.();
    };
  }, [lightboxIndex]);

  const handleLightboxKeyDown = (e: React.KeyboardEvent) => {
    if (e.key !== 'Tab' || !lightboxRef.current) return;
    const focusables = lightboxRef.current.querySelectorAll<HTMLElement>(
      'button, [href], [tabindex]:not([tabindex="-1"])',
    );
    if (focusables.length === 0) return;
    const first = focusables[0];
    const last = focusables[focusables.length - 1];
    const active = document.activeElement as HTMLElement | null;
    if (e.shiftKey && active === first) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && active === last) {
      e.preventDefault();
      first.focus();
    }
  };

  /* ── Swipe support for lightbox ── */
  const touchStartX = useRef<number | null>(null);

  /* ─────────────── Coming-soon state (flag OFF) ─────────────── */
  if (!flags.mediaGallery) {
    return <ComingSoon t={t} />;
  }

  /* ─────────────── Gallery (flag ON) ─────────────── */
  return (
    <div className="space-y-8">
      {/* ── HERO ── */}
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        className="relative overflow-hidden rounded-2xl sm:rounded-3xl"
      >
        {/* Background layers */}
        <div className="absolute inset-0 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top_right,_rgba(234,179,8,0.10),_transparent_55%)]" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_left,_rgba(234,179,8,0.05),_transparent_50%)]" />
        <div className="absolute inset-0 backdrop-blur-3xl" />
        <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-yellow-500/40 to-transparent" />

        {/* Glow orbs */}
        <div className="absolute top-6 right-8 w-40 h-40 bg-yellow-500/8 rounded-full blur-[80px]" />
        <div className="absolute bottom-8 left-12 w-32 h-32 bg-yellow-400/5 rounded-full blur-[60px]" />

        <div className="relative px-6 py-12 sm:px-10 sm:py-16 text-center">
          <motion.p
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.1 }}
            className="text-[10px] sm:text-xs font-bold uppercase tracking-[0.3em] text-yellow-500/80 mb-3"
          >
            {t('media.hero_title')}
          </motion.p>
          <motion.h1
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.15 }}
            className="text-3xl sm:text-5xl lg:text-6xl font-black text-white uppercase tracking-tighter italic"
          >
            {t('media.title')}
          </motion.h1>
          <motion.p
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ delay: 0.25 }}
            className="mt-3 text-sm sm:text-base text-zinc-400 max-w-md mx-auto"
          >
            {t('media.hero_subtitle')}
          </motion.p>
        </div>
      </motion.div>

      <OfflineBanner />
      {fetchError !== null && !loading && (
        <PageErrorState
          message={fetchError || undefined}
          onRetry={() => setRetryNonce(n => n + 1)}
        />
      )}

      {/* ── LOADING ── */}
      {loading && (
        <div className="flex items-center justify-center py-20">
          <div className="flex flex-col items-center gap-4">
            <div className="w-8 h-8 border-2 border-yellow-500/30 border-t-yellow-500 rounded-full animate-spin" />
            <span className="text-sm text-zinc-500">{t('media.loading')}</span>
          </div>
        </div>
      )}

      {/* ── EMPTY STATE ── */}
      {!loading && albums.length === 0 && !selectedAlbum && (
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          className="flex flex-col items-center justify-center py-20 text-center"
        >
          <div className="w-20 h-20 rounded-2xl bg-zinc-800/50 border border-zinc-700/50 flex items-center justify-center mb-6">
            <Camera className="w-10 h-10 text-zinc-600" />
          </div>
          <h3 className="text-lg font-bold text-zinc-300 mb-2">{t('media.empty_title')}</h3>
          <p className="text-sm text-zinc-500 max-w-xs">{t('media.empty_desc')}</p>
        </motion.div>
      )}

      {/* ── ALBUM GRID (default view) ── */}
      {!loading && albums.length > 0 && !selectedAlbum && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 sm:gap-5"
        >
          {albums.map((album, i) => (
            <motion.button
              key={album.eventId}
              initial={{ opacity: 0, y: 24 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: stagger(i), type: 'spring', stiffness: 260, damping: 24 }}
              onClick={() => setSelectedAlbum(album)}
              className="group relative aspect-[4/3] rounded-2xl overflow-hidden cursor-pointer text-left focus:outline-none focus-visible:ring-2 focus-visible:ring-yellow-500/60"
            >
              {/* Card background */}
              {album.eventBannerUrl ? (
                <img
                  src={album.eventBannerUrl}
                  alt={album.eventName}
                  loading="lazy"
                  className="absolute inset-0 w-full h-full object-cover transition-transform duration-500 group-hover:scale-105"
                />
              ) : (
                <div className="absolute inset-0 bg-gradient-to-br from-zinc-800 via-zinc-900 to-black" />
              )}

              {/* Glass overlay */}
              <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/20 to-transparent" />
              <div className="absolute inset-0 bg-black/10 backdrop-blur-[1px] opacity-0 group-hover:opacity-100 transition-opacity duration-300" />

              {/* Border glow on hover */}
              <div className="absolute inset-0 rounded-2xl border border-white/5 group-hover:border-yellow-500/20 transition-colors duration-300" />
              <div className="absolute inset-0 rounded-2xl opacity-0 group-hover:opacity-100 transition-opacity duration-300 shadow-[0_8px_32px_rgba(234,179,8,0.08)]" />

              {/* Photo count badge */}
              <div className="absolute top-3 right-3 flex items-center gap-1.5 bg-black/60 backdrop-blur-md rounded-full px-2.5 py-1 border border-white/10">
                <Camera className="w-3 h-3 text-yellow-500" />
                <span className="text-[11px] font-bold text-white">{album.mediaCount}</span>
              </div>

              {/* Event name */}
              <div className="absolute bottom-0 left-0 right-0 p-4 sm:p-5">
                <h3
                  className="text-base sm:text-lg font-black text-white uppercase tracking-tight leading-tight"
                  style={{ textShadow: '0 2px 8px rgba(0,0,0,0.6)' }}
                >
                  {album.eventName}
                </h3>
                <p className="text-[11px] text-zinc-400 mt-1 font-medium">
                  {album.mediaCount} {t('media.photos_count')}
                </p>
              </div>
            </motion.button>
          ))}
        </motion.div>
      )}

      {/* ── ALBUM VIEW (selected album) ── */}
      <AnimatePresence mode="wait">
        {selectedAlbum && (
          <motion.div
            key={`album-${selectedAlbum.eventId}`}
            initial={{ opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -12 }}
            className="space-y-5"
          >
            {/* Back button + header */}
            <div className="flex items-center gap-3">
              <button
                onClick={() => { setSelectedAlbum(null); setLightboxIndex(null); }}
                className="flex items-center gap-1.5 text-sm text-zinc-400 hover:text-yellow-500 transition-colors group/back"
              >
                <ChevronLeft className="w-4 h-4 transition-transform group-hover/back:-translate-x-0.5" />
                {t('media.back_to_gallery')}
              </button>
            </div>

            <h2 className="text-2xl sm:text-3xl font-black text-white uppercase tracking-tighter italic">
              {selectedAlbum.eventName}
            </h2>

            {/* Photo grid — grouped by album within this event */}
            {(() => {
              const albumGroups: { album: string | null; photos: { photo: MediaPhoto; globalIndex: number }[] }[] = [];
              let globalIdx = 0;
              const grouped = new Map<string | null, { photo: MediaPhoto; globalIndex: number }[]>();
              const order: (string | null)[] = [];
              for (const photo of selectedAlbum.photos) {
                const key = photo.album || null;
                if (!grouped.has(key)) { grouped.set(key, []); order.push(key); }
                grouped.get(key)!.push({ photo, globalIndex: globalIdx++ });
              }
              for (const key of order) {
                albumGroups.push({ album: key, photos: grouped.get(key)! });
              }

              return albumGroups.map((group, gi) => (
                <div key={gi} className="space-y-3">
                  {group.album && (
                    <h3 className="text-sm font-bold text-zinc-300 uppercase tracking-wide mt-4 first:mt-0">
                      {group.album}
                    </h3>
                  )}
                  <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-2 sm:gap-3">
                    {group.photos.map(({ photo, globalIndex }, i) => (
                      <motion.button
                        key={photo.id}
                        initial={{ opacity: 0, scale: 0.92 }}
                        animate={{ opacity: 1, scale: 1 }}
                        transition={{ delay: stagger(i), type: 'spring', stiffness: 300, damping: 26 }}
                        onClick={() => setLightboxIndex(globalIndex)}
                        className="group relative aspect-square rounded-xl overflow-hidden cursor-pointer focus:outline-none focus-visible:ring-2 focus-visible:ring-yellow-500/60"
                      >
                        <img
                          src={photo.url}
                          alt={photo.caption || 'Event photo'}
                          loading="lazy"
                          className="w-full h-full object-cover transition-transform duration-500 group-hover:scale-110"
                        />
                        <div className="absolute inset-0 bg-black/0 group-hover:bg-black/30 transition-colors duration-300 flex items-center justify-center">
                          <ImageIcon className="w-6 h-6 text-white opacity-0 group-hover:opacity-100 transition-opacity duration-300" />
                        </div>
                        <div className="absolute inset-0 rounded-xl border border-white/5 group-hover:border-yellow-500/20 transition-colors duration-300" />
                        {/* Tags overlay */}
                        {photo.tags && (
                          <div className="absolute bottom-0 left-0 right-0 p-1.5 bg-gradient-to-t from-black/60 to-transparent">
                            <div className="flex flex-wrap gap-1">
                              {photo.tags.split(',').slice(0, 3).map((tag, ti) => (
                                <span key={ti} className="text-[8px] text-white/80 bg-black/40 backdrop-blur-sm px-1.5 py-0.5 rounded">
                                  {tag.trim()}
                                </span>
                              ))}
                            </div>
                          </div>
                        )}
                      </motion.button>
                    ))}
                  </div>
                </div>
              ));
            })()}
          </motion.div>
        )}
      </AnimatePresence>

      {/* ── LIGHTBOX ── */}
      <AnimatePresence>
        {lightboxIndex !== null && selectedAlbum && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            ref={lightboxRef}
            role="dialog"
            aria-modal="true"
            aria-label={selectedAlbum.eventName}
            onKeyDown={handleLightboxKeyDown}
            className="fixed inset-0 z-[100] flex items-center justify-center"
            onClick={() => setLightboxIndex(null)}
          >
            {/* Backdrop */}
            <div className="absolute inset-0 bg-black/90 backdrop-blur-md" />

            {/* Close button */}
            <button
              type="button"
              onClick={() => setLightboxIndex(null)}
              className="absolute top-4 right-4 z-10 w-11 h-11 rounded-full bg-content-heading/10 hover:bg-content-heading/20 border border-white/10 flex items-center justify-center transition-colors focus-visible:ring-2 focus-visible:ring-yellow-500/60"
              aria-label={t('media.close')}
            >
              <X className="w-5 h-5 text-white" aria-hidden="true" />
            </button>

            {/* Prev arrow */}
            {lightboxIndex > 0 && (
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  setLightboxIndex(prev => (prev !== null && prev > 0 ? prev - 1 : prev));
                }}
                aria-label={t('media.previous')}
                className="absolute left-2 sm:left-4 top-1/2 -translate-y-1/2 z-10 w-11 h-11 sm:w-12 sm:h-12 rounded-full bg-content-heading/10 hover:bg-content-heading/20 border border-white/10 flex items-center justify-center transition-colors focus-visible:ring-2 focus-visible:ring-yellow-500/60"
              >
                <ChevronLeft className="w-5 h-5 sm:w-6 sm:h-6 text-white" aria-hidden="true" />
              </button>
            )}

            {/* Next arrow */}
            {lightboxIndex < selectedAlbum.photos.length - 1 && (
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  setLightboxIndex(prev =>
                    prev !== null && prev < selectedAlbum.photos.length - 1 ? prev + 1 : prev,
                  );
                }}
                aria-label={t('media.next')}
                className="absolute right-2 sm:right-4 top-1/2 -translate-y-1/2 z-10 w-11 h-11 sm:w-12 sm:h-12 rounded-full bg-content-heading/10 hover:bg-content-heading/20 border border-white/10 flex items-center justify-center transition-colors focus-visible:ring-2 focus-visible:ring-yellow-500/60"
              >
                <ChevronRight className="w-5 h-5 sm:w-6 sm:h-6 text-white" aria-hidden="true" />
              </button>
            )}

            {/* Image container */}
            <div
              className="relative z-[1] max-w-[90vw] max-h-[80vh] flex flex-col items-center"
              onClick={(e) => e.stopPropagation()}
              onTouchStart={(e) => { touchStartX.current = e.touches[0].clientX; }}
              onTouchEnd={(e) => {
                if (touchStartX.current === null) return;
                const diff = e.changedTouches[0].clientX - touchStartX.current;
                if (Math.abs(diff) > 60) {
                  if (diff > 0 && lightboxIndex > 0) {
                    setLightboxIndex(prev => (prev !== null ? prev - 1 : prev));
                  } else if (diff < 0 && lightboxIndex < selectedAlbum.photos.length - 1) {
                    setLightboxIndex(prev => (prev !== null ? prev + 1 : prev));
                  }
                }
                touchStartX.current = null;
              }}
            >
              <motion.img
                key={selectedAlbum.photos[lightboxIndex].id}
                initial={{ opacity: 0, scale: 0.95 }}
                animate={{ opacity: 1, scale: 1 }}
                exit={{ opacity: 0, scale: 0.95 }}
                transition={{ duration: 0.2 }}
                src={selectedAlbum.photos[lightboxIndex].url}
                alt={selectedAlbum.photos[lightboxIndex].caption || 'Event photo'}
                className="max-h-[70vh] max-w-full rounded-xl object-contain"
              />

              {/* Caption + download row */}
              <div className="mt-4 flex flex-col items-center gap-2 w-full">
                {selectedAlbum.photos[lightboxIndex].caption && (
                  <p className="text-sm text-zinc-300 text-center max-w-lg">
                    {selectedAlbum.photos[lightboxIndex].caption}
                  </p>
                )}

                {/* Counter */}
                <p className="text-xs text-zinc-500 font-medium">
                  {lightboxIndex + 1} / {selectedAlbum.photos.length}
                </p>

                {/* Download or login prompt */}
                {isAuthenticated ? (
                  <a
                    href={selectedAlbum.photos[lightboxIndex].url}
                    download
                    target="_blank"
                    rel="noopener noreferrer"
                    className="flex items-center gap-2 text-sm font-semibold text-yellow-500 hover:text-yellow-400 transition-colors mt-1"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <Download className="w-4 h-4" />
                    {t('media.download')}
                  </a>
                ) : (
                  <a
                    href="/login"
                    className="flex items-center gap-2 text-sm text-zinc-500 hover:text-zinc-300 transition-colors mt-1"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <LogIn className="w-4 h-4" />
                    {t('media.login_to_download')}
                  </a>
                )}
              </div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}

/* ──────────────── Coming Soon (flag OFF) ──────────────── */

function ComingSoon({ t }: { t: (key: string) => string }) {
  return (
    <div className="space-y-12">
      <div>
        <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('media.title')}</h2>
        <p className="text-zinc-500 font-medium">{t('media.subtitle')}</p>
      </div>

      <div className="space-y-8">
        {/* Hero */}
        <motion.div
          initial={{ opacity: 0, y: 30 }}
          animate={{ opacity: 1, y: 0 }}
          className="relative overflow-hidden rounded-[2rem] border border-zinc-800"
        >
          <div className="absolute inset-0 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" />
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top_right,_rgba(168,85,247,0.08),_transparent_55%)]" />
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_left,_rgba(236,72,153,0.05),_transparent_50%)]" />
          <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-purple-500/40 to-transparent" />

          <div className="absolute top-10 right-10 w-52 h-52 bg-purple-500/6 rounded-full blur-[90px] animate-pulse" />
          <div className="absolute bottom-10 left-20 w-40 h-40 bg-pink-500/5 rounded-full blur-[70px] animate-pulse" style={{ animationDelay: '1.5s' }} />

          <div className="relative px-8 py-16 md:px-16 md:py-24">
            <div className="max-w-3xl mx-auto text-center space-y-8">
              <motion.div
                initial={{ scale: 0.8, opacity: 0 }}
                animate={{ scale: 1, opacity: 1 }}
                transition={{ delay: 0.2, type: 'spring', stiffness: 200 }}
                className="relative w-24 h-24 mx-auto"
              >
                <div className="absolute inset-0 bg-purple-500/20 rounded-3xl blur-xl animate-pulse" />
                <div className="relative w-full h-full bg-gradient-to-br from-purple-500/20 to-pink-500/10 rounded-3xl border border-purple-500/20 flex items-center justify-center backdrop-blur-sm">
                  <Camera className="w-12 h-12 text-purple-400" />
                </div>
              </motion.div>

              <div className="space-y-4">
                <motion.h3
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: 0.3 }}
                  className="text-4xl md:text-6xl font-black text-white uppercase tracking-tighter italic"
                >
                  {t('media.coming_soon')}
                </motion.h3>
                <motion.p
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  transition={{ delay: 0.4 }}
                  className="text-base md:text-lg text-zinc-400 max-w-xl mx-auto leading-relaxed"
                >
                  {t('media.coming_soon_desc')}
                </motion.p>
              </div>
            </div>
          </div>
        </motion.div>

        {/* Media Type Cards */}
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.4 }}
          className="grid grid-cols-1 md:grid-cols-3 gap-4"
        >
          {[
            { icon: Camera, label: t('media.photos_label'), desc: t('media.photos_desc'), color: 'text-purple-400', bg: 'bg-purple-500/10', border: 'border-purple-500/20' },
            { icon: VideoIcon, label: t('media.videos_label'), desc: t('media.videos_desc'), color: 'text-pink-400', bg: 'bg-pink-500/10', border: 'border-pink-500/20' },
            { icon: FilmIcon, label: t('media.highlights_label'), desc: t('media.highlights_desc'), color: 'text-amber-400', bg: 'bg-amber-500/10', border: 'border-amber-500/20' },
          ].map((item, i) => (
            <motion.div
              key={i}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.5 + i * 0.1 }}
              className={`bg-zinc-900/40 border border-zinc-800 rounded-2xl p-6 text-center space-y-3 hover:${item.border} transition-colors`}
            >
              <div className={`w-14 h-14 ${item.bg} rounded-2xl flex items-center justify-center mx-auto`}>
                <item.icon className={`w-7 h-7 ${item.color}`} />
              </div>
              <h4 className="text-sm font-black text-white uppercase tracking-wider">{item.label}</h4>
              <p className="text-xs text-zinc-500 leading-relaxed">{item.desc}</p>
            </motion.div>
          ))}
        </motion.div>

        {/* Skeleton Gallery Grid */}
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.7 }}
        >
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-bold text-zinc-500 uppercase tracking-widest">{t('schedule.preview')}</h3>
            <span className="text-[9px] font-bold text-zinc-600 uppercase tracking-widest bg-zinc-800/50 px-3 py-1 rounded-full">{t('schedule.sample')}</span>
          </div>
          <div className="grid grid-cols-3 md:grid-cols-4 lg:grid-cols-6 gap-3">
            {[...Array(12)].map((_, i) => (
              <motion.div
                key={i}
                initial={{ opacity: 0, scale: 0.95 }}
                animate={{ opacity: 1, scale: 1 }}
                transition={{ delay: 0.8 + i * 0.04 }}
                className="aspect-square rounded-xl bg-zinc-800/20 border border-zinc-800/50 flex items-center justify-center group hover:border-zinc-700/50 transition-colors"
              >
                <ImageIcon className="w-5 h-5 text-zinc-800 group-hover:text-zinc-700 transition-colors" />
              </motion.div>
            ))}
          </div>
        </motion.div>
      </div>
    </div>
  );
}

/* Inline icon re-exports to avoid importing unused icons at top level for coming-soon */
function VideoIcon({ className }: { className?: string }) {
  return (
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" className={className}>
      <polygon points="23 7 16 12 23 17 23 7" /><rect width="15" height="14" x="1" y="5" rx="2" ry="2" />
    </svg>
  );
}

function FilmIcon({ className }: { className?: string }) {
  return (
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" className={className}>
      <rect width="18" height="18" x="3" y="3" rx="2" /><path d="M7 3v18" /><path d="M3 7.5h4" /><path d="M3 12h18" /><path d="M3 16.5h4" /><path d="M17 3v18" /><path d="M17 7.5h4" /><path d="M17 16.5h4" />
    </svg>
  );
}
