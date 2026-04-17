-- Extend soft-delete pattern (V27) to Game, Payment, and Notification so all
-- core domain entities share the same @SQLRestriction("deleted_at IS NULL")
-- contract (#237). Previously a Game could reference a soft-deleted Team and
-- Payment/Notification rows had no way to be "dismissed" without hard-delete.

ALTER TABLE games         ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
ALTER TABLE payments      ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
