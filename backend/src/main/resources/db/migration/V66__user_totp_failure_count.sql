-- Per-user TOTP failure counter (#357).
--
-- IP-based rate limiting alone (RateLimitFilter 3 req/min × 5-min pending-auth
-- TTL = 15 attempts per IP) stops single-IP brute force of a 6-digit TOTP
-- code, but a distributed attacker with many IPs can still sneak through the
-- 5-minute window. The per-user counter survives across IPs so 5 bad codes —
-- no matter where they come from — force full re-login (username + password
-- + TOTP from scratch).
--
-- Reset on successful TOTP verification. The counter is NOT reset by password
-- success alone; only the full completion of the step-up flow clears it.

ALTER TABLE users ADD COLUMN totp_failure_count INTEGER NOT NULL DEFAULT 0;
