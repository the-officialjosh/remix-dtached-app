import { clsx, type ClassValue } from 'clsx';
import { twMerge } from 'tailwind-merge';
import type { TournamentEvent } from '../types';

/** Zero scores, jersey numbers and fees are meaningful values. */
export function isPresent<T>(value: T | null | undefined): value is NonNullable<T> {
  return value !== null && value !== undefined;
}

/** API event dates are calendar days. Keep the last day visible until local midnight. */
export function eventIsCurrent(endDate: string, now = new Date()): boolean {
  return new Date(endDate + 'T23:59:59.999') >= now;
}

export function nextPublishedEvent(events: TournamentEvent[]): TournamentEvent | undefined {
  return events
    .filter(event => eventIsCurrent(event.endDate))
    .sort((a, b) => a.startDate.localeCompare(b.startDate))[0];
}

export function eventDateRange(event: TournamentEvent, language: string): string {
  const start = new Date(event.startDate + 'T00:00:00');
  const end = new Date(event.endDate + 'T00:00:00');
  if (!(start <= end)) return '';
  return new Intl.DateTimeFormat(language === 'fr' ? 'fr-CA' : 'en-CA', {
    month: 'long', day: 'numeric', year: 'numeric',
  }).formatRange(start, end);
}

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

/** Format a backend role like "TEAM_MANAGER" into "Team Manager" */
export function formatRole(role: string | null | undefined): string {
  if (!role) return 'Member';
  return role
    .split('_')
    .map((w) => w.charAt(0) + w.slice(1).toLowerCase())
    .join(' ');
}

/** Canonical team staff role formatter — always use this for TeamStaffRole display */
const STAFF_ROLE_LABELS: Record<string, string> = {
  HEAD_COACH: 'Head Coach',
  ASSISTANT_COACH: 'Coach',
  TEAM_MANAGER: 'Team Manager',
};

export function formatStaffRole(role: string | null | undefined): string {
  if (!role) return 'Staff';
  return STAFF_ROLE_LABELS[role] || formatRole(role);
}

/** Returns Tailwind text + bg classes for a user role badge */
export function roleColor(role: string): string {
  switch (role) {
    case 'ADMIN': return 'text-red-400 bg-red-500/10';
    case 'STAFF': return 'text-blue-400 bg-blue-500/10';
    case 'COACH': return 'text-yellow-500 bg-yellow-500/10';
    case 'TEAM_MANAGER': return 'text-orange-400 bg-orange-500/10';
    case 'PLAYER': return 'text-green-400 bg-green-500/10';
    default: return 'text-zinc-400 bg-zinc-500/10';
  }
}

/** Returns Tailwind bg + text + border classes for an approval-style status badge */
export function approvalStatusClasses(status: string): string {
  switch (status?.toUpperCase()) {
    case 'APPROVED': case 'MATCHED': return 'bg-green-500/10 text-green-400 border-green-500/20';
    case 'REJECTED': return 'bg-red-500/10 text-red-400 border-red-500/20';
    case 'ARCHIVED': return 'bg-zinc-600/10 text-zinc-500 border-zinc-600/20';
    default: return 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20';
  }
}

/** Returns a simple Tailwind text color class for an approval-style status */
export function approvalStatusTextColor(status: string): string {
  switch (status?.toUpperCase()) {
    case 'APPROVED': return 'text-green-500';
    case 'REJECTED': return 'text-red-500';
    default: return 'text-yellow-500';
  }
}
