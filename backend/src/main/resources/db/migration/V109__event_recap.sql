-- V100: Event recap (issues #807 / G.12)
--
-- One recap per tournament event — markdown body with draft/published
-- lifecycle. Body generated after the event finishes, then edited by an
-- admin before publication.

CREATE TABLE IF NOT EXISTS event_recap (
    id              BIGSERIAL PRIMARY KEY,
    event_id        BIGINT NOT NULL REFERENCES tournament_events(id) ON DELETE CASCADE,
    title           VARCHAR(200) NOT NULL,
    body_markdown   TEXT NOT NULL,
    status          VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    published_at    TIMESTAMP NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMP,
    CONSTRAINT event_recap_status_chk CHECK (status IN ('DRAFT','PUBLISHED')),
    CONSTRAINT event_recap_event_unique UNIQUE (event_id)
);

CREATE INDEX IF NOT EXISTS idx_event_recap_status
    ON event_recap(status) WHERE deleted_at IS NULL;
