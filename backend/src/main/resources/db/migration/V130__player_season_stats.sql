-- V130: Per-player season stat totals (#976).
--
-- Admins enter a player's aggregate stats from the dashboard stat editor
-- (PlayerTab / GameManagement "Stats" tab -> POST /api/admin/stats/update).
-- These flat totals are surfaced on the player cards and profile. They are
-- independent of the per-game PlayerGameStat system, which remains the source
-- of truth for play-by-play scoring (event leaderboards / scouting career stats).
ALTER TABLE players
    ADD COLUMN total_yards             INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN total_catches           INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN total_touchdowns        INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN total_interceptions     INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN total_pass_yards        INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN total_pass_attempts     INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN total_pass_completions  INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN total_sacks             INTEGER NOT NULL DEFAULT 0;
