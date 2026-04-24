package com.dtached.sponsor.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Admin request body for {@code POST /api/admin/sponsors}.
 *
 * <p>{@code name} is required; all other fields are optional. URL fields must
 * be {@code http(s)://…} when supplied so we never render a {@code javascript:}
 * or {@code data:} URL inside an {@code <a>} tag. Empty strings are permitted
 * so the frontend can clear a previously-set URL without sending {@code null}.
 *
 * @param name        display name of the sponsor (required, max 255)
 * @param logoUrl     optional http(s) URL to the logo image (max 1024)
 * @param websiteUrl  optional http(s) URL to the sponsor website (max 1024)
 * @param description optional free-text description
 * @param isActive    whether the sponsor is active; {@code null} defaults to true
 */
public record SponsorCreateRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 1024) @Pattern(regexp = "^(https?://.+)?$", message = "logoUrl must start with http:// or https://") String logoUrl,
        @Size(max = 1024) @Pattern(regexp = "^(https?://.+)?$", message = "websiteUrl must start with http:// or https://") String websiteUrl,
        String description,
        Boolean isActive) {}
