-- Reclassify existing PLAYER_CARD payment rows (pre-#377).
--
-- Before this migration both PlayerCardSelfCheckoutStrategy and
-- PlayerCardByCoachCheckoutStrategy stamped paymentType = 'PLAYER_CARD'.
-- The orchestrator's fallback map only routed PLAYER_CARD → PlayerCardSelf,
-- so ALL settled rows historically dispatched to the Self strategy.
-- That is used here as the classification heuristic:
--
--   • If userId == player.user_id (player paid for themselves) → PLAYER_CARD_SELF
--   • If userId != player.user_id (a different user paid)      → PLAYER_CARD_BY_COACH
--   • If no matching player row exists (data gap)              → PLAYER_CARD_SELF (safe default)
--
-- The conservative PLAYER_CARD_SELF default is safe because the webhook was
-- always dispatching to PlayerCardSelf anyway, so no ByCoach side-effects
-- have ever fired for these rows.

UPDATE payments p
SET payment_type = 'PLAYER_CARD_BY_COACH'
WHERE p.payment_type = 'PLAYER_CARD'
  AND EXISTS (
      SELECT 1
      FROM players pl
      WHERE pl.id = p.player_id
        AND pl.user_id IS DISTINCT FROM p.user_id
  );

UPDATE payments
SET payment_type = 'PLAYER_CARD_SELF'
WHERE payment_type = 'PLAYER_CARD';
