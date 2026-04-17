package com.dtached.controller;

import com.dtached.dto.MediaDTO;
import com.dtached.mapper.MediaMapper;
import com.dtached.model.Media;
import com.dtached.model.TournamentEvent;
import com.dtached.repository.MediaRepository;
import com.dtached.service.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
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

    private final StorageService storageService;
    private final MediaRepository mediaRepository;
    private final MediaMapper mediaMapper;
    private final EntityManager entityManager;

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
        if (!storageService.isEnabled()) {
            return ResponseEntity.status(503).body(Map.of(
                    "error", "File storage is not configured"
            ));
        }

        if (files == null || files.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "No files provided"
            ));
        }

        TournamentEvent event = null;
        if (eventId != null) {
            event = entityManager.find(TournamentEvent.class, eventId);
            if (event == null) {
                return ResponseEntity.badRequest().body(Map.of(
                        "error", "Event not found with id: " + eventId
                ));
            }
        }

        List<MediaDTO> uploaded = new ArrayList<>();
        List<Map<String, String>> errors = new ArrayList<>();

        for (MultipartFile file : files) {
            try {
                String key = storageService.uploadFile(file, "media");
                String proxyUrl = "/api/files/" + key;

                Media media = Media.builder()
                        .url(proxyUrl)
                        .type("photo")
                        .event(event)
                        .caption(caption)
                        .album(album)
                        .tags(tags)
                        .uploadedAt(LocalDateTime.now())
                        .build();

                media = mediaRepository.save(media);
                uploaded.add(mediaMapper.toDTO(media));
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
            // All files succeeded — 201 Created
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } else if (uploaded.isEmpty()) {
            // All files failed
            return ResponseEntity.status(500).body(response);
        } else {
            // Partial success — 207 Multi-Status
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
        List<Media> mediaList;
        if (eventId != null) {
            mediaList = mediaRepository.findByEventId(eventId);
        } else {
            mediaList = mediaRepository.findAllByOrderByUploadedAtDesc();
        }
        return ResponseEntity.ok(mediaMapper.toDTOList(mediaList));
    }

    /**
     * Delete a media record and its file from S3.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMedia(@PathVariable Long id) {
        Media media = mediaRepository.findById(id).orElse(null);
        if (media == null) {
            return ResponseEntity.notFound().build();
        }

        // Delete from S3 — extract the key from the proxy URL
        String url = media.getUrl();
        if (url != null && url.startsWith("/api/files/")) {
            String s3Key = url.substring("/api/files/".length());
            storageService.deleteFile(s3Key);
        }

        mediaRepository.delete(media);

        return ResponseEntity.noContent().build();
    }
}
