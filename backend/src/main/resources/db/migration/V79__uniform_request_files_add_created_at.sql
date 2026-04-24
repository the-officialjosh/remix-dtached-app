-- V79: Fix V78 omission — UniformRequestFile extends BaseEntity which declares
-- created_at, but the V78 table definition only had uploaded_at. Hibernate
-- schema validation rejects at startup, crashing the app on Railway.

ALTER TABLE uniform_request_files
    ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
