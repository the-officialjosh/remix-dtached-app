package com.dtached.coach.api.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/coach-applications} and
 * {@code POST /api/coach-applications/public}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body. Both the
 * authenticated and public variants accept the same fields; the
 * authenticated submit defaults {@code fullName} / {@code email} from
 * the current user if omitted.
 *
 * <p>For the authenticated variant {@code fullName} and {@code email}
 * are optional (service falls back to the current user). For the public
 * variant, {@code fullName} is required — enforced at the service layer
 * because a single DTO serves both endpoints.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitCoachApplicationRequest {

    @Size(max = 200, message = "fullName must be 200 characters or fewer")
    private String fullName;

    @Email(message = "email must be a well-formed address")
    @Size(max = 254, message = "email must be 254 characters or fewer")
    private String email;

    @Size(max = 30, message = "phone must be 30 characters or fewer")
    private String phone;

    @Size(max = 200, message = "teamName must be 200 characters or fewer")
    private String teamName;

    @Size(max = 200, message = "leagueOrOrg must be 200 characters or fewer")
    private String leagueOrOrg;

    @Size(max = 120, message = "city must be 120 characters or fewer")
    private String city;

    @Size(max = 500, message = "socialOrWebsite must be 500 characters or fewer")
    private String socialOrWebsite;

    @Size(max = 2000, message = "notes must be 2000 characters or fewer")
    private String notes;
}
