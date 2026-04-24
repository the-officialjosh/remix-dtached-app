package com.dtached.admin.api.response;

import com.dtached.event.api.response.GameDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkScheduleResponse {
    /** @deprecated prefer {@link #results} which preserves per-slot ordering. */
    @Deprecated
    private List<GameDTO> created;
    /** @deprecated prefer {@link #results} which preserves per-slot ordering. */
    @Deprecated
    private List<GameDTO> updated;
    /**
     * Per-slot outcome, ordered identically to the request's {@code games[]}
     * list. Callers should use this to correlate a request row to its
     * persisted game id — the separate {@link #created} / {@link #updated}
     * lists carry no row correspondence when a submission mixes creates
     * and updates.
     */
    private List<SlotResult> results;
    /** Informational; the bulk operation still persisted even when non-empty. */
    private List<ScheduleConflictDTO> conflicts;

    /** The action that produced the corresponding {@link SlotResult#getGameId()}. */
    public enum Action { CREATED, UPDATED }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SlotResult {
        /** Zero-based index into the original {@code request.games[]} list. */
        private int slotIndex;
        /** Persisted game id (never {@code null} — every slot produces a row). */
        private Long gameId;
        /** Whether this slot resulted in a new game or an update. */
        private Action action;
    }
}
