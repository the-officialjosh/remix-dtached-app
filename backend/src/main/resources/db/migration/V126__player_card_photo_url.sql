-- V126: Re-introduce a dedicated player-card photo (issue #933).
--
-- The W3b contract (#688 / #694, V76+V77) collapsed the duplicate photo
-- columns onto a single canonical `players.photo_url`. Product feedback
-- after that landing: the 3D player card needs its own photo slot,
-- because the profile avatar is a 1:1 headshot while the card art is an
-- action shot (taller aspect, e.g. 2.5:3.5). Squeezing both into one
-- column either ruined the headshot or the card art.
--
-- This migration re-introduces a dedicated slot under a NEW name
-- (`card_photo_url`) — never reuse the dropped `player_photo_url`
-- identifier, which has its own Flyway history and would confuse rollback
-- to a pre-V77 build.
--
-- Pure additive change. Existing `photo_url` semantics unchanged. The
-- frontend falls back to `photo_url` when `card_photo_url` is null, so
-- users who never set a card photo still see a card.

ALTER TABLE players ADD COLUMN card_photo_url TEXT NULL;
