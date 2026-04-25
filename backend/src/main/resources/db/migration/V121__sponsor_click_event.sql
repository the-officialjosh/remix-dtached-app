-- J.7 (#857): per-click event log alongside the aggregated counter on
-- sponsor_placement.click_count. Lets us reconstruct click history (per-day
-- breakdowns, dedupe analysis) without changing the hot-path UPDATE that
-- still keeps an O(1) total on the placement row.
--
-- ip_hash / user_agent_hash are SHA-256 digests written by the application —
-- never raw PII. normalized_url is the sanitized https/http target the
-- redirect actually resolved to (stored verbatim alongside the row so
-- analytics don't have to re-derive it from the placement's later state).
CREATE TABLE sponsor_click_event (
    id BIGSERIAL PRIMARY KEY,
    sponsor_placement_id BIGINT NOT NULL REFERENCES sponsor_placement(id) ON DELETE CASCADE,
    event_id BIGINT NULL REFERENCES tournament_events(id) ON DELETE SET NULL,
    normalized_url VARCHAR(2048) NOT NULL,
    ip_hash VARCHAR(64) NULL,
    user_agent_hash VARCHAR(64) NULL,
    clicked_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_click_event_placement
    ON sponsor_click_event(sponsor_placement_id, clicked_at DESC);
