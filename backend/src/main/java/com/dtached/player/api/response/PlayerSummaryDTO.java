package com.dtached.player.api.response;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * Public free-agent browse projection.
 *
 * <p>Extends {@link BasePlayerDTO} with demographics shown on the free-agent
 * card (height, weight, city, province). JSON shape preserved — legacy
 * frontend consumers continue to read these field names.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder
@NoArgsConstructor
public class PlayerSummaryDTO extends BasePlayerDTO {
    private String height;
    private String weight;
    private String city;
    private String province;
    private Boolean isVerified;
}
