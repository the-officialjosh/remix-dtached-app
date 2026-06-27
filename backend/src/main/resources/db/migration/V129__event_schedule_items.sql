-- V129: Event agenda items — non-match schedule entries (Registration, Media Day,
-- 1on1 competitions, etc.) shown on the public Schedule page alongside games.
-- Kept separate from `games` so the team-vs-team invariant on a Game is untouched.

CREATE TABLE event_schedule_items (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id BIGINT NOT NULL REFERENCES tournament_events(id) ON DELETE CASCADE,
    start_time TIMESTAMP NOT NULL,
    label VARCHAR(200) NOT NULL,
    label_fr VARCHAR(200),
    location VARCHAR(200),
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_event_schedule_items_event_id ON event_schedule_items(event_id);
