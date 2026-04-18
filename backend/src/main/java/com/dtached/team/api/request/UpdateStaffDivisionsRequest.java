package com.dtached.team.api.request;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateStaffDivisionsRequest {

    private List<Long> divisionIds;
}
