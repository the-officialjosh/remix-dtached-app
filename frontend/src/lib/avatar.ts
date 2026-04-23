/**
 * Single source of truth for resolving an avatar URL from a user/player.
 *
 * Post W3b contract (#694), the backend exposes only two photo slots:
 *   - `User.photoUrl`    — user's avatar (Google / upload)
 *   - `Player.photoUrl`  — canonical player avatar, resolved server-side
 *     via `PlayerMapper.resolvePhotoUrl()` with the fallback chain
 *     `player.photoUrl → player.user.photoUrl → null`.
 *
 * The legacy `player.playerPhotoUrl` ("premium pose") slot and its
 * companion `player.photo` DTO alias were removed in the contract phase
 * alongside the `players.player_photo_url` DB column drop (V77).
 *
 * Precedence:
 *   1. The entity's own photo (user.photoUrl OR player.photoUrl)
 *   2. The linked other-side entity's photo, when present
 *   3. null (caller renders a fallback icon)
 */

interface UserLike {
  photoUrl?: string | null;
}

interface PlayerLike {
  photoUrl?: string | null;
}

/** Resolve avatar for a user row that may be linked to a player. */
export function userAvatar(user: UserLike, linkedPlayer?: PlayerLike | null): string | null {
  return user.photoUrl || linkedPlayer?.photoUrl || null;
}

/** Resolve avatar for a player row. Uses the canonical `photoUrl` slot. */
export function playerAvatar(player: PlayerLike): string | null {
  return player.photoUrl || null;
}
