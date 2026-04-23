package com.dtached.team.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/transfers}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body. The manual
 * "Team tag is required" 400 in the controller is now a contract-level
 * Bean Validation constraint.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RequestTransferRequest {

    @NotBlank(message = "teamTag is required")
    @Size(max = 50, message = "teamTag must be 50 characters or fewer")
    private String teamTag;
}
