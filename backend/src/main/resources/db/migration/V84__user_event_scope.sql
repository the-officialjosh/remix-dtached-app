-- Tournament v2 foundation: per-event permission scopes for STAFF / REFEREE /
-- scorer roles. Replaces the idea of introducing a new global UserRole
-- (e.g. REFEREE) — per plan §13 decision 2, scope is event-bound and
-- additive.
--
-- One row per (user, event, scope). A user with scope=SCORER on event 42
-- may write live scores to games in event 42 but not event 43.
--
-- Scopes: ADMIN | SCORER | CHECKIN | MEDIA. Admin-global remains UserRole.
-- Anything here is additional, per-event capability.
--
-- Authored inline during Wave 1 (no dedicated master-plan issue — this
-- unblocks Group C (live scoring), Group H (check-in), and Group M.12
-- STAFF cleanup).

CREATE TABLE IF NOT EXISTS user_event_scopes (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    event_id    BIGINT NOT NULL REFERENCES tournament_events(id) ON DELETE CASCADE,
    scope       VARCHAR(32) NOT NULL,
    granted_by_user_id BIGINT REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at  TIMESTAMP,
    CONSTRAINT ck_user_event_scopes_scope
        CHECK (scope IN ('ADMIN', 'SCORER', 'CHECKIN', 'MEDIA'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_user_event_scope_active
    ON user_event_scopes(user_id, event_id, scope)
    WHERE revoked_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_user_event_scopes_event ON user_event_scopes(event_id);
CREATE INDEX IF NOT EXISTS idx_user_event_scopes_user  ON user_event_scopes(user_id);
