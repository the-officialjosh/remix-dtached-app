package com.dtached.coach.api.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code PUT /api/admin/coach-applications/{id}/reject}.
 *
 * <p>Replaces the legacy optional {@code Map<String, String>} body. The
 * {@code notes} field is optional (admin may reject without a note); a
 * completely empty body is also acceptable and will be mapped to a DTO
 * with null notes (see {@code required = false} on the controller).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RejectCoachApplicationRequest {

    @Size(max = 2000, message = "notes must be 2000 characters or fewer")
    private String notes;
}
