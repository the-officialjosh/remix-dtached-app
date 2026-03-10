-- Add paid_slots to event_registrations to track how many slots have been paid for
ALTER TABLE event_registrations ADD COLUMN paid_slots INTEGER DEFAULT 0;

-- Link payments to specific event registrations
ALTER TABLE payments ADD COLUMN event_registration_id BIGINT;
ALTER TABLE payments ADD CONSTRAINT fk_payments_event_registration
    FOREIGN KEY (event_registration_id) REFERENCES event_registrations(id);
