-- Performance indexes for hot-path foreign keys + user search (#208, #242).
--
-- 1. B-tree indexes on foreign keys in players/payments.
--    Player.userId / teamId and Payment.userId / teamId are routinely used in
--    WHERE and JOIN clauses (per-user and per-team lookups across admin,
--    coach, and payment-reconciliation flows). Without these, PostgreSQL
--    falls back to seq scans on growing tables.
--
-- 2. pg_trgm + GIN indexes for UserRepository.searchUsers (#242).
--    The query filters with LOWER(column) LIKE LOWER('%search%'). A leading
--    wildcard defeats a normal B-tree index. pg_trgm's GIN index on the
--    LOWER-expression form lets PostgreSQL use trigram matching, which is
--    index-eligible for ILIKE/LIKE on both sides of the pattern.
--
-- All statements are idempotent (IF NOT EXISTS) so re-running against an
-- environment that already carries subsets of these indexes is safe.
-- PostgreSQL-only; the H2 test DB skips this migration via Flyway disabled
-- in @DataJpaTest slice tests.

-- 1. Foreign-key B-tree indexes
CREATE INDEX IF NOT EXISTS idx_players_user_id ON players(user_id);
CREATE INDEX IF NOT EXISTS idx_players_team_id ON players(team_id);
CREATE INDEX IF NOT EXISTS idx_payments_user_id ON payments(user_id);
CREATE INDEX IF NOT EXISTS idx_payments_team_id ON payments(team_id);

-- 2. Trigram search indexes for UserRepository.searchUsers
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX IF NOT EXISTS idx_users_email_lower_trgm
    ON users USING gin (LOWER(email) gin_trgm_ops);

CREATE INDEX IF NOT EXISTS idx_users_first_name_lower_trgm
    ON users USING gin (LOWER(first_name) gin_trgm_ops);

CREATE INDEX IF NOT EXISTS idx_users_last_name_lower_trgm
    ON users USING gin (LOWER(last_name) gin_trgm_ops);
