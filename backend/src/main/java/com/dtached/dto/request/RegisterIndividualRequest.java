package com.dtached.dto.request;

import lombok.*;

/**
 * Payload for a solo (player-driven) event registration.
 * Validated at the controller boundary via {@code @Valid} and mapped to
 * {@link com.dtached.service.registration.RegistrationIntent.IndividualIntent}
 * inside the controller.
 */
@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class RegisterIndividualRequest {

    /** Optional — PLAYER-scoped package. */
    private Long packageId;

    /** Optional — event division. */
    private Long divisionId;

    private String jerseySize;
    private String shortsSize;

    /** Optional — declared team name if {@link #hasTeam} is true. */
    private String teamName;

    /** Player category (e.g. SKILLS, COMPETITIVE). */
    private String category;

    private Boolean hasTeam;

    /** Optional — highlight-reel URL. */
    private String videoUrl;

    private String notes;
}
