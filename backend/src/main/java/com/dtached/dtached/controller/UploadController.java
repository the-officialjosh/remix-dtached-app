package com.dtached.dtached.controller;

import com.dtached.dtached.service.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/uploads")
@RequiredArgsConstructor
public class UploadController {

    private final StorageService storageService;

    /**
     * Upload an image file to Railway Bucket storage.
     * Returns the public URL of the uploaded image.
     */
    @PostMapping("/image")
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

            String url = storageService.uploadFile(file, folder);
            return ResponseEntity.ok(Map.of("url", url));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "error", "Upload failed: " + e.getMessage()
            ));
        }
    }
}
