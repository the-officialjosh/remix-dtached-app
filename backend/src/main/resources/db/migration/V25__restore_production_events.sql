-- V25: Restore production events, divisions, and packages.
-- V24 purged the seeded events; this re-creates them as PUBLISHED so the
-- platform homepage, events page, and registration flows work correctly.

-- ═══ Events ═══

INSERT INTO tournament_events (name, description, location, address, city, province_state,
    start_date, end_date, registration_deadline, format, status, max_teams, entry_fee, event_type, created_at)
VALUES
    ('Camp Retour à l''Origine 2026',
     'Camp d''entraînement intensif de flag football — 5e édition. Drills, compétitions et remise de prix.',
     'Montréal', NULL, 'Montréal', 'QC',
     '2026-06-28', '2026-06-28', '2026-06-21',
     '7v7', 'PUBLISHED', NULL, 0, 'CAMP', CURRENT_TIMESTAMP),

    ('Tournoi Dtached 2026',
     '7v7 Boys & Flag Girls — Le tournoi de fin de semaine mettant en vedette les meilleures équipes du Canada.',
     'Montréal', NULL, 'Montréal', 'QC',
     '2026-06-28', '2026-06-29', '2026-06-21',
     '7v7', 'PUBLISHED', 64, 500, 'TOURNAMENT', CURRENT_TIMESTAMP);

-- ═══ Divisions ═══

INSERT INTO event_divisions (event_id, name, age_group, max_teams, format)
SELECT id, '7v7 Boys', 'Open', 32, '7v7' FROM tournament_events WHERE name = 'Tournoi Dtached 2026';

INSERT INTO event_divisions (event_id, name, age_group, max_teams, format)
SELECT id, 'Flag Girls', 'Open', 32, 'Flag' FROM tournament_events WHERE name = 'Tournoi Dtached 2026';

INSERT INTO event_divisions (event_id, name, age_group, max_teams, format)
SELECT id, 'Camp Open', 'Open', NULL, '7v7' FROM tournament_events WHERE name = 'Camp Retour à l''Origine 2026';

-- ═══ Packages ═══

-- Camp packages
INSERT INTO event_packages (event_id, name, price, description, includes, is_default, sort_order)
SELECT id, 'Camp Individual', 75.00, 'Individual camp registration',
       'Camp access, jersey, shorts, gift bag', TRUE, 1
FROM tournament_events WHERE name = 'Camp Retour à l''Origine 2026';

-- Tournament packages
INSERT INTO event_packages (event_id, name, price, description, includes, is_default, sort_order)
SELECT id, 'Team Entry', 500.00, 'Full team entry — up to 12 players',
       'Team registration, field access, referee fees, scorekeeping', TRUE, 1
FROM tournament_events WHERE name = 'Tournoi Dtached 2026';

INSERT INTO event_packages (event_id, name, price, description, includes, is_default, sort_order)
SELECT id, 'Individual Player', 60.00, 'Individual player registration (free agent)',
       'Player registration, field access, free agent draft pool', FALSE, 2
FROM tournament_events WHERE name = 'Tournoi Dtached 2026';
