package com.dtached.uniform.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Admin request body for {@code POST /api/admin/uniform-requests/{id}/quote}.
 *
 * @param amountCents quoted amount in minor units (must be positive)
 * @param currency    ISO 4217 currency code ("CAD", "USD", …)
 * @param quoteNotes  optional breakdown / notes shown to the coach
 */
public record SendQuoteRequest(
        @Positive int amountCents,
        @NotBlank @Size(min = 3, max = 3) String currency,
        @Size(max = 2000) String quoteNotes) {}
