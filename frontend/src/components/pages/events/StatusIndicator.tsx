import React from 'react';
import { AlertTriangle } from 'lucide-react';
import { cn } from '../../../lib/utils';

interface StatusIndicatorProps {
  status: 'open' | 'closing_soon' | 'closed';
  t: (key: string) => string;
  size?: 'sm' | 'md';
}

/** Status indicator — no pills/chips, uses icon + text inline */
export function StatusIndicator({ status, t, size = 'md' }: StatusIndicatorProps) {
  const small = size === 'sm';

  if (status === 'closed') {
    return (
      <div className={cn(
        'flex items-center gap-1.5 bg-black/50 backdrop-blur-md rounded-lg',
        small ? 'px-2 py-1' : 'px-3 py-1.5',
      )}>
        <div className="w-1.5 h-1.5 bg-zinc-500 rounded-full" />
        <span className={cn('text-zinc-400 font-bold uppercase tracking-wider', small ? 'text-[9px]' : 'text-[10px]')}>
          {t('events.status.closed')}
        </span>
      </div>
    );
  }

  if (status === 'closing_soon') {
    return (
      <div className={cn(
        'flex items-center gap-1.5 bg-black/50 backdrop-blur-md rounded-lg',
        small ? 'px-2 py-1' : 'px-3 py-1.5',
      )}>
        <AlertTriangle className={cn('text-amber-400', small ? 'w-3 h-3' : 'w-3.5 h-3.5')} />
        <span className={cn('text-amber-400 font-bold uppercase tracking-wider', small ? 'text-[9px]' : 'text-[10px]')}>
          {t('events.status.closing_soon')}
        </span>
      </div>
    );
  }

  return (
    <div className={cn(
      'flex items-center gap-1.5 bg-black/50 backdrop-blur-md rounded-lg',
      small ? 'px-2 py-1' : 'px-3 py-1.5',
    )}>
      <div className="relative">
        <div className="w-1.5 h-1.5 bg-emerald-500 rounded-full" />
        <div className="absolute inset-0 w-1.5 h-1.5 bg-emerald-500 rounded-full animate-ping" />
      </div>
      <span className={cn('text-emerald-400 font-bold uppercase tracking-wider', small ? 'text-[9px]' : 'text-[10px]')}>
        {t('events.status.open')}
      </span>
    </div>
  );
}
