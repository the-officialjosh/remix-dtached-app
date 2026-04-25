package com.dtached.event.api.request;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Admin PATCH {@code /api/admin/venues/{id}}. All fields optional;
 * {@code null} fields are ignored by the MapStruct merger.
 */
public record VenueUpdateRequest(
        @Size(max = 255) String name,
        @Size(max = 500) String location,
        @Positive Integer capacity,
        Map<String, Boolean> amenities) {}
