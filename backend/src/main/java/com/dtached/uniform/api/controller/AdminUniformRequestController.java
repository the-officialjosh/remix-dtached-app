package com.dtached.uniform.api.controller;

import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/uniform-requests")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUniformRequestController {

    private final UniformRequestService service;
    private final UniformRequestMapper mapper;

    @GetMapping
    public ResponseEntity<List<UniformRequestResponse>> list(
            @RequestParam(required = false) UniformRequestStatus status) {
        List<UniformRequestResponse> out = (status == null)
                ? mapper.toResponseList(service.listAll())
                : mapper.toResponseList(service.listByStatus(status));
        return ResponseEntity.ok(out);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UniformRequestResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(mapper.toResponse(service.getById(id)));
    }
}
