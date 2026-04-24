import React, { useState, useEffect, useRef, useCallback } from 'react';
import { Camera, Upload, Trash2, ChevronDown, X, Loader2, ImageOff, Check } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { cn } from '../../../lib/utils';
import { api } from '../../../lib/api';
import { API_URL } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { useToast } from '../../../hooks/useToast';
import { useListContainerVariants, useListItemVariants } from '../../../lib/motionPresets';

// ─── Types ─────────────────────────────────────────────────────────
type MediaVisibility = 'DRAFT' | 'PUBLIC' | 'UNLISTED';

interface MediaItem {
  id: number;
  url: string;
  caption?: string;
  album?: string;
  tags?: string;
  eventId?: number;
  eventName?: string;
  createdAt?: string;
  visibility?: MediaVisibility;
  publishedAt?: string;
}

interface TournamentEvent {
  id: number;
  name: string;
  startDate?: string;
  endDate?: string;
}

interface FileWithPreview {
  file: File;
  id: string;
  preview: string;
  progress: number;
  status: 'pending' | 'uploading' | 'done' | 'error';
}

// ─── Constants ─────────────────────────────────────────────────────
const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'];
const MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB

// Animation variants provided via reduced-motion-aware hooks; see
// `lib/motionPresets.ts`. Photos grids can easily pass 50+ items, and
// staggering them on every render is the #1 performance hit on this page.

