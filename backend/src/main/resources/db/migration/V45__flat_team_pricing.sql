-- V45: Flat team pricing overhaul.
-- Replaces per-slot pricing (entryFee * purchasedSlots) with flat team-level packages.

-- Add scope to event_packages to distinguish team vs player packages
ALTER TABLE event_packages ADD COLUMN scope VARCHAR(20) NOT NULL DEFAULT 'PLAYER';

-- Add selected package and payment status to team registrations
ALTER TABLE event_registrations ADD COLUMN package_id BIGINT REFERENCES event_packages(id);
ALTER TABLE event_registrations ADD COLUMN payment_status VARCHAR(30) NOT NULL DEFAULT 'UNPAID';

-- Backfill payment_status from existing slot data
UPDATE event_registrations SET payment_status = 'PAID'
  WHERE paid_slots > 0 AND paid_slots >= purchased_slots;
UPDATE event_registrations SET payment_status = 'PARTIAL'
  WHERE paid_slots > 0 AND paid_slots < purchased_slots;

-- Default player event registrations to team-managed going forward
ALTER TABLE player_event_registrations ALTER COLUMN payment_status SET DEFAULT 'TEAM_MANAGED';
