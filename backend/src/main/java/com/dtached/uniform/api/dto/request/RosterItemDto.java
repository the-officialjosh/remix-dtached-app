package com.dtached.uniform.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RosterItemDto(
        Long playerId,
        @NotBlank @Size(max = 160) String playerName,
        Integer jerseyNumber,
        @Size(max = 10) String jerseySize,
        @Size(max = 10) String shortsSize
) {}
