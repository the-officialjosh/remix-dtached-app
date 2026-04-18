package com.dtached.team.api.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JoinTeamPlayerRequest {

    @NotNull(message = "teamId is required")
    private Long teamId;

    private List<Long> divisionIds;
}
