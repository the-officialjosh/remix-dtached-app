package com.dtached.dtached.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateSettingsRequest {

    @NotEmpty(message = "settings map must not be empty")
    private Map<String, String> settings;
}
