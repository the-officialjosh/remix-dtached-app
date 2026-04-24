-- Issue #885 — H.11 per-event eligibility rule configuration.
--
-- Lets a tournament coordinator override default eligibility rules (e.g.
-- disable REQUIRE_PAYMENT for a specific event). event_eligibility_config is
-- soft-deleted and unique per (event, rule_type) among active rows.
-- event_eligibility_config_audit is append-only — it preserves the full
-- history of changes so we can answer "who toggled what and why?".
--
-- Column names: the override payload is stored in `rule_value` rather than
-- `value` because `value` is a reserved identifier in ANSI SQL / H2 and
-- would otherwise force us to quote it throughout.

CREATE TABLE event_eligibility_config (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL REFERENCES tournament_event(id),
    rule_type VARCHAR(64) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    rule_value VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT REFERENCES "user"(id),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by BIGINT REFERENCES "user"(id),
    deleted_at TIMESTAMP
);

CREATE UNIQUE INDEX idx_event_eligibility_config_active
    ON event_eligibility_config(event_id, rule_type)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_event_eligibility_config_event
    ON event_eligibility_config(event_id) WHERE deleted_at IS NULL;

CREATE TABLE event_eligibility_config_audit (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL,
    rule_type VARCHAR(64) NOT NULL,
    old_enabled BOOLEAN,
    new_enabled BOOLEAN,
    old_rule_value VARCHAR(255),
    new_rule_value VARCHAR(255),
    reason TEXT,
    changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    changed_by BIGINT REFERENCES "user"(id)
);

CREATE INDEX idx_event_eligibility_config_audit_event_changed
    ON event_eligibility_config_audit(event_id, changed_at DESC);
