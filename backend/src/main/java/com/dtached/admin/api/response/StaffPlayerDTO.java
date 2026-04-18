package com.dtached.admin.api.response;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.dtached.player.api.response.BasePlayerDTO;

/**
 * Staff dashboard player list projection.
 *
 * <p>Extends {@link BasePlayerDTO} with account + roster fields the staff
 * view shows (email, jersey number, verified flag, team name). JSON shape
 * preserved — existing staff frontend continues to read these field names.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder
@NoArgsConstructor
public class StaffPlayerDTO extends BasePlayerDTO {
    private String email;
    private Integer number;
    private Boolean isVerified;
    private String team;
}
