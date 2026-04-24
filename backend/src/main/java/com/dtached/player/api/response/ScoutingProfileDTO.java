package com.dtached.player.api.response;

import com.dtached.shared.domain.enums.Division;
import lombok.*;

/**
 * Public scouting profile returned by {@code /api/public/scouting/{slug}}.
 *
 * <p>Fields are a read-only, recruiter-facing projection of {@code Player}
 * — no PII like DOB, email, or emergency contacts. See issue #773.
 */
@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ScoutingProfileDTO {
    private Long playerId;
    private String firstName;
    private String lastName;
    private String photoUrl;
    private String position;
    private String height;
    private String weight;
    private String city;
    private String province;
    private Integer jerseyNumber;
    private String bio;
    private String videoUrl;
    private Division preferredDivision;
    private String schoolClub;
    private String teamName;
    private Integer graduationYear;
    private String teamHistory;
    private String awards;
    private String scoutingSlug;
}
