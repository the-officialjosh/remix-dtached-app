package com.dtached.admin.api.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code PUT /api/admin/players/{id}/scouting-profile}.
 *
 * <p>Lets an admin curate the recruiter-facing scouting fields on a
 * {@code Player}. Every field is optional — null means "leave unchanged",
 * blank means "clear". See issue #773 (F.7).
 *
 * <p>{@code teamHistory} and {@code awards} are stored as JSONB on the
 * {@code players} table; the controller persists whatever JSON string the
 * caller submits and leaves shape validation to the frontend editor.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateScoutingProfileRequest {

    @Size(max = 4000, message = "bio must be 4000 characters or less")
    private String bio;

    @Size(max = 64, message = "position must be 64 characters or less")
    private String position;

    @Min(value = 50, message = "heightCm must be at least 50")
    @Max(value = 260, message = "heightCm must be at most 260")
    private Integer heightCm;

    @Min(value = 20, message = "weightKg must be at least 20")
    @Max(value = 250, message = "weightKg must be at most 250")
    private Integer weightKg;

    @Min(value = 1900, message = "graduationYear must be 1900 or later")
    @Max(value = 2100, message = "graduationYear must be 2100 or earlier")
    private Integer graduationYear;

    /** JSON-encoded team history; persisted to the JSONB column as-is. */
    @Size(max = 16000, message = "teamHistory must be 16000 characters or less")
    private String teamHistory;

    /** JSON-encoded awards list; persisted to the JSONB column as-is. */
    @Size(max = 16000, message = "awards must be 16000 characters or less")
    private String awards;

    @Pattern(
            regexp = "^[a-z0-9-]{3,50}$",
            message = "scoutingSlug must be 3-50 chars of lowercase letters, digits, or hyphens"
    )
    private String scoutingSlug;
}
