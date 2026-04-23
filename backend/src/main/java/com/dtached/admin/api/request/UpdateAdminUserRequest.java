package com.dtached.admin.api.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code PUT /api/admin/users/{userId}}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body. Both fields are
 * optional — the handler applies a partial update only to fields that are
 * present and non-blank.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateAdminUserRequest {

    @Size(max = 100, message = "firstName must be 100 characters or fewer")
    private String firstName;

    @Size(max = 100, message = "lastName must be 100 characters or fewer")
    private String lastName;
}
