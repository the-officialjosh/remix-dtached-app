package com.dtached.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SetStaffRoleRequest {

    @NotBlank(message = "Role is required")
    private String role;
}
