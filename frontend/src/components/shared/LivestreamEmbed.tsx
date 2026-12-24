import { useMemo } from 'react';
import type { Livestream } from '../../lib/api/livestream';
import { useLanguage } from '../../lib/LanguageContext';

interface LivestreamEmbedProps {
  stream: Livestream;
  className?: string;
}

export function LivestreamEmbed({ stream, className = '' }: LivestreamEmbedProps) {
  const { t } = useLanguage();
  const embedUrl = useMemo(() => toEmbedUrl(stream), [stream]);

  if (!embedUrl) {
    return (
      <div className={`rounded-lg border border-zinc-800/50 bg-zinc-900/40 p-4 text-sm text-zinc-400 ${className}`}>
        {t('public.livestream.invalidUrl')}
      </div>
    );
  }

  return (
    <div className={`overflow-hidden rounded-lg border border-zinc-800/50 bg-zinc-900/40 ${className}`}>
      {stream.status === 'LIVE' && (
        <div className="flex items-center gap-2 bg-red-600 px-3 py-1 text-xs font-bold uppercase tracking-tight text-white">
          <span className="inline-block h-2 w-2 animate-pulse rounded-full bg-content-heading" />
          {t('public.livestream.liveNow')}
        </div>
      )}
      {stream.status === 'ENDED' && (
        <div className="bg-zinc-800 px-3 py-1 text-xs font-bold uppercase tracking-tight text-zinc-300">
          {t('public.livestream.ended')}
        </div>
      )}
      {stream.status === 'SCHEDULED' && (
        <div className="bg-zinc-800 px-3 py-1 text-xs font-bold uppercase tracking-tight text-zinc-300">
          {t('public.livestream.scheduled')}
        </div>
      )}
      <div className="relative aspect-video w-full bg-black">
        <iframe
          src={embedUrl}
          title={stream.title ?? t('public.livestream.defaultTitle')}
          className="absolute inset-0 h-full w-full"
          frameBorder={0}
          allow="autoplay; fullscreen; picture-in-picture"
          allowFullScreen
        />
      </div>
      {stream.title && (
        <div className="px-3 py-2 text-sm text-zinc-200">{stream.title}</div>
      )}
    </div>
  );
}

export function toEmbedUrl(stream: Pick<Livestream, 'provider' | 'url'>): string | null {
  const { provider, url } = stream;
  if (!url) return null;

  switch (provider) {
    case 'YOUTUBE': {
      const id = extractYoutubeId(url);
      return id ? `https://www.youtube.com/embed/${id}` : null;
    }
    case 'TWITCH': {
      const parent = typeof window !== 'undefined' ? window.location.hostname : 'dtached.ca';
      const channel = extractTwitchChannel(url);
      if (channel) return `https://player.twitch.tv/?channel=${channel}&parent=${parent}`;
      const video = extractTwitchVideo(url);
      if (video) return `https://player.twitch.tv/?video=v${video}&parent=${parent}`;
      return null;
    }
    case 'VIMEO': {
      const id = extractVimeoId(url);
      return id ? `https://player.vimeo.com/video/${id}` : null;
    }
    case 'CUSTOM':
      return url.startsWith('https://') ? url : null;
  }
}

function extractYoutubeId(url: string): string | null {
  const m = url.match(/(?:youtube\.com\/(?:watch\?v=|live\/|embed\/)|youtu\.be\/)([a-zA-Z0-9_-]{11})/);
  return m ? m[1] : null;
}

function extractTwitchChannel(url: string): string | null {
  const m = url.match(/twitch\.tv\/([a-zA-Z0-9_]{3,25})\/?$/);
  if (!m) return null;
  return m[1] === 'videos' ? null : m[1];
}

function extractTwitchVideo(url: string): string | null {
  const m = url.match(/twitch\.tv\/videos\/(\d+)/);
  return m ? m[1] : null;
}

function extractVimeoId(url: string): string | null {
  const m = url.match(/vimeo\.com\/(\d{7,})/);
  return m ? m[1] : null;
}
