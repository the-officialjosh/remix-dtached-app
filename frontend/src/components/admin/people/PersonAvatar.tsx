import React, { useEffect, useState } from 'react';
import { UserCircle } from 'lucide-react';

interface PersonAvatarProps {
  src?: string | null;
  name?: string;
  tone?: 'neutral' | 'player';
}

/**
 * Small avatar (32px) used in the People hub rows. Falls back to a tinted
 * UserCircle when the src is missing OR when the image fails to load — the
 * previous `display:none` onError handler left an empty slot (#734).
 */
export function PersonAvatar({ src, name, tone = 'neutral' }: PersonAvatarProps) {
  const toneClass = tone === 'player'
    ? 'bg-blue-500/15 text-blue-400'
    : 'bg-zinc-800 text-zinc-400';
  const [broken, setBroken] = useState(false);
  useEffect(() => { setBroken(false); }, [src]);

  if (src && !broken) {
    return (
      <img
        src={src}
        alt={name || ''}
        loading="lazy"
        onError={() => setBroken(true)}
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
