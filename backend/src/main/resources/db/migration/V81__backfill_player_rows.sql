-- Backfill minimal Player rows for role=PLAYER users missing them (#733).
--
-- Player rows were only created lazily on first profile save — users who
-- selected PLAYER at signup then abandoned onboarding never got a row, so
-- the admin People drawer showed no Player tab and no stats strip for them.
-- AuthService.selectRole, AdminUserService.changeUserRole, and
-- CoachApplicationService.reject now call ensurePlayerForUser; this migration
-- covers the historical gap.
--
-- NOT NULL columns without defaults are first_name / last_name; the rest
-- (status, is_verified, membership_status, jersey_confirmed, open_to_offers,
-- free_agent_visible, waiver_status, active_card_tier, max_unlocked_card_tier,
-- created_at) all have schema defaults and are left to them.
--
-- player_tag is UNIQUE — generation matches com.dtached.shared.util.TagGenerator
-- (alphabet ABCDEFGHJKLMNPQRSTUVWXYZ23456789, length 8), retry on collision.

DO $$
DECLARE
  u RECORD;
  new_tag TEXT;
  chars CONSTANT TEXT := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  attempts INT;
BEGIN
  FOR u IN
    SELECT id, first_name, last_name
      FROM users
     WHERE role = 'PLAYER'
       AND NOT EXISTS (
         SELECT 1 FROM players p
          WHERE p.user_id = users.id
            AND p.deleted_at IS NULL
       )
  LOOP
    attempts := 0;
    LOOP
      new_tag := '';
      FOR i IN 1..8 LOOP
        new_tag := new_tag || substr(chars, floor(random() * length(chars))::int + 1, 1);
      END LOOP;
      BEGIN
        INSERT INTO players (user_id, first_name, last_name, player_tag)
        VALUES (u.id, COALESCE(u.first_name, ''), COALESCE(u.last_name, ''), new_tag);
        EXIT;
      EXCEPTION WHEN unique_violation THEN
        attempts := attempts + 1;
        IF attempts > 20 THEN
          RAISE EXCEPTION 'Could not generate unique player_tag for user % after 20 attempts', u.id;
        END IF;
      END;
    END LOOP;
  END LOOP;
END $$;
