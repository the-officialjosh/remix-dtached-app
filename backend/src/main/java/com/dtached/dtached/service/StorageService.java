package com.dtached.dtached.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
public class StorageService {

    @Value("${storage.bucket-name:}")
    private String bucketName;

    @Value("${storage.endpoint:}")
    private String endpoint;

    @Value("${storage.access-key:}")
    private String accessKey;

    @Value("${storage.secret-key:}")
    private String secretKey;

    @Value("${storage.region:us-east-1}")
    private String region;

    private S3Client s3;
    private boolean enabled = false;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif"
    );
    private static final long MAX_SIZE = 5 * 1024 * 1024; // 5MB

    @PostConstruct
    public void init() {
        if (bucketName == null || bucketName.isBlank() || endpoint == null || endpoint.isBlank()) {
            log.warn("Storage bucket not configured — file uploads will fall back to base64 in DB");
            return;
        }

        this.s3 = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)
                ))
                .build();
        this.enabled = true;
        log.info("Storage bucket '{}' configured at {}", bucketName, endpoint);
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Upload a file to the bucket.
     * @return The S3 object key (e.g. "photos/uuid.jpg")
     */
    public String uploadFile(MultipartFile file, String folder) throws IOException {
        if (!enabled) {
            throw new IllegalStateException("Storage bucket is not configured");
        }

        // Validate
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("File type not allowed. Only JPEG, PNG, WEBP, GIF accepted.");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new IllegalArgumentException("File too large. Maximum 5MB allowed.");
        }

        // Generate unique key
        String ext = switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "image/gif" -> ".gif";
            default -> ".bin";
        };
        String key = folder + "/" + UUID.randomUUID() + ext;

        // Upload
        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .build();

        s3.putObject(putRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));

        // Return just the key — the controller builds the proxy URL
        return key;
    }

    /**
     * Get a file from the bucket as a stream.
     */
    public FileDownload getFile(String key) {
        if (!enabled) {
            throw new IllegalStateException("Storage bucket is not configured");
        }

        ResponseInputStream<GetObjectResponse> response = s3.getObject(
                GetObjectRequest.builder()
                        .bucket(bucketName)
                        .key(key)
                        .build()
        );

        GetObjectResponse metadata = response.response();
        return new FileDownload(
                response,
                metadata.contentType(),
                metadata.contentLength()
        );
    }

    /**
     * Delete a file from the bucket by its key.
     */
    public void deleteFile(String key) {
        if (!enabled || key == null) return;

        try {
            s3.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build());
        } catch (Exception e) {
            log.warn("Failed to delete file '{}': {}", key, e.getMessage());
        }
    }

    public record FileDownload(InputStream stream, String contentType, long contentLength) {}
}
