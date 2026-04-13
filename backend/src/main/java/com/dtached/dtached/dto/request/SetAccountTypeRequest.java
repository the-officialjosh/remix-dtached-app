package com.dtached.dtached.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SetAccountTypeRequest {

    @NotBlank(message = "accountType is required")
    private String accountType;
}
