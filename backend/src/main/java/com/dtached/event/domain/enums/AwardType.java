package com.dtached.event.domain.enums;

import java.util.Set;

/**
 * Tournament award types with embedded display metadata and sport-format
 * compatibility. Defining metadata in code (rather than a seeded lookup table)
 * keeps fresh deploys consistent with no separate seed step and avoids drift
 * between enum values and DB rows.
 *
 * <p>References issues #835 (E.10) and #851 (E.11).
 */
public enum AwardType {
    GAME_MVP(
            "Game MVP",
            "Best player in a single game",
            true,
            Set.of(StatSportFormat.SEVEN_V_SEVEN, StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG)),
    EVENT_MVP(
            "Event MVP",
            "Best player across the entire tournament",
            false,
            Set.of(StatSportFormat.SEVEN_V_SEVEN, StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG)),
    OFFENSIVE_MVP(
            "Offensive MVP",
            "Best offensive player",
            false,
            Set.of(StatSportFormat.SEVEN_V_SEVEN, StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG)),
    DEFENSIVE_MVP(
            "Defensive MVP",
            "Best defensive player",
            false,
            Set.of(StatSportFormat.SEVEN_V_SEVEN, StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG)),
    GIRLS_FLAG_MVP(
            "Girls Flag MVP",
            "Best player in the girls flag division",
            false,
            Set.of(StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG)),
    BREAKOUT(
            "Breakout Player",
            "Unexpected standout performance",
            false,
            Set.of(StatSportFormat.SEVEN_V_SEVEN, StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG)),
    POTW(
            "Player of the Week",
            "Mid-tournament standout performance",
            false,
            Set.of(StatSportFormat.SEVEN_V_SEVEN, StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG));

    private final String label;
    private final String description;
    private final boolean requiresGame;
    private final Set<StatSportFormat> supportedFormats;

    AwardType(String label, String description, boolean requiresGame,
              Set<StatSportFormat> supportedFormats) {
        this.label = label;
        this.description = description;
        this.requiresGame = requiresGame;
        this.supportedFormats = supportedFormats;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
    /** When true, the award MUST carry a game id (e.g. GAME_MVP). */
    public boolean requiresGame() { return requiresGame; }

    public boolean isSupportedFor(StatSportFormat format) {
        return format == null || supportedFormats.contains(format);
    }
}
