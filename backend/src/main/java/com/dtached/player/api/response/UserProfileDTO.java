package com.dtached.player.api.response;

import com.dtached.shared.domain.enums.Division;
import lombok.*;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class UserProfileDTO {
    private Long userId;
    private String email;
    private String role;
    private String firstName;
    private String lastName;
    private String photoUrl;
    private Boolean emailConfirmed;

    // Player profile (null if no player linked)
    private Long playerId;
    private String position;
    private String height;
    private String weight;
    private String city;
    private String province;
    private Integer jerseyNumber;
    private String bio;
    private String videoUrl;
    private String status;
    private String teamName;
    private String dob;
    private String gender;
    private Division preferredDivision;
    private Boolean isVerified;
    private Boolean hasPlayerProfile;
    private Boolean notifyTeamRequests;
    private Boolean notifyMatchUpdates;
    private Boolean notifyEventEligibility;
    private Boolean notifyRosterLocks;

    // F.7 scouting profile
    private Integer graduationYear;
    private String teamHistory;
    private String awards;
    private String scoutingSlug;

    /**
     * Action-shot photo for the 3D player card (issue #933). Independent
     * slot from {@link #photoUrl} (1:1 headshot). May be null.
     */
    private String cardPhotoUrl;
}
