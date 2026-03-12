-- V24: Remove seeded demo data that leaked to production.
-- Keeps real user data intact. Only targets known seeded records.
-- Complete FK dependency order — deepest children first.

-- Seeded team names
-- Titans, Warriors, Valkyries, Sirens

-- Seeded user emails
-- coach.carter@dtached.com, coach.prime@dtached.com, coach.sarah@dtached.com,
-- coach.kelly@dtached.com, player@dtached.com, manager@dtached.com

-- ═══ FK children of players ═══

-- team_requests → players, teams
DELETE FROM team_requests WHERE player_id IN (
    SELECT id FROM players WHERE team_id IN (
        SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens')));

-- player_interests → players, teams
DELETE FROM player_interests WHERE player_id IN (
    SELECT id FROM players WHERE team_id IN (
        SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens')));
DELETE FROM player_interests WHERE team_id IN (
    SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- event_registration_players → players
DELETE FROM event_registration_players WHERE player_id IN (
    SELECT id FROM players WHERE team_id IN (
        SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens')));

-- ═══ FK children of teams ═══

-- event_registration_players → event_registrations → teams
DELETE FROM event_registration_players WHERE event_registration_id IN (
    SELECT id FROM event_registrations WHERE team_id IN (
        SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens')));

-- event_registrations → teams
DELETE FROM event_registrations WHERE team_id IN (
    SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- team_needs → teams
DELETE FROM team_needs WHERE team_id IN (
    SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- games → teams
DELETE FROM games WHERE home_team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'))
   OR away_team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- team_invites → teams
DELETE FROM team_invites WHERE team_id IN (
    SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- roster_movements → teams
DELETE FROM roster_movements WHERE team_id IN (
    SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- ═══ FK children of users ═══

-- notifications → users (CASCADE but be explicit)
DELETE FROM notifications WHERE user_id IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- payments → users
DELETE FROM payments WHERE user_id IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- coach_applications → users
DELETE FROM coach_applications WHERE user_id IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- player_event_registrations → users
DELETE FROM player_event_registrations WHERE user_id IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- media → users
DELETE FROM media WHERE uploaded_by IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- ═══ Now delete parent records ═══

-- event packages/divisions for seeded events
DELETE FROM event_packages WHERE event_id IN (
    SELECT id FROM tournament_events WHERE name IN ('Camp Retour à l''Origine 2026','Tournoi Dtached 2026'));
DELETE FROM event_divisions WHERE event_id IN (
    SELECT id FROM tournament_events WHERE name IN ('Camp Retour à l''Origine 2026','Tournoi Dtached 2026'));
DELETE FROM tournament_events WHERE name IN ('Camp Retour à l''Origine 2026','Tournoi Dtached 2026');

-- players (children cleared above)
DELETE FROM players WHERE team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- team_staff → teams, users
DELETE FROM team_staff WHERE team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- teams
DELETE FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens');

-- users
DELETE FROM users WHERE email IN (
    'coach.carter@dtached.com',
    'coach.prime@dtached.com',
    'coach.sarah@dtached.com',
    'coach.kelly@dtached.com',
    'player@dtached.com',
    'manager@dtached.com'
);
