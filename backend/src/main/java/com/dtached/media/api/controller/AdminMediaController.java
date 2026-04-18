package com.dtached.media.api.controller;

import com.dtached.media.api.response.MediaDTO;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.media.application.service.MediaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/media")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminMediaController {

    private final MediaService mediaService;

    /**
     * Bulk upload media files, optionally linked to an event.
     * Handles partial failures: returns successfully uploaded media alongside error details.
     */
    @PostMapping("/bulk-upload")
    public ResponseEntity<Map<String, Object>> bulkUpload(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) String caption,
            @RequestParam(required = false) String album,
            @RequestParam(required = false) String tags
    ) {
        if (!mediaService.isStorageEnabled()) {
            return ResponseEntity.status(503).body(Map.of(
                    "error", "File storage is not configured"
            ));
        }

        if (files == null || files.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "No files provided"
            ));
        }

        TournamentEvent event;
        try {
            event = mediaService.findEventForUpload(eventId);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }

        List<MediaDTO> uploaded = new ArrayList<>();
        List<Map<String, String>> errors = new ArrayList<>();

        for (MultipartFile file : files) {
            try {
                MediaDTO dto = mediaService.uploadMedia(file, event, caption, album, tags);
                uploaded.add(dto);
            } catch (IllegalArgumentException e) {
                errors.add(Map.of(
                        "file", file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown",
                        "error", e.getMessage()
                ));
            } catch (Exception e) {
                log.error("Failed to upload file {}: {}", file.getOriginalFilename(), e.getMessage());
                errors.add(Map.of(
                        "file", file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown",
                        "error", "Upload failed: " + e.getMessage()
                ));
            }
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("uploaded", uploaded);
        response.put("errors", errors);
        response.put("totalFiles", files.size());
        response.put("successCount", uploaded.size());
        response.put("errorCount", errors.size());

        if (errors.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } else if (uploaded.isEmpty()) {
            return ResponseEntity.status(500).body(response);
        } else {
            return ResponseEntity.status(207).body(response);
        }
    }

    /**
     * List all media, optionally filtered by eventId.
     */
    @GetMapping
    public ResponseEntity<List<MediaDTO>> listMedia(
            @RequestParam(required = false) Long eventId
    ) {
        return ResponseEntity.ok(mediaService.listAdminMedia(eventId));
    }

    /**
     * Delete a media record and its file from S3.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMedia(@PathVariable Long id) {
        boolean found = mediaService.deleteMedia(id);
        if (!found) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }
}
