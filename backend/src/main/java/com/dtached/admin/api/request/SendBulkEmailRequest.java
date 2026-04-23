package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/admin/email/bulk}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body. {@code type}
 * names the template to render and is required.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SendBulkEmailRequest {

    @NotBlank(message = "type is required")
    private String type;
}
