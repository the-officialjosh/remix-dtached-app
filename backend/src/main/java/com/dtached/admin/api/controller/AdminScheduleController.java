package com.dtached.admin.api.controller;

import com.dtached.admin.api.request.BulkScheduleRequest;
import com.dtached.admin.api.response.BulkScheduleResponse;
import com.dtached.admin.api.response.ScheduleConflictDTO;
import com.dtached.admin.application.service.AdminScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/schedule")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminScheduleController {

    private final AdminScheduleService adminScheduleService;

    @GetMapping("/conflicts")
    public ResponseEntity<List<ScheduleConflictDTO>> getConflicts(@RequestParam Long eventId) {
        return ResponseEntity.ok(adminScheduleService.getConflictsForEvent(eventId));
    }

    @PostMapping("/bulk")
    public ResponseEntity<BulkScheduleResponse> bulkSchedule(@Valid @RequestBody BulkScheduleRequest body) {
        return ResponseEntity.ok(adminScheduleService.bulkSchedule(body));
    }
}
