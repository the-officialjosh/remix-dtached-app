-- Hotfix for #943 / V127: StripeWebhookEvent extends BaseEntity, which Hibernate
-- maps to a `created_at` column. V127 only added `received_at`, so schema
-- validation fails on boot ("missing column [created_at] in table
-- [stripe_webhook_event]") and the app crashes.
--
-- Add the column with a sensible default so existing rows (if any) backfill.
ALTER TABLE stripe_webhook_event
    ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT NOW();
