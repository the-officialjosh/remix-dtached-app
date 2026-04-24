package com.dtached.checkin.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Body for {@code POST /api/checkin/revoke/{qrId}} (issue #795 H.2). */
@Data
public class RevokeQrRequest {

    @NotBlank
    @Size(max = 128)
    private String reason;
}
