package com.dtached.admin.application.service;

import com.dtached.admin.api.request.BulkScheduleRequest;
import com.dtached.admin.api.response.BulkScheduleResponse;
import com.dtached.admin.api.response.ScheduleConflictDTO;
import com.dtached.event.application.service.ScheduleAdminWriteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Admin-facing façade for schedule management. The event-bounded implementation
 * lives in {@link ScheduleAdminWriteService}; this layer only forwards so the
 * admin controller can stay in the admin package while the write path respects
 * the Event ACL (see {@code EventAclTest}).
 *
 * <p>The delegate service already carries its own {@code @Transactional}
 * annotations, but we redeclare them here to document the transactional
 * boundary of this façade — making the contract explicit at the admin layer.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminScheduleService {

    private final ScheduleAdminWriteService scheduleAdminWriteService;

    @Transactional(readOnly = true)
    public List<ScheduleConflictDTO> getConflictsForEvent(Long eventId) {
        return scheduleAdminWriteService.getConflictsForEvent(eventId);
    }

    @Transactional
    public BulkScheduleResponse bulkSchedule(BulkScheduleRequest request) {
        return scheduleAdminWriteService.bulkSchedule(request);
    }
}
