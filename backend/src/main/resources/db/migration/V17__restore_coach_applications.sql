-- V17: Restore coach_applications for the active coach approval flow
-- V14 dropped this table, but the entity/controller/service still depend on it.

CREATE TABLE IF NOT EXISTS coach_applications (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT REFERENCES users(id),
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    phone VARCHAR(50),
    team_name VARCHAR(255),
    league_or_org VARCHAR(255),
    city VARCHAR(255),
    social_or_website VARCHAR(500),
    notes TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'APPLIED',
    admin_notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_coach_applications_user_id
    ON coach_applications(user_id);

CREATE INDEX IF NOT EXISTS idx_coach_applications_status_created_at
    ON coach_applications(status, created_at DESC);
