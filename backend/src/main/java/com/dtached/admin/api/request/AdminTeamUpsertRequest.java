package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.dtached.team.domain.entity.Team;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminTeamUpsertRequest {
    @NotBlank(message = "Team name is required")
    private String name;

    private String type;
    private String city;
    private String provinceState;
    private String bio;
    private String logoUrl;
    private String bannerUrl;
}
