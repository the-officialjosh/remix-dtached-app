package com.dtached.audit.api.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO returned by AuditController.restore — replaces the raw {@code Map<String,Object>}
 * response introduced in the initial implementation (see issue #472).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RestoreResponseDTO {
    private boolean success;
    private String message;
}
