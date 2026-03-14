-- Google OAuth2 Social Login support
ALTER TABLE users
    ADD COLUMN auth_provider VARCHAR(20) NOT NULL DEFAULT 'LOCAL',
    ADD COLUMN provider_id VARCHAR(255);

-- Social users don't have passwords
ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;

-- Prevent duplicate social accounts
CREATE UNIQUE INDEX idx_users_provider ON users (auth_provider, provider_id)
    WHERE provider_id IS NOT NULL;
