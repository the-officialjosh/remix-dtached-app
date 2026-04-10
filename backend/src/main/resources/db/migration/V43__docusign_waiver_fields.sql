-- V43: Add DocuSign medical waiver tracking fields to players table.

ALTER TABLE players ADD COLUMN waiver_status VARCHAR(20) DEFAULT 'PENDING' NOT NULL;
ALTER TABLE players ADD COLUMN waiver_envelope_id VARCHAR(100);
ALTER TABLE players ADD COLUMN waiver_signed_at TIMESTAMP;
