-- Audit log for tracking all admin actions
CREATE TABLE audit_log (
    id BIGSERIAL PRIMARY KEY,
    entity_type VARCHAR(50) NOT NULL,
    entity_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL,
    performed_by BIGINT REFERENCES users(id),
    previous_data JSONB,
    description TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_audit_log_entity ON audit_log(entity_type, entity_id);
CREATE INDEX idx_audit_log_created ON audit_log(created_at DESC);

-- Soft-delete columns on critical tables
ALTER TABLE players ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
ALTER TABLE teams ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
ALTER TABLE tournament_events ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
