package com.dtached.dtached.dto.request;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateStaffDivisionsRequest {

    private List<Long> divisionIds;
}
