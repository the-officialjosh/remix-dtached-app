-- Refresh-token family tracking (#357).
--
-- A "family" is the chain of refresh tokens derived by successive rotations
-- from a single initial login. When a revoked (already-rotated) token is
-- replayed, the facade revokes every token in its family — the canonical
-- RFC 6749 §10.4 response to a rotation-chain anomaly.
--
-- Existing rows are backfilled with a fresh UUID each. They are effectively
-- orphaned chains (no known sibling tokens), so per-row families are the
-- safest backfill: a replay of any of them would revoke only itself, which
-- matches today's behaviour for pre-#357 tokens.

ALTER TABLE refresh_tokens ADD COLUMN family_id UUID;

UPDATE refresh_tokens SET family_id = gen_random_uuid() WHERE family_id IS NULL;

ALTER TABLE refresh_tokens ALTER COLUMN family_id SET NOT NULL;

CREATE INDEX idx_refresh_tokens_family ON refresh_tokens(family_id);
