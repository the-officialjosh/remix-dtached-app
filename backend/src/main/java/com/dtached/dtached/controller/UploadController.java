package com.dtached.dtached.controller;

import com.dtached.dtached.service.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UploadController {

    private final StorageService storageService;

    /**
     * Upload an image file to Railway Bucket storage.
     * Returns a proxy URL that, when accessed, redirects to a presigned bucket URL.
     */
    @PostMapping("/uploads/image")
    public ResponseEntity<Map<String, String>> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "folder", defaultValue = "photos") String folder
    ) {
        try {
            if (!storageService.isEnabled()) {
                return ResponseEntity.status(503).body(Map.of(
                        "error", "File storage is not configured. Upload as base64 instead."
                ));
            }

            String key = storageService.uploadFile(file, folder);
            // Return a backend URL that will redirect to a presigned URL
            String proxyUrl = "/api/files/" + key;
            return ResponseEntity.ok(Map.of("url", proxyUrl));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "error", "Upload failed: " + e.getMessage()
            ));
        }
    }

    /**
     * Redirect to a presigned URL for the requested file.
     * Free bucket egress — file is served directly from Railway bucket.
     */
    @GetMapping("/files/**")
    public ResponseEntity<Void> serveFile(jakarta.servlet.http.HttpServletRequest request) {
        try {
            String fullPath = request.getRequestURI();
            String key = fullPath.substring(fullPath.indexOf("/api/files/") + "/api/files/".length());

            if (key.isBlank()) {
                return ResponseEntity.badRequest().build();
            }

            String presignedUrl = storageService.getPresignedUrl(key);

            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(presignedUrl))
                    .build();
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
}
