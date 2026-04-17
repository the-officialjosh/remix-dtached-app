-- V70: Refund audit columns on payments (issue #200)
--
-- Part of the anemic-entity cleanup tracked by #200. The new
-- Payment.refund(reason) behavior method records *when* and *why* a
-- payment was refunded, alongside the existing status flip. Prior to
-- this, the refund path in PaymentService / PaymentFulfillmentService
-- only mutated `status`, losing the causal metadata that auditing and
-- admin UX needed to reconstruct after the fact.
--
-- Columns are nullable — a PENDING or COMPLETED payment has no refund,
-- and PARTIALLY_REFUNDED rows set only `refunded_at` (no full reason).
--
-- `paid_at` is intentionally NOT added: the existing `completed_at`
-- column (V8) already records the settlement instant and is what
-- Payment.markPaid() stamps. See javadoc on Payment.completedAt.
ALTER TABLE payments ADD COLUMN IF NOT EXISTS refunded_at   TIMESTAMP;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS refund_reason VARCHAR(255);
