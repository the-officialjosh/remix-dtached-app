import React from 'react';
import { UserCircle } from 'lucide-react';

interface PersonAvatarProps {
  src?: string | null;
  name?: string;
  tone?: 'neutral' | 'player';
}

/**
 * Small avatar (32px) used in the People hub rows. Falls back to a
 * tinted UserCircle when no image is available; hides the img on error
 * so a broken URL doesn't show a browser-default broken-image icon.
 */
export function PersonAvatar({ src, name, tone = 'neutral' }: PersonAvatarProps) {
  const toneClass = tone === 'player'
    ? 'bg-blue-500/15 text-blue-400'
    : 'bg-zinc-800 text-zinc-400';
  if (src) {
    return (
      <img
        src={src}
        alt={name || ''}
        loading="lazy"
        onError={e => { (e.currentTarget as HTMLImageElement).style.display = 'none'; }}
        className="w-8 h-8 rounded-xl object-cover bg-zinc-900"
      />
    );
  }
  return (
    <div className={`w-8 h-8 rounded-xl flex items-center justify-center ${toneClass}`}>
      <UserCircle className="w-4 h-4" />
    </div>
  );
}
