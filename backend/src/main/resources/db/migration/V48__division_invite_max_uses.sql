ALTER TABLE divisions ADD COLUMN player_code_max_uses INTEGER DEFAULT 50;
ALTER TABLE divisions ADD COLUMN player_code_use_count INTEGER DEFAULT 0;
ALTER TABLE divisions ADD COLUMN coach_code_max_uses INTEGER DEFAULT 10;
ALTER TABLE divisions ADD COLUMN coach_code_use_count INTEGER DEFAULT 0;
