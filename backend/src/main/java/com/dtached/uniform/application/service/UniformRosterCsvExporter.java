package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Roster-only CSV export for a {@link UniformRequest}. Produces a single
 * {@code name,number,jersey_size,shorts_size} sheet the factory (or Dtached
 * staff) can import into any spreadsheet tool. Extracted out of the admin
 * controller so the building logic stays testable as a plain service.
 */
@Service
@RequiredArgsConstructor
public class UniformRosterCsvExporter {

    private final UniformRequestService requestService;

    @Transactional(readOnly = true)
    public String exportRoster(Long requestId) {
        UniformRequest req = requestService.getByIdWithRoster(requestId);
        StringBuilder sb = new StringBuilder("name,number,jersey_size,shorts_size\n");
        for (UniformRequestRosterItem r : req.getRoster()) {
            sb.append(escape(r.getPlayerName())).append(',')
              .append(r.getJerseyNumber() == null ? "" : r.getJerseyNumber()).append(',')
              .append(escape(r.getJerseySize())).append(',')
              .append(escape(r.getShortsSize())).append('\n');
        }
        return sb.toString();
    }

    static String escape(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
