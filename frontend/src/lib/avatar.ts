/**
 * Single source of truth for resolving an avatar URL from a user/player.
 *
 * Backend exposes three photo-like fields:
 *   - `User.photoUrl`         — user's avatar (google / upload)
 *   - `Player.photo`          — mapped from Player.photoUrl (regular avatar)
 *   - `Player.playerPhotoUrl` — premium / printed-card pose
 *
 * Consumers previously hand-rolled 3-4 level coalesce chains. Centralising
 * here makes the precedence explicit and prevents future drift.
 *
 * Precedence:
 *   1. The entity's own photo (user.photoUrl OR player.playerPhotoUrl OR player.photo)
 *   2. The linked other-side entity's photo, when present
 *   3. null (caller renders a fallback icon)
 */

interface UserLike {
  photoUrl?: string | null;
}

interface PlayerLike {
  photo?: string | null;
  photoUrl?: string | null;
  playerPhotoUrl?: string | null;
}

/** Resolve avatar for a user row that may be linked to a player. */
export function userAvatar(user: UserLike, linkedPlayer?: PlayerLike | null): string | null {
  return user.photoUrl || linkedPlayer?.playerPhotoUrl || linkedPlayer?.photo || null;
}

/** Resolve avatar for a player row. Prefer the premium pose, else fall back to the regular photo. */
export function playerAvatar(player: PlayerLike): string | null {
  return player.playerPhotoUrl || player.photo || null;
}
