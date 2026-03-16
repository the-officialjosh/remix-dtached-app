import { clsx, type ClassValue } from 'clsx';
import { twMerge } from 'tailwind-merge';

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
