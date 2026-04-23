package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request body for {@code POST /api/admin/email/custom}.
 *
 * <p>Replaces the legacy {@code Map<String, Object>} body with its
 * type-unsafe {@code Object → Number → longValue} cast chain for
 * {@code userIds}. Subject/body are required; recipientGroup and userIds
 * are alternative targeting modes (service resolves precedence).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SendCustomEmailRequest {

    @NotBlank(message = "subject is required")
    @Size(max = 250, message = "subject must be 250 characters or fewer")
    private String subject;

    @NotBlank(message = "body is required")
    private String body;

    private String recipientGroup;

    private List<Long> userIds;
}
