package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPlayerUpsertRequest {
    @NotBlank(message = "First name is required")
    private String firstName;

    @NotBlank(message = "Last name is required")
    private String lastName;

    private String position;
    private Integer jerseyNumber;
    private Long teamId;

    @Size(max = 10, message = "Date of birth format too long")
    private String dob;

    private String gender;

    /** 1:1 headshot URL (#975) — admins set the event headshot here. */
    private String photoUrl;

    /** Action-shot URL for the 3D player card (#975 / #933). */
    private String cardPhotoUrl;
}
