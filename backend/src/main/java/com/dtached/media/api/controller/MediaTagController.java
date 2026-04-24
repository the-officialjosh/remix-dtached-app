package com.dtached.media.api.controller;

import com.dtached.media.api.request.CreateMediaTagRequest;
import com.dtached.media.api.response.MediaTagResponse;
import com.dtached.media.application.service.MediaTagService;
import com.dtached.media.domain.entity.MediaTagEntityType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin-only CRUD for the polymorphic {@code media_tags} association
 * (issue #793). Class-level {@link PreAuthorize} mirrors the SecurityConfig
 * guard on {@code /api/admin/media/**} — belt-and-suspenders so the method
 * security stays correct even if the URL rule is ever re-scoped.
 */
@RestController
@RequestMapping("/api/admin/media/tags")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class MediaTagController {

    private final MediaTagService mediaTagService;

    @PostMapping
    public ResponseEntity<MediaTagResponse> create(@Valid @RequestBody CreateMediaTagRequest request) {
        MediaTagResponse response = mediaTagService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        mediaTagService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(params = "mediaId")
    public ResponseEntity<List<MediaTagResponse>> listByMedia(@RequestParam Long mediaId) {
        return ResponseEntity.ok(mediaTagService.listByMedia(mediaId));
    }

    @GetMapping(params = {"entityType", "entityId"})
    public ResponseEntity<List<MediaTagResponse>> listByEntity(
            @RequestParam MediaTagEntityType entityType,
            @RequestParam Long entityId) {
        return ResponseEntity.ok(mediaTagService.listByEntity(entityType, entityId));
    }
}
