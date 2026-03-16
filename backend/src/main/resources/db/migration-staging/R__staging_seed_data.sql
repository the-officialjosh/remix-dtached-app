-- ============================================================
-- R (repeatable, staging-only): Seed demo data for staging environment
-- Repeatable migration — runs after all versioned migrations.
-- Re-runs only when this file's checksum changes.
-- This migration only runs when the staging Flyway location is active.
--
-- All seeded user passwords: password123
-- BCrypt hash: $2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i
-- ============================================================

-- ── 1. Users ────────────────────────────────────────────────

INSERT INTO users (email, password_hash, first_name, last_name, role, email_confirmed, account_type)
VALUES
    -- Admin
    ('admin@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Admin', 'Dtached', 'ADMIN', TRUE, NULL),

    -- Staff
    ('staff@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Staff', 'Dtached', 'STAFF', TRUE, NULL),

    -- Coaches
    ('coach@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Coach', 'Dtached', 'COACH', TRUE, 'COACH'),

    ('coach.carter@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Marcus', 'Carter', 'COACH', TRUE, 'COACH'),

    ('coach.williams@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Dwayne', 'Williams', 'COACH', TRUE, 'COACH'),

    ('coach.dubois@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Jean', 'Dubois', 'COACH', TRUE, 'COACH'),

    -- Players
    ('player.james@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Jaylen', 'James', 'PLAYER', TRUE, 'PLAYER'),

    ('player.singh@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Arjun', 'Singh', 'PLAYER', TRUE, 'PLAYER'),

    ('player.chen@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'David', 'Chen', 'PLAYER', TRUE, 'PLAYER'),

    ('player.brown@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Marcus', 'Brown', 'PLAYER', TRUE, 'PLAYER'),

    ('player.roy@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Etienne', 'Roy', 'PLAYER', TRUE, 'PLAYER'),

    ('player.wilson@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Tyler', 'Wilson', 'PLAYER', TRUE, 'PLAYER'),

    ('player.tremblay@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Luc', 'Tremblay', 'PLAYER', TRUE, 'PLAYER'),

    ('player.jackson@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'Darius', 'Jackson', 'PLAYER', TRUE, 'PLAYER'),

    -- New user with NO account type (tests AccountTypeSelection screen)
    ('new.user@dtached.com',
     '$2b$10$nSczrFp3iNlgL509De/USuNwf9lhlb/f.s1X.juKfZhkBJEYvkd.i',
     'New', 'User', 'PLAYER', TRUE, NULL)

ON CONFLICT (email) DO NOTHING;


-- ── 2. Teams ────────────────────────────────────────────────

INSERT INTO teams (name, type, division, status, invite_code, team_tag, city, province_state, bio,
                   gp, wins, losses, ties, pts, pf, pa, pd)
VALUES
    ('Dtached', '7v7', 'Elite', 'APPROVED', 'DTCH2026', 'DTCH0001',
     'Montréal', 'QC', 'The official Dtached football program.',
     0, 0, 0, 0, 0, 0, 0, 0),

    ('Montreal Blitz', '7v7', 'Elite', 'APPROVED', 'BLITZ-2026', 'BLTZ0001',
     'Montreal', 'QC', 'Elite Montreal 7v7 program.',
     4, 3, 1, 0, 6, 120, 84, 36),

    ('Ottawa Rush', '7v7', 'Elite', 'APPROVED', 'RUSH-2026', 'RUSH0001',
     'Ottawa', 'ON', 'Ottawa''s premier 7v7 team.',
     4, 2, 2, 0, 4, 96, 100, -4),

    ('Toronto Titans', '7v7', 'Elite', 'APPROVED', 'TITAN-2026', 'TITN0001',
     'Toronto', 'ON', 'Toronto''s rising 7v7 squad.',
     0, 0, 0, 0, 0, 0, 0, 0),

    ('Laval Phoenix', '7v7', 'Elite', 'PENDING', 'PHNX-2026', 'PHNX0001',
     'Laval', 'QC', 'Pending approval.',
     0, 0, 0, 0, 0, 0, 0, 0)

ON CONFLICT (invite_code) DO NOTHING;


-- ── 3. Team Staff ───────────────────────────────────────────

-- Base coach → Dtached
INSERT INTO team_staff (user_id, team_id, role)
SELECT u.id, t.id, 'HEAD_COACH'
FROM users u, teams t
WHERE u.email = 'coach@dtached.com' AND t.name = 'Dtached'
AND NOT EXISTS (
    SELECT 1 FROM team_staff ts WHERE ts.user_id = u.id AND ts.team_id = t.id
);

-- Carter → Blitz (HEAD_COACH)
INSERT INTO team_staff (user_id, team_id, role)
SELECT u.id, t.id, 'HEAD_COACH'
FROM users u, teams t
WHERE u.email = 'coach.carter@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM team_staff ts WHERE ts.user_id = u.id AND ts.team_id = t.id
);

-- Carter → Rush (ASSISTANT_COACH)
INSERT INTO team_staff (user_id, team_id, role)
SELECT u.id, t.id, 'ASSISTANT_COACH'
FROM users u, teams t
WHERE u.email = 'coach.carter@dtached.com' AND t.name = 'Ottawa Rush'
AND NOT EXISTS (
    SELECT 1 FROM team_staff ts WHERE ts.user_id = u.id AND ts.team_id = t.id
);

-- Williams → Rush (HEAD_COACH)
INSERT INTO team_staff (user_id, team_id, role)
SELECT u.id, t.id, 'HEAD_COACH'
FROM users u, teams t
WHERE u.email = 'coach.williams@dtached.com' AND t.name = 'Ottawa Rush'
AND NOT EXISTS (
    SELECT 1 FROM team_staff ts WHERE ts.user_id = u.id AND ts.team_id = t.id
);

-- Dubois → Blitz (ASSISTANT_COACH)
INSERT INTO team_staff (user_id, team_id, role)
SELECT u.id, t.id, 'ASSISTANT_COACH'
FROM users u, teams t
WHERE u.email = 'coach.dubois@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM team_staff ts WHERE ts.user_id = u.id AND ts.team_id = t.id
);


