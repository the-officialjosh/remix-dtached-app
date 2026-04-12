-- V51: Remove legacy pricing tiers (FREE and TEAM_ENTRY).
-- Only PLAYER_CARD should remain. Team entry fees are now set per-event.

-- First, nullify any FK references from payments to the legacy tiers
UPDATE payments SET pricing_tier_id = NULL
  WHERE pricing_tier_id IN (SELECT id FROM pricing_tiers WHERE name IN ('FREE', 'TEAM_ENTRY'));

-- Delete the legacy tiers
DELETE FROM pricing_tiers WHERE name IN ('FREE', 'TEAM_ENTRY');
