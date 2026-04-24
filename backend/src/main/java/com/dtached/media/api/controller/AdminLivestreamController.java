package com.dtached.media.api.controller;

import com.dtached.media.api.request.LivestreamStatusRequest;
import com.dtached.media.api.request.UpsertLivestreamRequest;
import com.dtached.media.api.response.LivestreamResponse;
import com.dtached.media.application.service.LivestreamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/livestreams")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminLivestreamController {

    private final LivestreamService livestreamService;

    @PostMapping
    public ResponseEntity<LivestreamResponse> create(
            @Valid @RequestBody UpsertLivestreamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(livestreamService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LivestreamResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpsertLivestreamRequest request) {
        return ResponseEntity.ok(livestreamService.update(id, request));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<LivestreamResponse> transitionStatus(
            @PathVariable Long id,
            @Valid @RequestBody LivestreamStatusRequest request) {
        return ResponseEntity.ok(livestreamService.transitionStatus(id, request.getStatus()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        livestreamService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
