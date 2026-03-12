-- Remove seeded demo data that leaked to production before @Profile("dev") guard was added.
-- Keeps real user data intact. Only targets records matching known seed values.
-- Order: deepest FK children first, then parents.

-- Seeded user emails to purge
-- coach.carter@dtached.com, coach.prime@dtached.com, coach.sarah@dtached.com,
-- coach.kelly@dtached.com, player@dtached.com, manager@dtached.com

-- Seeded team names to purge: Titans, Warriors, Valkyries, Sirens

-- 1. Remove any notifications for seeded users
DELETE FROM notifications WHERE user_id IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- 2. Remove any payments for seeded users
DELETE FROM payments WHERE user_id IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- 3. Remove any coach applications for seeded users
DELETE FROM coach_applications WHERE user_id IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- 4. Remove event registration players linked to seeded teams/events
DELETE FROM event_registration_players WHERE registration_id IN (
    SELECT id FROM player_registrations WHERE team_id IN (
        SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens')));

-- 5. Remove player registrations linked to seeded teams
DELETE FROM player_registrations WHERE team_id IN (
    SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- 6. Remove player registrations linked to seeded users
DELETE FROM player_registrations WHERE user_id IN (SELECT id FROM users WHERE email IN (
    'coach.carter@dtached.com','coach.prime@dtached.com','coach.sarah@dtached.com',
    'coach.kelly@dtached.com','player@dtached.com','manager@dtached.com'));

-- 7. Remove seeded games
DELETE FROM games WHERE home_team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'))
   OR away_team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- 8. Remove seeded event packages
DELETE FROM event_packages WHERE event_id IN (
    SELECT id FROM tournament_events WHERE name IN ('Camp Retour à l''Origine 2026','Tournoi Dtached 2026'));

-- 9. Remove seeded event divisions
DELETE FROM event_divisions WHERE event_id IN (
    SELECT id FROM tournament_events WHERE name IN ('Camp Retour à l''Origine 2026','Tournoi Dtached 2026'));

-- 10. Remove registrations linked to seeded events
DELETE FROM player_registrations WHERE event_id IN (
    SELECT id FROM tournament_events WHERE name IN ('Camp Retour à l''Origine 2026','Tournoi Dtached 2026'));

-- 11. Remove seeded events
DELETE FROM tournament_events WHERE name IN ('Camp Retour à l''Origine 2026','Tournoi Dtached 2026');

-- 12. Remove seeded players
DELETE FROM players WHERE team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- 13. Remove seeded team invites
DELETE FROM team_invites WHERE team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- 14. Remove seeded team staff
DELETE FROM team_staff WHERE team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- 15. Remove roster movements for seeded teams
DELETE FROM roster_movements WHERE team_id IN (SELECT id FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens'));

-- 16. Remove seeded teams
DELETE FROM teams WHERE name IN ('Titans','Warriors','Valkyries','Sirens');

-- 17. Remove seeded demo users
DELETE FROM users WHERE email IN (
    'coach.carter@dtached.com',
    'coach.prime@dtached.com',
    'coach.sarah@dtached.com',
    'coach.kelly@dtached.com',
    'player@dtached.com',
    'manager@dtached.com'
);
