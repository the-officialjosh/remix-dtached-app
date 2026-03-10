-- Unified audit trail for all roster movements (joins, releases, transfers)
CREATE TABLE IF NOT EXISTS roster_movements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    player_id BIGINT NOT NULL,
    player_name VARCHAR(255),
    team_id BIGINT NOT NULL,
    team_name VARCHAR(255),
    movement_type VARCHAR(50) NOT NULL,       -- JOIN, RELEASE, TRANSFER_IN, TRANSFER_OUT
    source VARCHAR(50),                        -- INVITE_CODE, COACH_REQUEST, PLAYER_REQUEST, MATCH_APPROVAL, ADMIN_OVERRIDE, COACH_RELEASE
    performed_by_user_id BIGINT,
    performed_by_name VARCHAR(255),
    previous_team_id BIGINT,
    previous_team_name VARCHAR(255),
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_roster_movements_player (player_id),
    INDEX idx_roster_movements_team (team_id),
    INDEX idx_roster_movements_type (movement_type)
);
