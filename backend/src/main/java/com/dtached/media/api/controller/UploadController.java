package com.dtached.media.api.controller;

import com.dtached.media.application.service.StorageService;
import com.dtached.shared.security.PublicEndpoint;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
public class UploadController {

    private final StorageService storageService;

    /**
     * Upload an image file to Railway Bucket storage.
     * Returns a proxy URL that, when accessed, redirects to a presigned bucket URL.
     */
    @PostMapping("/uploads/image")
    @PreAuthorize("isAuthenticated()")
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
     * Serve a file by streaming its bytes through the backend.
     *
     * Historically this endpoint returned a 302 redirect to a presigned Railway
     * Bucket URL — cheaper on egress, but broken for CORS-enforced image loads
     * because the bucket doesn't send `Access-Control-Allow-Origin` on GET
     * responses. `<img crossOrigin="anonymous">` (used by the 3D player card
     * to draw photos onto a WebGL-bound canvas without tainting it) fails
     * with "Origin null is not allowed" the moment the browser follows the
     * redirect off our origin.
     *
     * Streaming through the backend keeps the response on the same origin as
     * {@link com.dtached.config.CorsConfig}'s `/api/**` mapping, so CORS
     * headers are applied automatically. The trade-off is egress cost (bytes
     * now transit our backend), which is acceptable for player photos
     * (&lt;10 MB each, capped by {@code StorageService.MAX_SIZE}).
     */
    @GetMapping("/files/**")
    @PublicEndpoint(reason = "Streams publicly-readable player/team media through the backend to preserve CORS headers")
    public ResponseEntity<InputStreamResource> serveFile(jakarta.servlet.http.HttpServletRequest request) {
        String fullPath = request.getRequestURI();
        int idx = fullPath.indexOf("/api/files/");
        if (idx < 0) return ResponseEntity.badRequest().build();
        String key = fullPath.substring(idx + "/api/files/".length());
        if (key.isBlank()) return ResponseEntity.badRequest().build();

        try {
            ResponseInputStream<GetObjectResponse> stream = storageService.getObjectStream(key);
            GetObjectResponse meta = stream.response();

            MediaType contentType = meta.contentType() != null
                    ? MediaType.parseMediaType(meta.contentType())
                    : MediaType.APPLICATION_OCTET_STREAM;

            HttpHeaders headers = new HttpHeaders();
            // Browser cache is fine — keys are UUID-stable and updates write new keys.
            headers.setCacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic());
            if (meta.contentLength() != null) {
                headers.setContentLength(meta.contentLength());
            }

            return ResponseEntity.ok()
                    .contentType(contentType)
                    .headers(headers)
                    .body(new InputStreamResource(stream));
        } catch (Exception e) {
            log.warn("Failed to serve file '{}': {}", key, e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
}
