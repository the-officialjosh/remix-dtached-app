-- Platform settings key/value store for admin feature toggles etc.
CREATE TABLE IF NOT EXISTS platform_settings (
    setting_key   VARCHAR(100) PRIMARY KEY,
    setting_value VARCHAR(500) NOT NULL,
    updated_at    TIMESTAMP NOT NULL DEFAULT now()
);

-- Seed default feature toggles
INSERT INTO platform_settings (setting_key, setting_value) VALUES
    ('feature.leaderboard', 'true'),
    ('feature.standings', 'true'),
    ('feature.schedule', 'true'),
    ('feature.mediaGallery', 'false'),
    ('feature.livestream', 'false'),
    ('feature.events', 'true')
ON CONFLICT (setting_key) DO NOTHING;
