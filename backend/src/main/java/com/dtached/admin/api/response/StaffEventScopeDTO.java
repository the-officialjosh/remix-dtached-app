package com.dtached.admin.api.response;

import com.dtached.shared.domain.enums.UserEventScopeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * The active {@link UserEventScopeType} grants a STAFF user holds on a single
 * event. Populated by {@code StaffService.getMyEventScopes*()} and returned
 * from {@code GET /api/staff/events/{eventId}/scopes} and
 * {@code GET /api/staff/my-scopes} so the staff dashboard can render the
 * per-event capabilities a user actually has (scoring, check-in, media, …)
 * without leaking other users' grants.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffEventScopeDTO {
    private Long eventId;
    private String eventName;
    private List<UserEventScopeType> scopes;
}
