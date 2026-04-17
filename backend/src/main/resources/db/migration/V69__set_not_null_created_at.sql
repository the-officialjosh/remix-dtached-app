-- V69: Reconcile pre-existing nullable created_at columns with BaseEntity's nullable=false.
-- V19/V27/V29/V32/V33/V36 defaulted these columns as TIMESTAMP DEFAULT NOW() without NOT NULL.
-- Post-#525 the ORM requires them to be NOT NULL.
--
-- All affected columns already carry DEFAULT NOW() so new ORM inserts are unaffected.
-- @CreationTimestamp in BaseEntity supplies the value on all ORM inserts; DEFAULT NOW()
-- only serves to backfill pre-existing rows and direct SQL inserts.
--
-- Note: no existing row should have a NULL value here in practice (the DEFAULT applies
-- at INSERT time), but we UPDATE first as a safety net before tightening the constraint.
--
-- Tables covered: notifications (V19), audit_log (V27), user_credentials (V29),
-- refresh_tokens (V32), login_sessions (V33), team_staff (V36).

-- login_sessions (V33)
UPDATE login_sessions SET created_at = NOW() WHERE created_at IS NULL;
ALTER TABLE login_sessions ALTER COLUMN created_at SET NOT NULL;

-- refresh_tokens (V32)
UPDATE refresh_tokens SET created_at = NOW() WHERE created_at IS NULL;
ALTER TABLE refresh_tokens ALTER COLUMN created_at SET NOT NULL;

-- notifications (V19)
UPDATE notifications SET created_at = NOW() WHERE created_at IS NULL;
ALTER TABLE notifications ALTER COLUMN created_at SET NOT NULL;

-- team_staff (V36)
UPDATE team_staff SET created_at = NOW() WHERE created_at IS NULL;
ALTER TABLE team_staff ALTER COLUMN created_at SET NOT NULL;

-- audit_log (V27)
UPDATE audit_log SET created_at = NOW() WHERE created_at IS NULL;
ALTER TABLE audit_log ALTER COLUMN created_at SET NOT NULL;

-- user_credentials (V29)
UPDATE user_credentials SET created_at = NOW() WHERE created_at IS NULL;
ALTER TABLE user_credentials ALTER COLUMN created_at SET NOT NULL;
