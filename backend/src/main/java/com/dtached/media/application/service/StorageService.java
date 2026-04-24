package com.dtached.media.application.service;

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
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
    private S3Presigner presigner;
    private boolean enabled = false;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif"
    );
    private static final long MAX_SIZE = 10 * 1024 * 1024; // 10MB
    private static final Duration PRESIGN_DURATION = Duration.ofDays(7);

    private static final Set<String> ALLOWED_DESIGN_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif",
            "image/svg+xml",
            "application/pdf",
            "application/postscript",              // .ai / .eps
            "application/vnd.adobe.photoshop"      // .psd
    );
    private static final long MAX_DESIGN_SIZE = 50L * 1024 * 1024; // 50 MB

    @PostConstruct
    public void init() {
        if (bucketName == null || bucketName.isBlank() || endpoint == null || endpoint.isBlank()) {
            log.warn("Storage bucket not configured — file uploads will fall back to base64 in DB");
            return;
        }

        var creds = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(accessKey, secretKey)
        );
        URI endpointUri = URI.create(endpoint);
        Region awsRegion = Region.of(region);

        this.s3 = S3Client.builder()
                .endpointOverride(endpointUri)
                .region(awsRegion)
                .credentialsProvider(creds)
                .build();

        this.presigner = S3Presigner.builder()
                .endpointOverride(endpointUri)
                .region(awsRegion)
                .credentialsProvider(creds)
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

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("File type not allowed. Only JPEG, PNG, WEBP, GIF accepted.");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new IllegalArgumentException("File too large. Maximum 10MB allowed.");
        }

        // Validate magic bytes (first 4-8 bytes of file content)
        byte[] header = new byte[8];
        try (InputStream is = file.getInputStream()) {
            is.read(header);
        }
        String hex = bytesToHex(header);
        boolean validImage = hex.startsWith("FFD8FF")       // JPEG
                || hex.startsWith("89504E47")  // PNG
                || hex.startsWith("47494638")  // GIF
                || hex.startsWith("52494646"); // WEBP (RIFF header)
        if (!validImage) {
            throw new IllegalArgumentException("File content does not match a valid image format");
        }

        String ext = switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "image/gif" -> ".gif";
            default -> ".bin";
        };
        String key = folder + "/" + UUID.randomUUID() + ext;

        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .build();

        s3.putObject(putRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        return key;
    }

    /**
     * Upload a design asset (uniform request logos, design references) to
     * the bucket. Accepts the broader {@link #ALLOWED_DESIGN_TYPES} set
     * (images + PDF / SVG / AI / PSD) and enforces the 50 MB
     * {@link #MAX_DESIGN_SIZE} cap. Magic-byte validation is skipped for
     * the non-image subtypes because browsers set the content type from
     * the file's native metadata for these formats; the size + MIME gate
     * above is the enforcement point.
     *
     * @return the S3 object key
     */
    public String uploadDesignFile(MultipartFile file, String folder) throws IOException {
        if (!enabled) {
            throw new IllegalStateException("Storage bucket is not configured");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_DESIGN_TYPES.contains(contentType)) {
            throw new IllegalArgumentException(
                    "File type not allowed. Accepted: JPEG/PNG/WEBP/GIF/SVG/PDF/AI/PSD.");
        }
        if (file.getSize() > MAX_DESIGN_SIZE) {
            throw new IllegalArgumentException("File too large. Maximum 50MB allowed.");
        }

        String ext = switch (contentType) {
            case "image/jpeg"                     -> ".jpg";
            case "image/png"                      -> ".png";
            case "image/webp"                     -> ".webp";
            case "image/gif"                      -> ".gif";
            case "image/svg+xml"                  -> ".svg";
            case "application/pdf"                -> ".pdf";
            case "application/postscript"         -> ".ai";
            case "application/vnd.adobe.photoshop" -> ".psd";
            default                               -> ".bin";
        };
        String key = folder + "/" + UUID.randomUUID() + ext;

        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .build();

        s3.putObject(putRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        return key;
    }

    /**
     * Generate a presigned URL for reading a file from the bucket.
     * Valid for 7 days. Free egress — served directly from bucket.
     */
    public String getPresignedUrl(String key) {
        if (!enabled) {
            throw new IllegalStateException("Storage bucket is not configured");
        }

        PresignedGetObjectRequest presigned = presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                        .signatureDuration(PRESIGN_DURATION)
                        .getObjectRequest(GetObjectRequest.builder()
                                .bucket(bucketName)
                                .key(key)
                                .build())
                        .build()
        );

        return presigned.url().toString();
    }

    /**
     * Stream an object's bytes directly from the bucket.
     *
     * Used by {@code UploadController.serveFile} to proxy bytes through our
     * backend instead of redirecting to a presigned bucket URL. The redirect
     * flow breaks CORS-enforced image loads (`crossOrigin="anonymous"`) in
     * the browser because Railway Bucket doesn't send
     * `Access-Control-Allow-Origin` on presigned GET responses. Proxying
     * through `/api/files/**` keeps the response on our own origin, where
     * {@link com.dtached.config.CorsConfig} already handles CORS headers.
     *
     * The returned {@link ResponseInputStream} MUST be closed by the caller
     * (try-with-resources or after writing to the servlet response).
     */
    public ResponseInputStream<GetObjectResponse> getObjectStream(String key) {
        if (!enabled) {
            throw new IllegalStateException("Storage bucket is not configured");
        }
        return s3.getObject(GetObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build());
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

    /**
     * List all object keys in the bucket.
     */
    public List<String> listAllKeys() {
        if (!enabled) return List.of();

        List<String> keys = new ArrayList<>();
        String continuationToken = null;

        do {
            var reqBuilder = ListObjectsV2Request.builder().bucket(bucketName);
            if (continuationToken != null) {
                reqBuilder.continuationToken(continuationToken);
            }
            var response = s3.listObjectsV2(reqBuilder.build());
            for (S3Object obj : response.contents()) {
                keys.add(obj.key());
            }
            continuationToken = response.isTruncated() ? response.nextContinuationToken() : null;
        } while (continuationToken != null);

        return keys;
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02X", b));
        return sb.toString();
    }

    /**
     * Upload a design asset (logo, reference image). Accepts PDF + PSD + AI + SVG
     * in addition to raster images. Max 50 MB.
     */
    public String putDesignUpload(MultipartFile file, String keyPrefix) throws IOException {
        if (!enabled) {
            throw new IllegalStateException("Storage not configured");
        }
        if (file.getSize() > MAX_DESIGN_SIZE) {
            throw new IllegalArgumentException("File exceeds 50 MB limit");
        }
        String ct = file.getContentType();
        if (ct == null || !ALLOWED_DESIGN_TYPES.contains(ct)) {
            throw new IllegalArgumentException("Unsupported MIME type: " + ct);
        }
        String key = keyPrefix.replaceAll("/+$", "") + "/" + UUID.randomUUID()
                + "-" + sanitizeFilename(file.getOriginalFilename());
        s3.putObject(PutObjectRequest.builder()
                        .bucket(bucketName).key(key).contentType(ct).build(),
                RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        return key;
    }

    private String sanitizeFilename(String name) {
        if (name == null) return "upload";
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
