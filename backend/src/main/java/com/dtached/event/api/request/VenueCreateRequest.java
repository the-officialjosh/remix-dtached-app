package com.dtached.event.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Admin POST {@code /api/admin/venues}. {@code amenities} is a free-form
 * map (e.g. {@code parking}/{@code shade}/{@code restrooms}/{@code lights}).
 */
public record VenueCreateRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 500) String location,
        @Positive Integer capacity,
        Map<String, Boolean> amenities) {}
