-- Placeholder migration for TOTP secret encryption.
-- Existing plaintext TOTP secrets will be transparently encrypted on next use
-- because EncryptionService.decrypt() handles unencrypted values (no "ENC:" prefix).
-- New TOTP secrets will be stored encrypted going forward.
-- No schema changes needed — the column type (VARCHAR) remains the same.
SELECT 1;