-- ── 4. Players ──────────────────────────────────────────────

-- Jaylen James → Blitz (QB #7)
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'Jaylen', 'James', 'QB', 7, '2008-03-15', 'M',
       'ON_TEAM', 'ACTIVE', 'Montreal', 'QC'
FROM users u, teams t
WHERE u.email = 'player.james@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);

-- Arjun Singh → Blitz (WR #11)
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'Arjun', 'Singh', 'WR', 11, '2009-07-02', 'M',
       'ON_TEAM', 'ACTIVE', 'Montreal', 'QC'
FROM users u, teams t
WHERE u.email = 'player.singh@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);

-- David Chen → Blitz (DB #22)
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'David', 'Chen', 'DB', 22, '2008-11-20', 'M',
       'ON_TEAM', 'ACTIVE', 'Laval', 'QC'
FROM users u, teams t
WHERE u.email = 'player.chen@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);

-- Marcus Brown → Blitz (RB #3)
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'Marcus', 'Brown', 'RB', 3, '2010-01-05', 'M',
       'ON_TEAM', 'ACTIVE', 'Longueuil', 'QC'
FROM users u, teams t
WHERE u.email = 'player.brown@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);

-- Etienne Roy → Rush (WR #88)
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'Etienne', 'Roy', 'WR', 88, '2009-06-17', 'M',
       'ON_TEAM', 'ACTIVE', 'Ottawa', 'ON'
FROM users u, teams t
WHERE u.email = 'player.roy@dtached.com' AND t.name = 'Ottawa Rush'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);

-- Tyler Wilson → Rush (QB #1)
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'Tyler', 'Wilson', 'QB', 1, '2008-09-30', 'M',
       'ON_TEAM', 'ACTIVE', 'Ottawa', 'ON'
FROM users u, teams t
WHERE u.email = 'player.wilson@dtached.com' AND t.name = 'Ottawa Rush'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);

-- Luc Tremblay → Blitz (LB #55) — multi-team player
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'Luc', 'Tremblay', 'LB', 55, '2009-04-12', 'M',
       'ON_TEAM', 'ACTIVE', 'Montreal', 'QC'
FROM users u, teams t
WHERE u.email = 'player.tremblay@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);

-- Luc Tremblay → Rush (LB #56) — multi-team player
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'Luc', 'Tremblay', 'LB', 56, '2009-04-12', 'M',
       'ON_TEAM', 'ACTIVE', 'Montreal', 'QC'
FROM users u, teams t
WHERE u.email = 'player.tremblay@dtached.com' AND t.name = 'Ottawa Rush'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);

-- Darius Jackson → Blitz (CB, pending approval)
INSERT INTO players (user_id, team_id, first_name, last_name, position, number, dob, gender,
                     status, membership_status, city, province_state)
SELECT u.id, t.id, 'Darius', 'Jackson', 'CB', NULL, '2010-08-22', 'M',
       'PENDING_JOIN', 'PENDING_APPROVAL', 'Brossard', 'QC'
FROM users u, teams t
WHERE u.email = 'player.jackson@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM players p WHERE p.user_id = u.id AND p.team_id = t.id
);


-- ── 5. Player Cards ────────────────────────────────────────

INSERT INTO player_cards (player_id, card_number, status, payment_status)
SELECT p.id, card_num, 'ACTIVE', pay_status
FROM (
    VALUES
        ('player.james@dtached.com',   'Montreal Blitz', 'PC-001000', 'PAID'),
        ('player.singh@dtached.com',   'Montreal Blitz', 'PC-001001', 'PAID'),
        ('player.chen@dtached.com',    'Montreal Blitz', 'PC-001002', 'PAID'),
        ('player.brown@dtached.com',   'Montreal Blitz', 'PC-001003', 'PENDING'),
        ('player.roy@dtached.com',     'Ottawa Rush',    'PC-001004', 'PAID'),
        ('player.wilson@dtached.com',  'Ottawa Rush',    'PC-001005', 'PAID'),
        ('player.tremblay@dtached.com','Montreal Blitz', 'PC-001006', 'PAID'),
        ('player.tremblay@dtached.com','Ottawa Rush',    'PC-001007', 'PENDING')
) AS v(email, team_name, card_num, pay_status)
JOIN players p ON p.user_id = (SELECT id FROM users WHERE users.email = v.email)
    AND p.team_id = (SELECT id FROM teams WHERE teams.name = v.team_name)
WHERE NOT EXISTS (
    SELECT 1 FROM player_cards pc WHERE pc.player_id = p.id
);


-- ── 6. Divisions ───────────────────────────────────────────
-- Divisions for Blitz, Rush, and Titans (4 each: 14U, 16U, 18U, Elite)
-- V36 already seeds default divisions for APPROVED teams, and V37 adds invite codes.
-- We only insert here if they're missing (e.g., if teams were created in this migration).

INSERT INTO divisions (team_id, name, name_fr, status)
SELECT t.id, div_name, div_name_fr, 'ACTIVE'
FROM (
    VALUES
        ('Montreal Blitz', '14U',   '14U'),
        ('Montreal Blitz', '16U',   '16U'),
        ('Montreal Blitz', '18U',   '18U'),
        ('Montreal Blitz', 'Elite', 'Élite'),
        ('Ottawa Rush',    '14U',   '14U'),
        ('Ottawa Rush',    '16U',   '16U'),
        ('Ottawa Rush',    '18U',   '18U'),
        ('Ottawa Rush',    'Elite', 'Élite'),
        ('Toronto Titans', '14U',   '14U'),
        ('Toronto Titans', '16U',   '16U'),
        ('Toronto Titans', '18U',   '18U'),
        ('Toronto Titans', 'Elite', 'Élite')
) AS v(team_name, div_name, div_name_fr)
JOIN teams t ON t.name = v.team_name
WHERE NOT EXISTS (
    SELECT 1 FROM divisions d WHERE d.team_id = t.id AND d.name = v.div_name
);

-- Backfill invite codes for any divisions that don't have them yet
UPDATE divisions d
SET player_invite_code = UPPER(
    COALESCE(
        (SELECT SUBSTRING(t.team_tag, 1, 4) FROM teams t WHERE t.id = d.team_id),
        'TEAM'
    ) || '-' || REPLACE(d.name, ' ', '') || '-P-' || SUBSTRING(md5(random()::text), 1, 4)
)
WHERE d.player_invite_code IS NULL;

UPDATE divisions d
SET coach_invite_code = UPPER(
    COALESCE(
        (SELECT SUBSTRING(t.team_tag, 1, 4) FROM teams t WHERE t.id = d.team_id),
        'TEAM'
    ) || '-' || REPLACE(d.name, ' ', '') || '-C-' || SUBSTRING(md5(random()::text), 1, 4)
)
WHERE d.coach_invite_code IS NULL;


-- ── 7. Coach Division Scope ────────────────────────────────

-- Carter → ALL divisions of Blitz
INSERT INTO coach_division_scope (team_staff_id, division_id)
SELECT ts.id, d.id
FROM team_staff ts
JOIN users u ON u.id = ts.user_id
JOIN teams t ON t.id = ts.team_id
JOIN divisions d ON d.team_id = t.id
WHERE u.email = 'coach.carter@dtached.com' AND t.name = 'Montreal Blitz'
AND NOT EXISTS (
    SELECT 1 FROM coach_division_scope cds WHERE cds.team_staff_id = ts.id AND cds.division_id = d.id
);

-- Carter → ALL divisions of Rush
INSERT INTO coach_division_scope (team_staff_id, division_id)
SELECT ts.id, d.id
FROM team_staff ts
JOIN users u ON u.id = ts.user_id
JOIN teams t ON t.id = ts.team_id
JOIN divisions d ON d.team_id = t.id
WHERE u.email = 'coach.carter@dtached.com' AND t.name = 'Ottawa Rush'
AND NOT EXISTS (
    SELECT 1 FROM coach_division_scope cds WHERE cds.team_staff_id = ts.id AND cds.division_id = d.id
);

-- Williams → ALL divisions of Rush
INSERT INTO coach_division_scope (team_staff_id, division_id)
SELECT ts.id, d.id
FROM team_staff ts
JOIN users u ON u.id = ts.user_id
JOIN teams t ON t.id = ts.team_id
JOIN divisions d ON d.team_id = t.id
WHERE u.email = 'coach.williams@dtached.com' AND t.name = 'Ottawa Rush'
AND NOT EXISTS (
    SELECT 1 FROM coach_division_scope cds WHERE cds.team_staff_id = ts.id AND cds.division_id = d.id
);

-- Dubois → ONLY 14U + 16U of Blitz (division-scoped assistant)
INSERT INTO coach_division_scope (team_staff_id, division_id)
SELECT ts.id, d.id
FROM team_staff ts
JOIN users u ON u.id = ts.user_id
JOIN teams t ON t.id = ts.team_id
JOIN divisions d ON d.team_id = t.id
WHERE u.email = 'coach.dubois@dtached.com' AND t.name = 'Montreal Blitz'
AND d.name IN ('14U', '16U')
AND NOT EXISTS (
    SELECT 1 FROM coach_division_scope cds WHERE cds.team_staff_id = ts.id AND cds.division_id = d.id
);


-- ── 8. Player Division Assignments ─────────────────────────

INSERT INTO player_division_assignments (player_id, division_id, status, approved_by_user_id)
SELECT p.id, d.id, 'ACTIVE', approver.id
FROM (
    VALUES
        ('player.james@dtached.com',    'Montreal Blitz', '16U',   'coach.carter@dtached.com'),
        ('player.singh@dtached.com',    'Montreal Blitz', '16U',   'coach.carter@dtached.com'),
        ('player.brown@dtached.com',    'Montreal Blitz', '16U',   'coach.carter@dtached.com'),
        ('player.chen@dtached.com',     'Montreal Blitz', '18U',   'coach.carter@dtached.com'),
        ('player.tremblay@dtached.com', 'Montreal Blitz', 'Elite', 'coach.carter@dtached.com'),
        ('player.roy@dtached.com',      'Ottawa Rush',    '16U',   'coach.williams@dtached.com'),
        ('player.wilson@dtached.com',   'Ottawa Rush',    '16U',   'coach.williams@dtached.com'),
        ('player.tremblay@dtached.com', 'Ottawa Rush',    'Elite', 'coach.williams@dtached.com')
) AS v(player_email, team_name, div_name, approver_email)
JOIN users pu ON pu.email = v.player_email
JOIN teams t ON t.name = v.team_name
JOIN players p ON p.user_id = pu.id AND p.team_id = t.id
JOIN divisions d ON d.team_id = t.id AND d.name = v.div_name
JOIN users approver ON approver.email = v.approver_email
WHERE NOT EXISTS (
    SELECT 1 FROM player_division_assignments pda WHERE pda.player_id = p.id AND pda.division_id = d.id
);


-- ── 9. Direct Invite ───────────────────────────────────────

INSERT INTO team_invites (team_id, invite_code, email, target_account_type, allowed_division_ids,
                          status, max_uses, created_by_user_id)
SELECT t.id, 'DIR-BLITZ-001', 'new.user@dtached.com', 'PLAYER',
       CAST((SELECT d.id FROM divisions d WHERE d.team_id = t.id AND d.name = '16U') AS TEXT),
       'PENDING_ACCEPTANCE', 1, u.id
FROM teams t, users u
WHERE t.name = 'Montreal Blitz' AND u.email = 'coach.carter@dtached.com'
AND NOT EXISTS (
    SELECT 1 FROM team_invites ti WHERE ti.invite_code = 'DIR-BLITZ-001'
);


-- ── Summary ────────────────────────────────────────────────
-- Seeded: 15 users, 5 teams, 5 staff, 9 players, 8 cards, 12 divisions,
--         coach scopes, div assignments, 1 direct invite
--
-- Test accounts (password: password123):
--   admin@dtached.com          — ADMIN
--   staff@dtached.com          — STAFF
--   coach@dtached.com          — COACH (Dtached HC)
--   coach.carter@dtached.com   — COACH (Blitz HC + Rush Asst)
--   coach.williams@dtached.com — COACH (Rush HC)
--   coach.dubois@dtached.com   — COACH (Blitz Asst, 14U/16U only)
--   player.james@dtached.com   — PLAYER (Blitz QB, 16U)
--   player.tremblay@dtached.com — PLAYER (multi-team: Blitz + Rush)
--   new.user@dtached.com       — No accountType (has pending direct invite)
