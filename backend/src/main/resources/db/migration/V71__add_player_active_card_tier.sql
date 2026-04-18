-- V71: add active + max-unlocked card tier columns to players
-- Issue #581 — persists which player-card visual the player has selected
-- (`active_card_tier`) plus the highest tier they've ever unlocked
-- (`max_unlocked_card_tier`, write-once ratchet via Stripe webhook).

ALTER TABLE players
    ADD COLUMN active_card_tier INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN max_unlocked_card_tier INTEGER NOT NULL DEFAULT 1;

-- Backfill: players who already paid for a card (is_verified = true) get
-- max=4 + active=4 so they immediately see their gold tier on next load.
UPDATE players
   SET active_card_tier = 4,
       max_unlocked_card_tier = 4
 WHERE is_verified = true;
