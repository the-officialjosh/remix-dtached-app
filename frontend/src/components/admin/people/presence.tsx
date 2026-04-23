import React from 'react';
import { timeAgo } from '../../../lib/timeAgo';

export const ONLINE_THRESHOLD_MS = 2 * 60 * 1000;

/**
 * Server timestamps come back without a zone suffix in some places.
 * Normalise to UTC before parsing so Date.now() - ts works regardless
 * of the client locale.
 */
export function parseServerTimestamp(value?: string | null): number | null {
  if (!value) return null;
  const normalized = value.endsWith('Z') || value.includes('+') || value.includes('-', 10)
    ? value
    : value + 'Z';
  const ts = new Date(normalized).getTime();
  return Number.isNaN(ts) ? null : ts;
}

export function isOnline(lastActiveAt?: string | null): boolean {
  const ts = parseServerTimestamp(lastActiveAt);
  if (ts === null) return false;
  return Date.now() - ts < ONLINE_THRESHOLD_MS;
}

/**
 * Render the presence badge — green dot + "online", grey + "2m ago",
 * or a muted "never active" when the user has no lastActiveAt.
 */
export function renderPresence(
  lastActiveAt: string | null | undefined,
  t: (k: string) => string,
): React.ReactElement {
  if (!lastActiveAt) {
    return (
      <span className="flex items-center gap-1.5">
        <span className="w-2 h-2 rounded-full bg-zinc-700" />
        <span className="text-xs font-bold text-zinc-500">{t('admin.people.never_active')}</span>
      </span>
    );
  }
  if (isOnline(lastActiveAt)) {
    return (
      <span className="flex items-center gap-1.5">
        <span className="w-2 h-2 rounded-full bg-green-400" />
        <span className="text-xs font-bold text-green-400">{t('admin.people.online')}</span>
      </span>
    );
  }
  return (
    <span className="flex items-center gap-1.5">
      <span className="w-2 h-2 rounded-full bg-zinc-500" />
      <span className="text-xs font-semibold text-zinc-400">{timeAgo(lastActiveAt)}</span>
    </span>
  );
}
