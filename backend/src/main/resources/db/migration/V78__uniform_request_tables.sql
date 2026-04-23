-- V78: Uniform request intake — issue #101

-- Team branding columns (coach can override per-request without mutating these)
ALTER TABLE teams ADD COLUMN IF NOT EXISTS primary_color VARCHAR(32);
ALTER TABLE teams ADD COLUMN IF NOT EXISTS secondary_color VARCHAR(32);

CREATE TABLE IF NOT EXISTS uniform_templates (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(40)  NOT NULL UNIQUE,
    display_name    VARCHAR(120) NOT NULL,
    preview_url     TEXT,
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Seed 8 empty Dtached templates (preview URLs will be filled in post-deploy).
INSERT INTO uniform_templates (code, display_name, display_order, active) VALUES
    ('STANDARD_A', 'Standard A', 1, FALSE),
    ('STANDARD_B', 'Standard B', 2, FALSE),
    ('STANDARD_C', 'Standard C', 3, FALSE),
    ('STANDARD_D', 'Standard D', 4, FALSE),
    ('STANDARD_E', 'Standard E', 5, FALSE),
    ('STANDARD_F', 'Standard F', 6, FALSE),
    ('STANDARD_G', 'Standard G', 7, FALSE),
    ('STANDARD_H', 'Standard H', 8, FALSE)
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS uniform_requests (
    id                    BIGSERIAL PRIMARY KEY,
    team_id               BIGINT    NOT NULL REFERENCES teams(id),
    submitted_by_user_id  BIGINT             REFERENCES users(id),
    status                VARCHAR(30) NOT NULL DEFAULT 'DRAFT',

    needed_by_date        DATE,
    first_event_date      DATE,

    shipping_street       VARCHAR(200),
    shipping_apt          VARCHAR(80),
    shipping_city         VARCHAR(120),
    shipping_province     VARCHAR(60),
    shipping_postal       VARCHAR(20),

    design_path           VARCHAR(20),
    uniform_template_id   BIGINT    REFERENCES uniform_templates(id),

    primary_color         VARCHAR(32),
    secondary_color       VARCHAR(32),
    logo_override_url     TEXT,

    font_choice           VARCHAR(40),
    names_on_back         BOOLEAN   NOT NULL DEFAULT FALSE,
    design_notes          TEXT,

    -- quote + payment columns present now, populated in Plan 3
    quote_amount_cents    INTEGER,
    quote_currency        VARCHAR(3) NOT NULL DEFAULT 'CAD',
    quote_notes           TEXT,
    quoted_at             TIMESTAMP,
    quoted_by_user_id     BIGINT    REFERENCES users(id),
    payment_id            BIGINT    REFERENCES payments(id),

    created_at            TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP NOT NULL DEFAULT NOW(),
    submitted_at          TIMESTAMP,
    deleted_at            TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_uniform_requests_team_status
    ON uniform_requests(team_id, status) WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_uniform_requests_status
    ON uniform_requests(status) WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS uniform_request_files (
    id                  BIGSERIAL PRIMARY KEY,
    uniform_request_id  BIGINT NOT NULL REFERENCES uniform_requests(id) ON DELETE CASCADE,
    kind                VARCHAR(30)  NOT NULL,
    storage_key         VARCHAR(500) NOT NULL,
    original_filename   VARCHAR(255) NOT NULL,
    size_bytes          BIGINT       NOT NULL,
    mime_type           VARCHAR(120) NOT NULL,
    uploaded_at         TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_uniform_request_files_request
    ON uniform_request_files(uniform_request_id);

CREATE TABLE IF NOT EXISTS uniform_request_roster_items (
    id                  BIGSERIAL PRIMARY KEY,
    uniform_request_id  BIGINT NOT NULL REFERENCES uniform_requests(id) ON DELETE CASCADE,
    player_id           BIGINT REFERENCES players(id),
    player_name         VARCHAR(160) NOT NULL,
    jersey_number       INTEGER,
    jersey_size         VARCHAR(10),
    shorts_size         VARCHAR(10),
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_uniform_roster_request
    ON uniform_request_roster_items(uniform_request_id);

CREATE TABLE IF NOT EXISTS uniform_request_status_events (
    id                  BIGSERIAL PRIMARY KEY,
    uniform_request_id  BIGINT NOT NULL REFERENCES uniform_requests(id) ON DELETE CASCADE,
    from_status         VARCHAR(30),
    to_status           VARCHAR(30)  NOT NULL,
    changed_by_user_id  BIGINT REFERENCES users(id),
    note                TEXT,
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_uniform_status_events_request
    ON uniform_request_status_events(uniform_request_id);
