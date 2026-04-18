package com.dtached.player.api.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * Base shape shared across the "player projection" DTO family.
 *
 * <p>Consolidates the core identity fields used by {@link PlayerSummaryDTO}
 * (public free-agent browse) and {@link StaffPlayerDTO} (staff dashboard list).
 * Subclasses add their own view-specific fields via {@code @SuperBuilder}.
 *
 * <p>Kept intentionally thin — this is a contract shape for REST responses,
 * not a domain object. No business logic belongs here.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class BasePlayerDTO {
    private Long id;
    private String firstName;
    private String lastName;
    private String position;
    private String photoUrl;
}
