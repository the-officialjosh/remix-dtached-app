-- V92: required_card_tier on tournament_events (issue #881 H.10).
--
-- Minimum active card tier a player must hold to register for this event.
-- Default 1 matches the existing floor on players.active_card_tier — legacy
-- events become unconstrained by definition. Enforcement lives in
-- EligibilityService (CardTierRule); the column here is the rule's datum.

ALTER TABLE tournament_events
    ADD COLUMN IF NOT EXISTS required_card_tier INTEGER NOT NULL DEFAULT 1;
