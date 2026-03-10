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
  ASSISTANT_COACH: 'Assistant Coach',
  TEAM_MANAGER: 'Team Manager',
};

export function formatStaffRole(role: string | null | undefined): string {
  if (!role) return 'Staff';
  return STAFF_ROLE_LABELS[role] || formatRole(role);
}
