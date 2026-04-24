package com.dtached.sponsor.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Admin request body for {@code PUT /api/admin/sponsors/{id}}.
 *
 * <p>Same shape as {@link SponsorCreateRequest} — {@code name} is still
 * required on update; optional fields may be cleared by sending
 * {@code null} or an empty string.
 */
public record SponsorUpdateRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 1024) @Pattern(regexp = "^(https?://.+)?$", message = "logoUrl must start with http:// or https://") String logoUrl,
        @Size(max = 1024) @Pattern(regexp = "^(https?://.+)?$", message = "websiteUrl must start with http:// or https://") String websiteUrl,
        String description,
        Boolean isActive) {}
