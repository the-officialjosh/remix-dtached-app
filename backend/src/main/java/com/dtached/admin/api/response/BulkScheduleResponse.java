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
    private List<GameDTO> created;
    private List<GameDTO> updated;
    /** Informational; the bulk operation still persisted even when non-empty. */
    private List<ScheduleConflictDTO> conflicts;
}
