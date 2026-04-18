import type { Player } from '../types';

/**
 * Single source of truth for whether a player profile is "complete".
 * Mirrored on the backend by `Player.isProfileComplete()` — keep the two
 * lists in sync. Required for unlocking the Premium card tier and for the
 * dashboard checklist progress ring.
 */
export function isProfileComplete(player: Player | null | undefined): boolean {
  if (!player) return false;
  const fields: Array<unknown> = [
    player.firstName,
    player.lastName,
    player.position,
    player.height,
    player.weight,
    player.city,
    player.provinceState || player.province,
    player.number || player.jerseyNumber,
    player.dob,
    player.gender,
    player.bio,
    player.preferredCategory,
  ];
  return fields.every((f) => !!f);
}
