-- Remove legacy entry_fee column from tournament_events.
-- Pricing is now handled entirely via event packages (EventPackage.priceCents).
ALTER TABLE tournament_events DROP COLUMN IF EXISTS entry_fee;
