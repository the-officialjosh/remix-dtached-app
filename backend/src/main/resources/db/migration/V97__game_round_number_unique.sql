-- A.9 (#731): enforce unique (event, round_label, game_number) triple for
-- labeled games so staff can't accidentally collide game numbers within a
-- round. Partial index: rows without a round/number assigned (and
-- soft-deleted rows) are ignored, mirroring the application-level query
-- guard in AdminGameService.patchGame.
--
-- No CONCURRENTLY here because Flyway runs each migration inside a
-- transaction. The games table is small in all current environments; a
-- short write lock during deploy is acceptable.
CREATE UNIQUE INDEX IF NOT EXISTS ux_games_event_round_number
    ON games (event_id, round_label, game_number)
    WHERE round_label IS NOT NULL
      AND game_number IS NOT NULL
      AND deleted_at IS NULL;
