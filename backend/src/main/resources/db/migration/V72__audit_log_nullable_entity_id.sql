-- #618: auth-failure audits legitimately have no target entity (user not yet
-- resolved), so entity_id must be nullable. Before this migration, every
-- OAuth-with-unknown-user or password-with-unknown-email login attempt
-- violated the NOT NULL constraint, rolling back the outer transaction and
-- surfacing as a 500 instead of a clean 401.
ALTER TABLE audit_log ALTER COLUMN entity_id DROP NOT NULL;
