package com.dtached.player.api.request;

import com.dtached.shared.domain.enums.Division;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class UpdateProfileRequest {
    private String firstName;
    private String lastName;
    private String photoUrl;
    /** Action-shot photo for the 3D player card (issue #933). Independent slot from {@link #photoUrl}. */
    private String cardPhotoUrl;
    // Player-specific fields
    private String position;
    private String height;
    private String weight;
    private String city;
    private String province;
    private Integer jerseyNumber;
    private String bio;
    private String videoUrl;
    private String dob;
    private String gender;
    private Division preferredDivision;
    private Boolean notifyTeamRequests;
    private Boolean notifyMatchUpdates;
    private Boolean notifyEventEligibility;
    private Boolean notifyRosterLocks;

    // F.7 scouting profile
    @Min(1900) @Max(2100)
    private Integer graduationYear;
    private String teamHistory;
    private String awards;
}
