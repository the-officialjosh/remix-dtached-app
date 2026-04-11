-- V46: Add player/coach reminder feature flag (off by default).
-- Admin enables this in Settings to start sending reminder emails.

INSERT INTO platform_settings (setting_key, setting_value, updated_at)
VALUES ('feature.playerReminders', 'false', NOW())
ON CONFLICT (setting_key) DO NOTHING;
