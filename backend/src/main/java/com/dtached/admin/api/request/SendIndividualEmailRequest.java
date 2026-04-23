package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/admin/email/individual}.
 *
 * <p>Replaces the legacy {@code Map<String, Object>} body. {@code userId}
 * was previously parsed with a type-unsafe {@code Long.parseLong(rawUserId.toString())}
 * fallback; the DTO now enforces {@code Long} at the JSON boundary.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SendIndividualEmailRequest {

    @NotNull(message = "userId is required")
    @Positive(message = "userId must be positive")
    private Long userId;

    @NotBlank(message = "subject is required")
    @Size(max = 250, message = "subject must be 250 characters or fewer")
    private String subject;

    @NotBlank(message = "body is required")
    private String body;
}
