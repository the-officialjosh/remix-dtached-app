-- Backfill NULL user_tag for legacy accounts (#721).
--
-- V15 added the column as nullable with no backfill. Tag generation only runs
-- in new signup paths (AuthService, OAuthValidator), so every user created
-- before V15 renders as "—" in the admin People drawer.
--
-- Alphabet and length match com.dtached.shared.util.TagGenerator:
--   ABCDEFGHJKLMNPQRSTUVWXYZ23456789 (I, O, 1, 0 removed), length 8.
-- The column has a UNIQUE constraint, so retry on collision.

DO $$
DECLARE
  u_id BIGINT;
  new_tag TEXT;
  chars CONSTANT TEXT := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  attempts INT;
BEGIN
  FOR u_id IN SELECT id FROM users WHERE user_tag IS NULL LOOP
    attempts := 0;
    LOOP
      new_tag := '';
      FOR i IN 1..8 LOOP
        new_tag := new_tag || substr(chars, floor(random() * length(chars))::int + 1, 1);
      END LOOP;
      BEGIN
        UPDATE users SET user_tag = new_tag WHERE id = u_id;
        EXIT;
      EXCEPTION WHEN unique_violation THEN
        attempts := attempts + 1;
        IF attempts > 20 THEN
          RAISE EXCEPTION 'Could not generate unique user_tag for user % after 20 attempts', u_id;
        END IF;
      END;
    END LOOP;
  END LOOP;
END $$;
