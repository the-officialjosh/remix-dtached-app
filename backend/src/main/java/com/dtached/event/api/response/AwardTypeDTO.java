package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Description of a single {@code AwardType} value with its display label,
 * description, sport-format compatibility, and game requirement. Returned by
 * {@code GET /api/awards/types} so admin UIs render the picker without
 * hardcoding labels (E.11 / #851).
 */
@Data
@Builder
public class AwardTypeDTO {
    private String type;
    private String label;
    private String description;
    private boolean requiresGame;
    private List<String> supportedFormats;
}
