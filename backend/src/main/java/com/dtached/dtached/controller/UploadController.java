package com.dtached.dtached.controller;

import com.dtached.dtached.service.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UploadController {

    private final StorageService storageService;

    /**
     * Upload an image file to Railway Bucket storage.
     * Returns a proxy URL that serves the file through the backend.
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
            // Return a backend proxy URL instead of direct bucket URL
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
     * Serve a file from the bucket (proxy).
     * This is a public endpoint — images need to be loadable by browsers.
     */
    @GetMapping("/files/**")
    public ResponseEntity<byte[]> serveFile(jakarta.servlet.http.HttpServletRequest request) {
        try {
            // Extract the key from the URL path (everything after /api/files/)
            String fullPath = request.getRequestURI();
            String key = fullPath.substring(fullPath.indexOf("/api/files/") + "/api/files/".length());

            if (key.isBlank()) {
                return ResponseEntity.badRequest().build();
            }

            StorageService.FileDownload download = storageService.getFile(key);
            byte[] data = download.stream().readAllBytes();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, download.contentType())
                    .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic())
                    .body(data);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
}