// ─── Main Component ────────────────────────────────────────────────
export default function AdminMediaManager() {
  const { t } = useLanguage();
  const { showToast, ToastOverlay } = useToast();
  const fileInputRef = useRef<HTMLInputElement>(null);

  // Reduced-motion-aware variants
  const containerVariants = useListContainerVariants(0.05);
  const cardVariants = useListItemVariants();

  // State
  const [events, setEvents] = useState<TournamentEvent[]>([]);
  const [selectedEventId, setSelectedEventId] = useState<number | null>(null);
  const [photos, setPhotos] = useState<MediaItem[]>([]);
  const [uploading, setUploading] = useState(false);
  const [uploadQueue, setUploadQueue] = useState<FileWithPreview[]>([]);
  const [loading, setLoading] = useState(true);
  const [albumName, setAlbumName] = useState('');
  const [tagsValue, setTagsValue] = useState('');
  const [filterEventId, setFilterEventId] = useState<number | null>(null);
  const [confirmDeleteId, setConfirmDeleteId] = useState<number | null>(null);
  const [isDragOver, setIsDragOver] = useState(false);
  const [eventDropdownOpen, setEventDropdownOpen] = useState(false);
  const [filterDropdownOpen, setFilterDropdownOpen] = useState(false);

  // ─── Fetch events on mount ──────────────────────────────────────
  useEffect(() => {
    (async () => {
      try {
        const data = await api.admin.getEvents();
        setEvents(data || []);
      } catch (err) {
        console.warn('Failed to load events:', (err as Error).message);
      }
    })();
  }, []);

  // ─── Fetch media ────────────────────────────────────────────────
  const fetchMedia = useCallback(async () => {
    setLoading(true);
    try {
      const params = filterEventId ? { eventId: filterEventId } : undefined;
      const data = await api.admin.getMedia(params);
      setPhotos(data || []);
    } catch (err) {
      console.warn('Failed to load media:', (err as Error).message);
      setPhotos([]);
    }
    setLoading(false);
  }, [filterEventId]);

  useEffect(() => {
    fetchMedia();
  }, [fetchMedia]);

  // ─── Validate files ─────────────────────────────────────────────
  const validateFiles = (files: File[]): File[] => {
    const valid: File[] = [];
    for (const file of files) {
      if (!ACCEPTED_TYPES.includes(file.type)) {
        showToast(t('admin.media.invalid_type'), 'error');
        continue;
      }
      if (file.size > MAX_FILE_SIZE) {
        showToast(t('admin.media.file_too_large'), 'error');
        continue;
      }
      valid.push(file);
    }
    return valid;
  };

  // ─── Handle files selected / dropped ────────────────────────────
  const handleFiles = async (files: File[]) => {
    const valid = validateFiles(files);
    if (valid.length === 0) return;

    // Build preview queue
    const queue: FileWithPreview[] = valid.map((file) => ({
      file,
      id: `${file.name}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
      preview: URL.createObjectURL(file),
      progress: 0,
      status: 'pending' as const,
    }));

    setUploadQueue(queue);
    setUploading(true);

    // Build FormData and upload
    const formData = new FormData();
    valid.forEach((f) => formData.append('files', f));
    if (selectedEventId) formData.append('eventId', String(selectedEventId));
    if (albumName.trim()) formData.append('album', albumName.trim());
    if (tagsValue.trim()) formData.append('tags', tagsValue.trim());

    // Simulate per-file progress, then do the real upload
    const progressInterval = setInterval(() => {
      setUploadQueue((prev) =>
        prev.map((item) => {
          if (item.status === 'pending' || item.status === 'uploading') {
            const next = Math.min(item.progress + Math.random() * 15, 90);
            return { ...item, progress: next, status: 'uploading' as const };
          }
          return item;
        })
      );
    }, 200);

    try {
      const token = localStorage.getItem('dtached_token');
      const res = await fetch(`${API_URL}/admin/media/bulk-upload`, {
        method: 'POST',
        headers: token ? { Authorization: `Bearer ${token}` } : {},
        body: formData,
      });

      clearInterval(progressInterval);

      if (!res.ok) throw new Error(`Upload failed: HTTP ${res.status}`);

      // Mark all as done
      setUploadQueue((prev) =>
        prev.map((item) => ({ ...item, progress: 100, status: 'done' as const }))
      );

      showToast(t('admin.media.upload_complete'), 'success');

      // Refresh the grid after a brief moment
      setTimeout(() => {
        setUploadQueue([]);
        setUploading(false);
        fetchMedia();
      }, 800);
    } catch (err) {
      clearInterval(progressInterval);
      console.warn('Upload failed:', (err as Error).message);
      setUploadQueue((prev) =>
        prev.map((item) =>
          item.status !== 'done'
            ? { ...item, status: 'error' as const, progress: 0 }
            : item
        )
      );
      showToast(t('admin.media.upload_failed'), 'error');
      setUploading(false);
    }
  };

  // ─── Drag and drop handlers ─────────────────────────────────────
  const handleDragOver = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragOver(true);
  }, []);

  const handleDragLeave = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragOver(false);
  }, []);

  const handleDrop = useCallback(
    (e: React.DragEvent) => {
      e.preventDefault();
      e.stopPropagation();
      setIsDragOver(false);
      const files: File[] = Array.from(e.dataTransfer.files);
      if (files.length) handleFiles(files);
    },
    [selectedEventId]
  );

  const handleFileInput = (e: React.ChangeEvent<HTMLInputElement>) => {
    const files: File[] = Array.from(e.target.files || []);
    if (files.length) handleFiles(files);
    // Reset input so the same file can be re-selected
    if (fileInputRef.current) fileInputRef.current.value = '';
  };

  // ─── Delete photo ───────────────────────────────────────────────
  const handleDelete = async (id: number) => {
    try {
      await api.admin.deleteMedia(id);
      setPhotos((prev) => prev.filter((p) => p.id !== id));
      setConfirmDeleteId(null);
      showToast(t('admin.media.deleted'), 'success');
    } catch (err) {
      console.warn('Failed to delete media:', (err as Error).message);
      showToast(t('admin.media.upload_failed'), 'error');
    }
  };

  // ─── Visibility change (publish / unpublish) ─────────────────────
  const handleVisibilityChange = useCallback((id: number, updated: MediaItem) => {
    setPhotos((prev) => prev.map((p) => (p.id === id ? { ...p, ...updated } : p)));
  }, []);

  // ─── Cleanup object URLs on unmount ─────────────────────────────
  useEffect(() => {
    return () => {
      uploadQueue.forEach((item) => URL.revokeObjectURL(item.preview));
    };
  }, []);

  // ─── Helpers ────────────────────────────────────────────────────
  const selectedEvent = events.find((e) => e.id === selectedEventId);
  const filterEvent = events.find((e) => e.id === filterEventId);

  const formatEventDate = (event: TournamentEvent) => {
    if (!event.startDate) return '';
    const d = new Date(event.startDate);
    return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
  };

  return (
    <div className="space-y-8">
      {ToastOverlay}

      {/* ── Page Header ── */}
      <div className="flex items-center gap-4">
        <div className="p-2.5 bg-yellow-500/10 border border-yellow-500/20 rounded-xl">
          <Camera className="w-5 h-5 text-yellow-500" />
        </div>
        <div>
          <h2 className="text-lg font-black text-white uppercase italic tracking-tighter">
            {t('admin.media.title')}
          </h2>
          <p className="text-xs text-zinc-500 mt-0.5">{t('admin.media.subtitle')}</p>
        </div>
      </div>

      {/* ── Event Selector ── */}
      <div className="relative">
        <label className="block text-[11px] font-semibold text-zinc-500 uppercase tracking-wider mb-2">
          {t('admin.media.select_event')}
        </label>
        <button
          onClick={() => setEventDropdownOpen(!eventDropdownOpen)}
          className={cn(
            'w-full sm:w-80 flex items-center justify-between gap-3 px-4 py-3',
            'bg-zinc-900/60 border rounded-xl text-sm transition-all duration-200',
            'hover:bg-zinc-800/60',
            eventDropdownOpen
              ? 'border-yellow-500/40 ring-1 ring-yellow-500/10'
              : 'border-zinc-800/60'
          )}
        >
          <span className={selectedEvent ? 'text-white' : 'text-zinc-500'}>
            {selectedEvent
              ? `${selectedEvent.name}${selectedEvent.startDate ? ` \u2022 ${formatEventDate(selectedEvent)}` : ''}`
              : t('admin.media.select_event')}
          </span>
          <ChevronDown
            className={cn(
              'w-4 h-4 text-zinc-500 transition-transform duration-200',
              eventDropdownOpen && 'rotate-180'
            )}
          />
        </button>

        <AnimatePresence>
          {eventDropdownOpen && (
            <motion.div
              initial={{ opacity: 0, y: -4, scale: 0.98 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, y: -4, scale: 0.98 }}
              transition={{ duration: 0.15 }}
              className="absolute z-30 mt-2 w-full sm:w-80 bg-zinc-900/95 backdrop-blur-xl border border-zinc-800/60 rounded-xl shadow-2xl shadow-black/40 overflow-hidden"
            >
              <div className="max-h-60 overflow-y-auto py-1">
                {events.map((event) => (
                  <button
                    key={event.id}
                    onClick={() => {
                      setSelectedEventId(event.id);
                      setEventDropdownOpen(false);
                    }}
                    className={cn(
                      'w-full text-left px-4 py-2.5 text-sm transition-colors',
                      'hover:bg-zinc-800/60',
                      selectedEventId === event.id
                        ? 'text-yellow-500 bg-yellow-500/5'
                        : 'text-zinc-300'
                    )}
                  >
                    <span className="font-medium">{event.name}</span>
                    {event.startDate && (
                      <span className="text-zinc-600 ml-2 text-xs">
                        {formatEventDate(event)}
                      </span>
                    )}
                  </button>
                ))}
                {events.length === 0 && (
                  <p className="px-4 py-3 text-xs text-zinc-600">{t('admin.media.no_events')}</p>
                )}
              </div>
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* ── Album & Tags ── */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-[11px] font-semibold text-zinc-500 uppercase tracking-wider mb-2">
            {t('admin.media.album_name')}
          </label>
          <input
            type="text"
            value={albumName}
            onChange={(e) => setAlbumName(e.target.value)}
            placeholder={t('admin.media.album_name_placeholder')}
            className="w-full px-4 py-3 bg-zinc-900/60 border border-zinc-800/60 rounded-xl text-sm text-white placeholder-zinc-600 outline-none focus:border-yellow-500/40 focus:ring-1 focus:ring-yellow-500/10 transition-all duration-200"
          />
        </div>
        <div>
          <label className="block text-[11px] font-semibold text-zinc-500 uppercase tracking-wider mb-2">
            {t('admin.media.tags')}
          </label>
          <input
            type="text"
            value={tagsValue}
            onChange={(e) => setTagsValue(e.target.value)}
            placeholder={t('admin.media.tags_placeholder')}
            className="w-full px-4 py-3 bg-zinc-900/60 border border-zinc-800/60 rounded-xl text-sm text-white placeholder-zinc-600 outline-none focus:border-yellow-500/40 focus:ring-1 focus:ring-yellow-500/10 transition-all duration-200"
          />
        </div>
      </div>

      {/* ── Upload Zone ── */}
      <motion.div
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.1, duration: 0.35 }}
      >
        <div
          onDragOver={handleDragOver}
          onDragLeave={handleDragLeave}
          onDrop={handleDrop}
          onClick={() => fileInputRef.current?.click()}
          className={cn(
            'relative cursor-pointer group rounded-2xl transition-all duration-300 overflow-hidden',
            'border-2 border-dashed',
            isDragOver
              ? 'border-yellow-500/60 bg-yellow-500/5 scale-[1.01]'
              : 'border-zinc-800/50 bg-zinc-900/30 hover:border-zinc-700/60 hover:bg-zinc-900/50'
          )}
        >
          {/* Subtle diagonal stripes when dragging */}
          {isDragOver && (
            <div
              className="absolute inset-0 opacity-[0.03] pointer-events-none"
              style={{
                backgroundImage:
                  'repeating-linear-gradient(45deg, transparent, transparent 10px, #eab308 10px, #eab308 11px)',
              }}
            />
          )}

          <div className="relative px-6 py-12 sm:py-16 flex flex-col items-center text-center">
            <div
              className={cn(
                'w-14 h-14 rounded-2xl flex items-center justify-center mb-4 transition-all duration-300',
                isDragOver
                  ? 'bg-yellow-500/15 border border-yellow-500/30 scale-110'
                  : 'bg-zinc-800/50 border border-zinc-700/30 group-hover:bg-zinc-800/70'
              )}
            >
              <Upload
                className={cn(
                  'w-6 h-6 transition-colors duration-300',
                  isDragOver ? 'text-yellow-500' : 'text-zinc-500 group-hover:text-zinc-400'
                )}
              />
            </div>

            <p
              className={cn(
                'text-sm font-semibold mb-1 transition-colors',
                isDragOver ? 'text-yellow-500' : 'text-zinc-300'
              )}
            >
              {t('admin.media.drop_files')}
            </p>
            <p className="text-xs text-zinc-600">{t('admin.media.or_click')}</p>
            <p className="text-[10px] text-zinc-700 mt-2">{t('admin.media.accepted_formats')}</p>
          </div>

          <input
            ref={fileInputRef}
            type="file"
            accept="image/jpeg,image/png,image/webp,image/gif"
            multiple
            onChange={handleFileInput}
            className="hidden"
          />
        </div>
      </motion.div>

      {/* ── Upload Progress Queue ── */}
      <AnimatePresence>
        {uploadQueue.length > 0 && (
          <motion.div
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: 'auto' }}
            exit={{ opacity: 0, height: 0 }}
            transition={{ duration: 0.3 }}
            className="overflow-hidden"
          >
            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3">
              {uploadQueue.map((item) => (
                <motion.div
                  key={item.id}
                  initial={{ opacity: 0, scale: 0.9 }}
                  animate={{ opacity: 1, scale: 1 }}
                  className="relative aspect-square rounded-xl overflow-hidden bg-zinc-900/60 border border-zinc-800/40"
                >
                  <img
                    src={item.preview}
                    alt=""
                    className="w-full h-full object-cover"
                  />
                  {/* Overlay with progress */}
                  <div className="absolute inset-0 bg-black/50 flex flex-col items-center justify-center">
                    {item.status === 'done' ? (
                      <motion.div
                        initial={{ scale: 0 }}
                        animate={{ scale: 1 }}
                        transition={{ type: 'spring', stiffness: 400, damping: 20 }}
                      >
                        <div className="w-10 h-10 rounded-full bg-emerald-500/20 border border-emerald-500/40 flex items-center justify-center">
                          <Check className="w-5 h-5 text-emerald-400" />
                        </div>
                      </motion.div>
                    ) : item.status === 'error' ? (
                      <div className="w-10 h-10 rounded-full bg-red-500/20 border border-red-500/40 flex items-center justify-center">
                        <X className="w-5 h-5 text-red-400" />
                      </div>
                    ) : (
                      <>
                        <Loader2 className="w-6 h-6 text-yellow-500 animate-spin mb-2" />
                        <div className="w-3/4 h-1 bg-zinc-700/60 rounded-full overflow-hidden">
                          <motion.div
                            className="h-full bg-yellow-500 rounded-full"
                            initial={{ width: 0 }}
                            animate={{ width: `${item.progress}%` }}
                            transition={{ duration: 0.2 }}
                          />
                        </div>
                        <span className="text-[10px] text-zinc-400 mt-1">
                          {Math.round(item.progress)}%
                        </span>
                      </>
                    )}
                  </div>
                </motion.div>
              ))}
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* ── Filter Bar ── */}
      <div className="flex items-center justify-between gap-4 flex-wrap">
        <div className="flex items-center gap-3">
          <span className="text-xs font-semibold text-zinc-500 uppercase tracking-wider">
            {t('admin.media.filter_event')}
          </span>
          <div className="relative">
            <button
              onClick={() => setFilterDropdownOpen(!filterDropdownOpen)}
              className={cn(
                'flex items-center gap-2 px-3 py-1.5 text-xs font-medium rounded-lg transition-all duration-200',
                'bg-zinc-900/60 border hover:bg-zinc-800/60',
                filterDropdownOpen
                  ? 'border-yellow-500/30 text-yellow-500'
                  : 'border-zinc-800/60 text-zinc-400'
              )}
            >
              {filterEvent ? filterEvent.name : t('admin.media.all_events')}
              <ChevronDown
                className={cn(
                  'w-3 h-3 transition-transform duration-200',
                  filterDropdownOpen && 'rotate-180'
                )}
              />
            </button>

            <AnimatePresence>
              {filterDropdownOpen && (
                <motion.div
                  initial={{ opacity: 0, y: -4, scale: 0.98 }}
                  animate={{ opacity: 1, y: 0, scale: 1 }}
                  exit={{ opacity: 0, y: -4, scale: 0.98 }}
                  transition={{ duration: 0.15 }}
                  className="absolute z-30 mt-1 left-0 min-w-[200px] bg-zinc-900/95 backdrop-blur-xl border border-zinc-800/60 rounded-xl shadow-2xl shadow-black/40 overflow-hidden"
                >
                  <div className="max-h-48 overflow-y-auto py-1">
                    <button
                      onClick={() => {
                        setFilterEventId(null);
                        setFilterDropdownOpen(false);
                      }}
                      className={cn(
                        'w-full text-left px-3 py-2 text-xs transition-colors hover:bg-zinc-800/60',
                        !filterEventId ? 'text-yellow-500 bg-yellow-500/5' : 'text-zinc-300'
                      )}
                    >
                      {t('admin.media.all_events')}
                    </button>
                    {events.map((event) => (
                      <button
                        key={event.id}
                        onClick={() => {
                          setFilterEventId(event.id);
                          setFilterDropdownOpen(false);
                        }}
                        className={cn(
                          'w-full text-left px-3 py-2 text-xs transition-colors hover:bg-zinc-800/60',
                          filterEventId === event.id
                            ? 'text-yellow-500 bg-yellow-500/5'
                            : 'text-zinc-300'
                        )}
                      >
                        {event.name}
                      </button>
                    ))}
                  </div>
                </motion.div>
              )}
            </AnimatePresence>
          </div>
        </div>

        {photos.length > 0 && (
          <span className="text-xs text-zinc-600">
            {t('admin.media.photos_count').replace('{count}', String(photos.length))}
          </span>
        )}
      </div>

      {/* ── Photo Grid ── */}
      {loading ? (
        <div className="flex items-center justify-center py-20">
          <Loader2 className="w-6 h-6 text-zinc-600 animate-spin" />
        </div>
      ) : photos.length === 0 ? (
        <motion.div
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          className="flex flex-col items-center justify-center py-20 text-center"
        >
          <div className="w-16 h-16 rounded-2xl bg-zinc-900/60 border border-zinc-800/40 flex items-center justify-center mb-4">
            <ImageOff className="w-7 h-7 text-zinc-700" />
          </div>
          <p className="text-sm font-semibold text-zinc-500 mb-1">
            {t('admin.media.no_photos')}
          </p>
          <p className="text-xs text-zinc-700 max-w-xs">
            {t('admin.media.no_photos_desc')}
          </p>
        </motion.div>
      ) : (
        <motion.div
          className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3 sm:gap-4"
          variants={containerVariants}
          initial="hidden"
          animate="show"
        >
          {photos.map((photo) => (
            <React.Fragment key={photo.id}>
              <PhotoCard
                photo={photo}
                confirmDeleteId={confirmDeleteId}
                setConfirmDeleteId={setConfirmDeleteId}
                onDelete={handleDelete}
                onVisibilityChange={handleVisibilityChange}
                t={t}
              />
            </React.Fragment>
          ))}
        </motion.div>
      )}
    </div>
  );
}

// ─── Photo Card ───────────────────────────────────────────────────
interface PhotoCardProps {
  photo: MediaItem;
  confirmDeleteId: number | null;
  setConfirmDeleteId: (id: number | null) => void;
  onDelete: (id: number) => void;
  onVisibilityChange: (id: number, updated: MediaItem) => void;
  t: (key: string) => string;
}

function PhotoCard({ photo, confirmDeleteId, setConfirmDeleteId, onDelete, onVisibilityChange, t }: PhotoCardProps) {
  const { showToast, ToastOverlay } = useToast();
  const [captionValue, setCaptionValue] = useState(photo.caption || '');
  const [editingCaption, setEditingCaption] = useState(false);
  const [confirmPublish, setConfirmPublish] = useState(false);
  const [publishBusy, setPublishBusy] = useState(false);
  const cardVariants = useListItemVariants();
  const isConfirming = confirmDeleteId === photo.id;

  const resolveUrl = (url: string) => {
    if (!url) return '';
    if (url.startsWith('http')) return url;
    const baseUrl = (API_URL || '').replace('/api', '');
    return url.startsWith('/') ? `${baseUrl}${url}` : url;
  };

  const visibilityLabel = () => {
    if (photo.visibility === 'PUBLIC') return t('admin.media.visibility_public');
    if (photo.visibility === 'UNLISTED') return t('admin.media.visibility_unlisted');
    return t('admin.media.visibility_draft');
  };

  const handlePublish = async () => {
    setConfirmPublish(false);
    setPublishBusy(true);
    try {
      const updated = await api.admin.publishMedia(photo.id) as MediaItem;
      onVisibilityChange(photo.id, updated);
      showToast(t('admin.media.publish_success'), 'success');
    } catch (err) {
      console.warn('Failed to publish media:', (err as Error).message);
      showToast(t('admin.media.publish_failed'), 'error');
    } finally {
      setPublishBusy(false);
    }
  };

  const handleUnpublish = async () => {
    setPublishBusy(true);
    try {
      const updated = await api.admin.unpublishMedia(photo.id) as MediaItem;
      onVisibilityChange(photo.id, updated);
      showToast(t('admin.media.unpublish_success'), 'success');
    } catch (err) {
      console.warn('Failed to unpublish media:', (err as Error).message);
      showToast(t('admin.media.unpublish_failed'), 'error');
    } finally {
      setPublishBusy(false);
    }
  };

  return (
    <motion.div
      variants={cardVariants}
      layout
      className="group relative rounded-xl overflow-hidden bg-zinc-900/50 border border-zinc-800/40 backdrop-blur-sm"
    >
      {ToastOverlay}

      {/* Thumbnail */}
      <div className="aspect-square overflow-hidden">
        <img
          src={resolveUrl(photo.url)}
          alt={photo.caption || ''}
          loading="lazy"
          className="w-full h-full object-cover transition-transform duration-500 group-hover:scale-105"
        />
      </div>

      {/* Hover overlay with delete */}
      <div className="absolute inset-0 bg-gradient-to-t from-black/70 via-transparent to-transparent opacity-0 group-hover:opacity-100 transition-opacity duration-300 pointer-events-none" />

      {/* Delete button */}
      <div className="absolute top-2 right-2 opacity-0 group-hover:opacity-100 transition-opacity duration-200">
        <AnimatePresence mode="wait">
          {isConfirming ? (
            <motion.div
              key="confirm"
              initial={{ scale: 0.8, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              exit={{ scale: 0.8, opacity: 0 }}
              className="flex items-center gap-1"
            >
              <button
                onClick={() => onDelete(photo.id)}
                className="px-2 py-1 text-[10px] font-bold text-red-400 bg-red-500/20 border border-red-500/30 rounded-lg backdrop-blur-md hover:bg-red-500/30 transition-colors"
              >
                {t('admin.media.delete_confirm')}
              </button>
              <button
                onClick={() => setConfirmDeleteId(null)}
                className="p-1 bg-zinc-800/80 border border-zinc-700/40 rounded-lg backdrop-blur-md hover:bg-zinc-700/80 transition-colors"
              >
                <X className="w-3 h-3 text-zinc-400" />
              </button>
            </motion.div>
          ) : (
            <motion.button
              key="delete"
              initial={{ scale: 0.8, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              exit={{ scale: 0.8, opacity: 0 }}
              onClick={() => setConfirmDeleteId(photo.id)}
              className="p-1.5 bg-zinc-900/80 border border-zinc-800/50 rounded-lg backdrop-blur-md hover:bg-red-500/20 hover:border-red-500/30 transition-colors"
            >
              <Trash2 className="w-3.5 h-3.5 text-zinc-400 group-hover:text-red-400 transition-colors" />
            </motion.button>
          )}
        </AnimatePresence>
      </div>

      {/* Caption / info strip */}
      <div className="px-3 py-2.5 border-t border-zinc-800/30">
        {editingCaption ? (
          <input
            autoFocus
            value={captionValue}
            onChange={(e) => setCaptionValue(e.target.value)}
            onBlur={() => setEditingCaption(false)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' || e.key === 'Escape') setEditingCaption(false);
            }}
            placeholder={t('admin.media.caption')}
            className="w-full bg-transparent text-xs text-zinc-300 placeholder-zinc-700 outline-none border-b border-yellow-500/30 pb-0.5"
          />
        ) : (
          <button
            onClick={() => setEditingCaption(true)}
            className="w-full text-left"
          >
            <p className="text-xs text-zinc-500 truncate hover:text-zinc-300 transition-colors">
              {captionValue || t('admin.media.caption')}
            </p>
          </button>
        )}
        {photo.album && (
          <p className="text-[10px] text-yellow-500/70 mt-1 truncate font-medium">{photo.album}</p>
        )}
        {photo.eventName && (
          <p className="text-[10px] text-zinc-700 mt-1 truncate">{photo.eventName}</p>
        )}
        {photo.tags && (
          <div className="flex flex-wrap gap-1 mt-1.5">
            {photo.tags.split(',').map((tag, i) => (
              <span key={i} className="text-[9px] text-zinc-500 bg-zinc-800/60 px-1.5 py-0.5 rounded">
                {tag.trim()}
              </span>
            ))}
          </div>
        )}

        {/* Visibility status + publish/unpublish */}
        <div className="flex items-center justify-between mt-2 pt-2 border-t border-zinc-800/20">
          <span className={cn(
            'text-[10px] font-semibold',
            photo.visibility === 'PUBLIC' ? 'text-emerald-400/80' :
            photo.visibility === 'UNLISTED' ? 'text-zinc-500' :
            'text-red-400/70'
          )}>
            {visibilityLabel()}
          </span>

          {/* Publish confirmation inline dialog */}
          <AnimatePresence mode="wait">
            {confirmPublish ? (
              <motion.div
                key="confirm-pub"
                initial={{ opacity: 0, scale: 0.9 }}
                animate={{ opacity: 1, scale: 1 }}
                exit={{ opacity: 0, scale: 0.9 }}
                className="flex items-center gap-1"
              >
                <button
                  onClick={handlePublish}
                  disabled={publishBusy}
                  className="px-2 py-0.5 text-[10px] font-bold text-emerald-400 bg-emerald-500/10 border border-emerald-500/25 rounded hover:bg-emerald-500/20 transition-colors disabled:opacity-50"
                >
                  {t('admin.media.publish')}
                </button>
                <button
                  onClick={() => setConfirmPublish(false)}
                  className="p-0.5 text-zinc-600 hover:text-zinc-400 transition-colors"
                >
                  <X className="w-3 h-3" />
                </button>
              </motion.div>
            ) : photo.visibility === 'PUBLIC' ? (
              <motion.button
                key="unpublish-btn"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                onClick={handleUnpublish}
                disabled={publishBusy}
                className="text-[10px] text-zinc-500 hover:text-zinc-300 transition-colors disabled:opacity-40"
              >
                {t('admin.media.unpublish')}
              </motion.button>
            ) : (
              <motion.button
                key="publish-btn"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                onClick={() => setConfirmPublish(true)}
                disabled={publishBusy}
                className="text-[10px] text-zinc-500 hover:text-emerald-400 transition-colors disabled:opacity-40"
              >
                {t('admin.media.publish')}
              </motion.button>
            )}
          </AnimatePresence>
        </div>
      </div>
    </motion.div>
  );
}
