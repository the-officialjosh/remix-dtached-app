package com.dtached.player.api.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateActiveCardTierRequest {
    @NotNull
    @Min(1)
    @Max(4)
    private Integer tier;
}
