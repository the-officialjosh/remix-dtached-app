-- V93: Polymorphic media_tag table (issue #793)
--
-- Tags a media row against any of EVENT / TEAM / PLAYER / GAME / DIVISION without
-- needing a separate join table per entity type. entity_type+entity_id are a
-- logical reference (no multi-column FK) so CHECK + index do the heavy lifting.

CREATE TABLE IF NOT EXISTS media_tags (
    id            BIGSERIAL PRIMARY KEY,
    media_id      BIGINT      NOT NULL REFERENCES media(id) ON DELETE CASCADE,
    entity_type   VARCHAR(32) NOT NULL,
    entity_id     BIGINT      NOT NULL,
    created_at    TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT media_tag_entity_type_chk
        CHECK (entity_type IN ('EVENT','TEAM','PLAYER','GAME','DIVISION')),
    CONSTRAINT media_tag_unique UNIQUE (media_id, entity_type, entity_id)
);

CREATE INDEX IF NOT EXISTS idx_media_tag_entity
    ON media_tags(entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_media_tag_media
    ON media_tags(media_id);
