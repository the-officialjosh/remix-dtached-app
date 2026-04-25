-- V97: Add visibility and published_at to media table (issue #794)
ALTER TABLE media
    ADD COLUMN visibility VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (visibility IN ('DRAFT', 'PUBLIC', 'UNLISTED')),
    ADD COLUMN published_at TIMESTAMP NULL;
