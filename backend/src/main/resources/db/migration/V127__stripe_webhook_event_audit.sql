-- #943: Persist every Stripe webhook hit so failures stop being silent.
--
-- Every POST to /api/payments/webhook writes a row here, regardless of
-- success or signature failure. The admin can query this table to see
-- exactly what Stripe delivered, when, and why it succeeded or failed —
-- independent of Railway's rotating application logs.

CREATE TABLE stripe_webhook_event (
    id              BIGSERIAL PRIMARY KEY,
    received_at     TIMESTAMP NOT NULL DEFAULT NOW(),
    -- Stripe's evt_xxxx id, NULL when signature verification fails before
    -- we can deserialize the payload.
    stripe_event_id VARCHAR(255),
    event_type      VARCHAR(255),
    success         BOOLEAN NOT NULL,
    error_message   TEXT,
    -- First 1KB of the raw payload, for forensic diff against Stripe's
    -- dashboard delivery panel. Truncated to avoid blowing up disk.
    payload_excerpt TEXT,
    signature_present BOOLEAN NOT NULL,
    response_status INTEGER
);

-- Lookup by stripe_event_id is the common debugging query
-- ("did event evt_X actually arrive?"). Not unique because Stripe will
-- legitimately deliver retries with the same event id.
CREATE INDEX ix_stripe_webhook_event_stripe_event_id ON stripe_webhook_event(stripe_event_id);
CREATE INDEX ix_stripe_webhook_event_received_at ON stripe_webhook_event(received_at DESC);
CREATE INDEX ix_stripe_webhook_event_failures ON stripe_webhook_event(received_at DESC) WHERE success = FALSE;
