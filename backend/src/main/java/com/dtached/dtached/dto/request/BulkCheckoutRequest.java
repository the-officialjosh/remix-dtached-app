package com.dtached.dtached.dto.request;

import jakarta.validation.Valid;
import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkCheckoutRequest {

    private List<Long> playerCardPlayerIds;

    @Valid
    private List<BulkCheckoutEventEntry> eventEntries;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BulkCheckoutEventEntry {
        private Long eventRegistrationId;
    }
}
