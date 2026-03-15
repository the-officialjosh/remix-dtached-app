-- ============================================================
-- V36: Multi-Team Architecture
-- Adds account_type, divisions table, player cards,
-- player division assignments, coach division scope,
-- enhanced invites, and invite redemptions
-- ============================================================

-- ── 1. Account Type on Users ─────────────────────────────────
ALTER TABLE users ADD COLUMN IF NOT EXISTS account_type VARCHAR(10);

-- Backfill from existing role
UPDATE users SET account_type = 'COACH'
WHERE role IN ('COACH', 'TEAM_MANAGER') AND account_type IS NULL;

UPDATE users SET account_type = 'PLAYER'
WHERE role = 'PLAYER' AND account_type IS NULL;

-- ADMIN and STAFF keep NULL account_type (platform roles, not persona types)

-- ── 2. Divisions Table (replaces enum) ───────────────────────
CREATE TABLE IF NOT EXISTS divisions (
    id          BIGSERIAL PRIMARY KEY,
    team_id     BIGINT NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    name        VARCHAR(50) NOT NULL,
    name_fr     VARCHAR(50),
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_divisions_team ON divisions(team_id);

-- Seed default divisions for existing approved teams
INSERT INTO divisions (team_id, name, status)
SELECT t.id, '14U', 'ACTIVE'
FROM teams t WHERE t.status = 'APPROVED'
AND NOT EXISTS (SELECT 1 FROM divisions d WHERE d.team_id = t.id AND d.name = '14U');

INSERT INTO divisions (team_id, name, status)
SELECT t.id, '16U', 'ACTIVE'
FROM teams t WHERE t.status = 'APPROVED'
AND NOT EXISTS (SELECT 1 FROM divisions d WHERE d.team_id = t.id AND d.name = '16U');

INSERT INTO divisions (team_id, name, status)
SELECT t.id, '18U', 'ACTIVE'
FROM teams t WHERE t.status = 'APPROVED'
AND NOT EXISTS (SELECT 1 FROM divisions d WHERE d.team_id = t.id AND d.name = '18U');

INSERT INTO divisions (team_id, name, status)
SELECT t.id, 'Elite', 'ACTIVE'
FROM teams t WHERE t.status = 'APPROVED'
AND NOT EXISTS (SELECT 1 FROM divisions d WHERE d.team_id = t.id AND d.name = 'Elite');

-- ── 3. Player Cards ──────────────────────────────────────────
CREATE TABLE IF NOT EXISTS player_cards (
    id                  BIGSERIAL PRIMARY KEY,
    player_id           BIGINT NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    card_number         VARCHAR(30),
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    payment_status      VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at          TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_player_cards_player ON player_cards(player_id);

-- Backfill: create a card for every existing player record
INSERT INTO player_cards (player_id, card_number, status, payment_status)
SELECT p.id,
       CONCAT('PC-', LPAD(p.id::text, 6, '0')),
       'ACTIVE',
       'WAIVED'
FROM players p
WHERE p.deleted_at IS NULL
AND NOT EXISTS (SELECT 1 FROM player_cards pc WHERE pc.player_id = p.id);

-- ── 4. Player Division Assignments ──────────────────────────
CREATE TABLE IF NOT EXISTS player_division_assignments (
    id                      BIGSERIAL PRIMARY KEY,
    player_id               BIGINT NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    division_id             BIGINT NOT NULL REFERENCES divisions(id) ON DELETE CASCADE,
    status                  VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    approved_by_user_id     BIGINT REFERENCES users(id),
    created_at              TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE(player_id, division_id)
);

CREATE INDEX IF NOT EXISTS idx_pda_player ON player_division_assignments(player_id);
CREATE INDEX IF NOT EXISTS idx_pda_division ON player_division_assignments(division_id);

-- ── 5. Enhanced Team Staff ──────────────────────────────────
ALTER TABLE team_staff ADD COLUMN IF NOT EXISTS status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE team_staff ADD COLUMN IF NOT EXISTS approved_by_user_id BIGINT REFERENCES users(id);
ALTER TABLE team_staff ADD COLUMN IF NOT EXISTS created_at TIMESTAMP DEFAULT NOW();

-- ── 6. Coach Division Scope ─────────────────────────────────
CREATE TABLE IF NOT EXISTS coach_division_scope (
    id                      BIGSERIAL PRIMARY KEY,
    team_staff_id           BIGINT NOT NULL REFERENCES team_staff(id) ON DELETE CASCADE,
    division_id             BIGINT NOT NULL REFERENCES divisions(id) ON DELETE CASCADE,
    UNIQUE(team_staff_id, division_id)
);

CREATE INDEX IF NOT EXISTS idx_cds_staff ON coach_division_scope(team_staff_id);

-- Head coaches get all divisions by default
INSERT INTO coach_division_scope (team_staff_id, division_id)
SELECT ts.id, d.id
FROM team_staff ts
JOIN divisions d ON d.team_id = ts.team_id
WHERE ts.role = 'HEAD_COACH'
AND NOT EXISTS (
    SELECT 1 FROM coach_division_scope cds
    WHERE cds.team_staff_id = ts.id AND cds.division_id = d.id
);

-- ── 7. Enhanced Team Invites ────────────────────────────────
ALTER TABLE team_invites ADD COLUMN IF NOT EXISTS target_account_type VARCHAR(10);
ALTER TABLE team_invites ADD COLUMN IF NOT EXISTS target_role VARCHAR(30);
ALTER TABLE team_invites ADD COLUMN IF NOT EXISTS allowed_division_ids TEXT;
ALTER TABLE team_invites ADD COLUMN IF NOT EXISTS created_by_user_id BIGINT REFERENCES users(id);
ALTER TABLE team_invites ADD COLUMN IF NOT EXISTS max_uses INTEGER DEFAULT 1;
ALTER TABLE team_invites ADD COLUMN IF NOT EXISTS use_count INTEGER NOT NULL DEFAULT 0;

-- Backfill existing invites as player-targeted
UPDATE team_invites SET target_account_type = 'PLAYER' WHERE target_account_type IS NULL;

-- ── 8. Invite Redemptions ───────────────────────────────────
CREATE TABLE IF NOT EXISTS invite_redemptions (
    id                  BIGSERIAL PRIMARY KEY,
    invite_code_id      BIGINT NOT NULL REFERENCES team_invites(id) ON DELETE CASCADE,
    redeemed_by_user_id BIGINT NOT NULL REFERENCES users(id),
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reviewed_by_user_id BIGINT REFERENCES users(id),
    redeemed_at         TIMESTAMP NOT NULL DEFAULT NOW(),
    reviewed_at         TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ir_invite ON invite_redemptions(invite_code_id);
CREATE INDEX IF NOT EXISTS idx_ir_user ON invite_redemptions(redeemed_by_user_id);

-- ── 9. Player Membership Status ─────────────────────────────
-- Add membership_status to players (separate from player_status which tracks league availability)
ALTER TABLE players ADD COLUMN IF NOT EXISTS membership_status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE';

-- Backfill from existing status
UPDATE players SET membership_status = 'ACTIVE' WHERE status = 'ON_TEAM' AND membership_status = 'ACTIVE';
UPDATE players SET membership_status = 'PENDING_APPROVAL' WHERE status = 'PENDING_JOIN';
UPDATE players SET membership_status = 'REMOVED' WHERE status = 'RELEASED';

-- ── 10. Payment player_card_id FK ───────────────────────────
ALTER TABLE payments ADD COLUMN IF NOT EXISTS player_card_id BIGINT REFERENCES player_cards(id);
