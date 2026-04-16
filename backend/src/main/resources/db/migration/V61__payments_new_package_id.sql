-- Issue #380: persist new_package_id on the Payment row for PACKAGE_UPGRADE
-- flows so the webhook settle path is not contingent on Stripe metadata
-- round-trip integrity.
ALTER TABLE payments ADD COLUMN IF NOT EXISTS new_package_id BIGINT;
