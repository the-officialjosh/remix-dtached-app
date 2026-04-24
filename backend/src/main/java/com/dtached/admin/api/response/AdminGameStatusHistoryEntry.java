package com.dtached.admin.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Admin-scoped projection of {@code GameStatusHistory}. Identical to
 * {@link com.dtached.event.api.response.PublicGameStatusHistoryEntry} but
 * also surfaces the numeric {@code changedByUserId} for admin audit drill-
 * through. Part of A.7 (#729).
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminGameStatusHistoryEntry {
    Long id;
    String from;
    String to;
    LocalDateTime changedAt;
    Long changedByUserId;
    String changedByName;
    String reason;
}
