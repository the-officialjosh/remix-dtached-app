# Media Upload Path Audit

**Issue:** #792 (Wave 3 G.1)
**Date:** 2026-04-24
**Scope:** All existing file upload endpoints, storage integration, permissions, and gaps. No new features added.

---

## 1. Upload Endpoint Catalog

| Method | Path | Auth | Description | Request shape |
|--------|------|------|-------------|---------------|
| `POST` | `/api/uploads/image` | `isAuthenticated()` | General-purpose single-image upload. Returns a proxy URL. | `multipart/form-data`: `file` (image), `folder` (string, default `"photos"`) |
| `POST` | `/api/admin/media/bulk-upload` | `hasRole('ADMIN')` | Bulk admin photo upload, optional event association. Partial-failure tolerant. | `multipart/form-data`: `files[]`, `eventId?`, `caption?`, `album?`, `tags?` |
| `POST` | `/api/staff/media` | `@staffPermissionEvaluator.isStaffOrAdmin(authentication)` | Staff records a pre-uploaded media URL, creates a `Media` DB row. No file bytes sent. | `application/json`: `UploadMediaRequest` (validated DTO) |
| `POST` | `/api/coach/uniform-requests/{id}/files` | `isAuthenticated()` + `requireHeadCoach(teamId)` | Attach a logo or design reference file to a DRAFT uniform request. | `multipart/form-data`: `file`, `kind` (`LOGO` \| `DESIGN_REFERENCE`) |

### Read / Serve endpoints

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/api/files/**` | `@PublicEndpoint` (no auth) | Proxies S3 object bytes through backend to preserve CORS headers on same origin |
| `GET` | `/api/media` | Public | List media by `player_id`, `team_id`, or `event_id` |
| `GET` | `/api/media/gallery` | Public | All media grouped by event, ordered by upload date |
| `GET` | `/api/admin/media` | `hasRole('ADMIN')` | Admin list, optionally filtered by `eventId` |

### Delete endpoints

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `DELETE` | `/api/admin/media/{id}` | `hasRole('ADMIN')` | Delete media row + its S3 object |
| `DELETE` | `/api/coach/uniform-requests/{id}/files/{fileId}` | `isAuthenticated()` + `requireHeadCoach(teamId)` | Remove file from DRAFT uniform request, deletes S3 object |

---

## 2. Media Entity — Columns & Soft-Delete Behavior

**Entity:** `com.dtached.media.domain.entity.Media`
**Table:** `media`
**Extends:** `BaseEntity` (provides `id BIGINT`, `created_at TIMESTAMP`)

| Column | Type | Nullable | Notes |
|--------|------|----------|-------|
| `id` | `BIGINT` | NO | PK, identity |
| `created_at` | `TIMESTAMP` | NO | Hibernate `@CreationTimestamp`, immutable |
| `uploaded_at` | `TIMESTAMP` | YES | Domain event timestamp — when the upload completed. Exposed as "uploaded" label in UI |
| `url` | `VARCHAR` | NO | Proxy URL: `/api/files/{key}` for S3 objects, or raw URL for staff-submitted records |
| `type` | `VARCHAR` | NO | Default `"photo"`. Staff path also accepts `"video"` |
| `is_premium` | `BOOLEAN` | NO | Default `false` |
| `player_id` | `BIGINT FK` | YES | `LAZY` |
| `team_id` | `BIGINT FK` | YES | `LAZY` |
| `event_id` | `BIGINT FK` | YES | `LAZY` |
| `uploaded_by` | `BIGINT FK → users` | YES | Set only by staff upload path (`createFromUrl`). Admin bulk-upload does NOT set this. |
| `caption` | `VARCHAR` | YES | Free text |
| `album` | `VARCHAR(200)` | YES | Grouping label |
| `tags` | `VARCHAR(500)` | YES | Comma-separated string |

**Soft-delete:** ABSENT on `Media`. The entity does not extend a soft-deletable base; `AuditService.softDelete` does not include `"media"` in its table whitelist. Admin delete is a hard `DELETE` from `media` table followed by S3 object deletion.

**UniformRequestFile entity:** `com.dtached.uniform.domain.entity.UniformRequestFile`
**Table:** `uniform_request_files`

| Column | Notes |
|--------|-------|
| `storage_key` | Raw S3 object key |
| `original_filename` | Stored as-is |
| `size_bytes` | Long |
| `mime_type` | String |
| `kind` | Enum `LOGO` \| `DESIGN_REFERENCE` |
| `uniform_request_id` | FK, NOT NULL |

**Soft-delete:** ABSENT on `UniformRequestFile`. Hard delete only.

---

## 3. Cloud Storage Integration

**Provider:** Railway Bucket (S3-compatible API)
**SDK:** AWS SDK v2 (`software.amazon.awssdk:s3`)
**Service:** `com.dtached.media.application.service.StorageService`

### Configuration

```yaml
storage:
  bucket-name: ${STORAGE_BUCKET_NAME:}
  endpoint:    ${STORAGE_ENDPOINT:}
  access-key:  ${STORAGE_ACCESS_KEY:}
  secret-key:  ${STORAGE_SECRET_KEY:}
  region:      ${STORAGE_REGION:us-east-1}
```

`StorageService` disables itself (`enabled = false`) if `bucket-name` or `endpoint` is blank. Controllers check `isEnabled()` and return HTTP 503 when storage is offline.

### URL scheme

- Upload → S3 key: `{folder}/{UUID}{ext}` (e.g. `photos/abc-123.jpg`)
- Stored URL in DB: `/api/files/{key}` (proxy path)
- Serve path: `GET /api/files/**` streams bytes through backend — keeps CORS headers on our origin, avoids CORS breakage on `crossOrigin="anonymous"` canvas draws

### Presigned URLs

`StorageService.getPresignedUrl(key)` generates 7-day presigned GET URLs. Currently used only by the uniform file endpoint (returns download URL in response body). Not used for `Media` entity serving (uses proxy stream instead).

### Orphan cleanup

`OrphanedFileCleanupJob` runs daily at 03:00 UTC. Collects all referenced S3 keys from:
- `users.photo_url`
- `players.photo_url`, `players.video_url`
- `teams.logo_url`, `teams.banner_url`
- `tournament_events.banner_url`
- `player_event_registrations.video_url`

Then deletes any bucket key not in that set.

**Gap:** The `media.url` column is NOT included in the orphan cleanup reference set. Photos uploaded via admin bulk-upload or general upload (`/api/uploads/image`) can be orphaned if their DB row is deleted before the cleanup job runs — but the inverse is also true: if a `media` row is deleted (hard delete via admin), the S3 object is deleted in `MediaService.deleteMedia` synchronously, so those are cleaned. The real risk is the other direction: `Media` rows referencing S3 keys that exist in the bucket are never added to `referencedKeys`, so any live `Media` record whose URL points to S3 would never protect its bucket key from deletion. In practice, admin photos go to `media/*` prefix and other entities go to `photos/`, `players/`, etc., so the cleanup currently deletes `media/*` keys after 24 hours unless coincidentally listed elsewhere. See Gap #1.

---

## 4. File Size Limits & MIME Type Restrictions

### Image uploads (`/api/uploads/image` and admin bulk-upload)

Enforced in `StorageService.uploadFile()`:

| Constraint | Value |
|------------|-------|
| Max size | 10 MB |
| Allowed MIME types | `image/jpeg`, `image/png`, `image/webp`, `image/gif` |
| Magic-byte validation | Yes — checks first 8 bytes: `FFD8FF` (JPEG), `89504E47` (PNG), `47494638` (GIF), `52494646` (WEBP RIFF header) |
| Spring multipart limit | `10MB` per file, `10MB` per request (docker + staging profiles) |

**Gap:** The default `application.yml` does not set `spring.servlet.multipart.max-file-size`. Only `application-docker.yml` and `application-staging.yml` set it to `10MB`. The dev profile likely uses Spring Boot's default (1MB). This means the 10 MB app-level limit in `StorageService` is not backed by Spring's own limit in dev, wasting processing on oversized uploads that will be rejected later. See Gap #2.

### Design / uniform uploads (`/api/coach/uniform-requests/{id}/files`)

Enforced in `StorageService.uploadDesignFile()` / `putDesignUpload()`:

| Constraint | Value |
|------------|-------|
| Max size | 50 MB |
| Allowed MIME types | `image/jpeg`, `image/png`, `image/webp`, `image/gif`, `image/svg+xml`, `application/pdf`, `application/postscript` (AI/EPS), `application/vnd.adobe.photoshop` (PSD) |
| Magic-byte validation | No — only image sub-types do magic-byte check in `uploadFile`. Design uploads skip it. |

**Note:** `StorageService` has two slightly divergent design-upload methods: `uploadDesignFile(file, folder)` and `putDesignUpload(file, keyPrefix)`. Both enforce the same MIME set and 50 MB cap, but `putDesignUpload` appends the sanitized original filename to the key (e.g. `uniform-requests/1/logo/uuid-logo.png`) while `uploadDesignFile` uses a pure UUID key. `UniformFileService` calls `uploadDesignFile` — `putDesignUpload` appears unused by the coach flow. See Gap #3.

### Staff media (`/api/staff/media`)

No file bytes involved — body is JSON with a `url` field. No size/MIME enforcement at this layer; the URL is trusted as-is from the caller.

---

## 5. Rate Limits

Enforced by `com.dtached.config.RateLimitFilter` (Bucket4j, per-IP, POST only):

| Path | Capacity | Window |
|------|----------|--------|
| `/api/uploads/image` | 10 requests | 60 seconds |

**Not rate-limited:** `/api/admin/media/bulk-upload`, `/api/coach/uniform-requests/{id}/files`. Admin bulk-upload is role-gated (ADMIN only), which provides implicit abuse protection. Uniform file upload is gated behind head-coach check per team.

---

## 6. Audit Logging

| Endpoint | Audit logged? | Details |
|----------|---------------|---------|
| `POST /api/uploads/image` | No | `UploadController` has no `AuditService` injection |
| `POST /api/admin/media/bulk-upload` | No | `AdminMediaController` has no `AuditService` injection |
| `DELETE /api/admin/media/{id}` | No | `MediaService.deleteMedia` performs hard delete with no audit record |
| `POST /api/staff/media` | No | `StaffController.uploadMedia` / `MediaService.createFromUrl` has no audit |
| `POST /api/coach/uniform-requests/{id}/files` | Partial — SLF4J only | `UniformFileService.attachFile` logs `log.info("Attached {} file {} to uniform request {}", ...)` via SLF4J. No `AuditLog` DB row. |
| `DELETE /api/coach/uniform-requests/{id}/files/{fileId}` | Partial — SLF4J only | `UniformFileService.removeFile` logs `log.info("Removed file {} from uniform request {}", ...)`. No `AuditLog` DB row. |

`AuditService.logAction` is available and used by several other domains (payments, membership, teams). None of the media upload paths call it.

---

## 7. Permissions Model Per Endpoint

| Endpoint | Mechanism | Who can call |
|----------|-----------|--------------|
| `POST /api/uploads/image` | `@PreAuthorize("isAuthenticated()")` on method | Any logged-in user |
| `GET /api/files/**` | `@PublicEndpoint` annotation | Anyone (unauthenticated) |
| `GET /api/media` | SecurityConfig: `permitAll()` | Anyone |
| `GET /api/media/gallery` | SecurityConfig: `permitAll()` | Anyone |
| `POST /api/admin/media/bulk-upload` | Class-level `@PreAuthorize("hasRole('ADMIN')")` + SecurityConfig `hasRole("ADMIN")` | ADMIN role only |
| `GET /api/admin/media` | Same class-level ADMIN guard | ADMIN role only |
| `DELETE /api/admin/media/{id}` | Same class-level ADMIN guard | ADMIN role only |
| `POST /api/staff/media` | `@staffPermissionEvaluator.isStaffOrAdmin(authentication)` on class | STAFF or ADMIN |
| `POST /api/coach/uniform-requests/{id}/files` | `isAuthenticated()` on class + `teamAuthHelper.requireHeadCoach(auth, teamId)` | Head coach of that team only |
| `DELETE /api/coach/uniform-requests/{id}/files/{fileId}` | Same | Head coach of that team only |

Double-enforcement is present on admin media (both `SecurityConfig` URL rule + class-level `@PreAuthorize`), which is correct and consistent with the codebase's defense-in-depth approach.

---

## 8. Reusable Patterns Worth Keeping

- **Dual MIME + magic-byte validation** in `StorageService.uploadFile`: checking content type string AND first-8-byte header prevents trivial extension-spoofing. Solid for general image uploads.
- **Proxy-stream serving** (`GET /api/files/**`) solves the CORS problem for canvas-based image loads (`crossOrigin="anonymous"`) elegantly without requiring bucket-level CORS config. The 1-hour `Cache-Control: public` header is appropriate for UUID-keyed immutable objects.
- **UUID-keyed object storage**: keys like `photos/{UUID}.jpg` are content-stable; re-uploading always writes a new key, so CDN/browser caches are never stale.
- **`isEnabled()` guard pattern**: every upload path checks `storageService.isEnabled()` before attempting I/O and returns 503 with a meaningful message, enabling graceful degradation.
- **`attachFile` LOGO deduplication**: `UniformFileService` replaces an existing LOGO (S3 delete + DB delete) before inserting the new one, preventing logo accumulation on the same request.
- **Partial-failure bulk response** (HTTP 207): `AdminMediaController.bulkUpload` returns per-file success/error detail rather than all-or-nothing, which is good UX for large photo uploads.

---

## 9. Gaps & Recommended Follow-ups

### Gap 1 — OrphanedFileCleanupJob excludes `media/*` keys (HIGH)
The cleanup job collects referenced keys from `users`, `players`, `teams`, `tournament_events`, and `player_event_registrations`, but does NOT query the `media` table. Any S3 key under the `media/` folder prefix (admin bulk upload writes to `"media"` folder) will be deleted by the job within 24 hours unless by coincidence it's also referenced from another entity.

Recommended fix (issue candidate): Add `mediaRepository.findAll().forEach(m -> extractKey(m.getUrl(), referencedKeys))` to `OrphanedFileCleanupJob`. Also add `uniform_request_files.storage_key` (those use `uniform-requests/` prefix, distinct enough that today's job won't touch them, but they should be listed explicitly for completeness).

### Gap 2 — Spring multipart limit absent in `application.yml` (LOW)
`spring.servlet.multipart.max-file-size` and `max-request-size` are only set in docker + staging profiles. Dev profile falls through to Spring Boot default (1 MB), creating a mismatch with the 10 MB app-level guard. The 10 MB limit in `StorageService` is still enforced, but Spring will reject the request before the service sees it in dev if someone uploads between 1–10 MB.

Recommended fix: Add to `application.yml`:
```yaml
spring:
  servlet:
    multipart:
      max-file-size: 10MB
      max-request-size: 50MB  # cover design file uploads
```

### Gap 3 — Duplicate design-upload method in `StorageService` (LOW)
`StorageService` has two near-identical methods: `uploadDesignFile(file, folder)` and `putDesignUpload(file, keyPrefix)`. The coach flow uses `uploadDesignFile`; `putDesignUpload` appears unreachable from any controller. Dead code risk.

Recommended fix: Audit callers, remove `putDesignUpload` if truly unused.

### Gap 4 — No audit log on any upload or delete (MEDIUM)
Zero upload or media-delete events are recorded in `audit_log`. Admin deletes a photo — no record. Staff submits a media URL — no record. This makes it impossible to trace "who uploaded/deleted what and when."

Recommended fix (future issue): Add `auditService.logAction("MEDIA", id, "UPLOAD", uploaderId, null, "...")` in `MediaService.uploadMedia` and `auditService.logAction("MEDIA", id, "DELETE", actorId, snapshot, "...")` in `MediaService.deleteMedia`. Best-effort (wrap in try/catch per CLAUDE.md convention).

### Gap 5 — `uploaded_by` not populated on admin bulk-upload (LOW)
`AdminMediaController` does not capture the authenticated admin's identity. `MediaService.uploadMedia` never sets `uploadedBy`. Staff upload path (`createFromUrl`) does set `uploadedBy`. As a result, admin-uploaded photos have no uploader attribution.

Recommended fix: Pass `Authentication` into `AdminMediaController.bulkUpload`, resolve the `User`, and thread it into `MediaService.uploadMedia`.

### Gap 6 — Staff media endpoint accepts arbitrary external URLs (LOW)
`POST /api/staff/media` body field `url` is `@NotBlank` validated but otherwise untrusted. Staff could submit any URL (including external URLs or non-S3 paths). There is no SSRF guard or allowlist for the host.

Recommended fix (future issue): Add a validator that restricts `url` to `/api/files/` prefix or the configured storage endpoint base URL.

### Gap 7 — No rate limit on admin bulk-upload (INFO)
`/api/admin/media/bulk-upload` is not in `RateLimitFilter`. Admin role gating provides sufficient protection for now, but a very large multi-file upload could exhaust memory/threads. Spring's multipart limit (10 MB per request in docker/staging) partially mitigates this.

---

## File References

- `backend/src/main/java/com/dtached/media/api/controller/UploadController.java`
- `backend/src/main/java/com/dtached/media/api/controller/AdminMediaController.java`
- `backend/src/main/java/com/dtached/media/api/controller/MediaController.java`
- `backend/src/main/java/com/dtached/media/application/service/MediaService.java`
- `backend/src/main/java/com/dtached/media/application/service/StorageService.java`
- `backend/src/main/java/com/dtached/media/domain/entity/Media.java`
- `backend/src/main/java/com/dtached/media/infrastructure/repository/MediaRepository.java`
- `backend/src/main/java/com/dtached/media/infrastructure/mapper/MediaMapper.java`
- `backend/src/main/java/com/dtached/media/api/response/MediaDTO.java`
- `backend/src/main/java/com/dtached/media/infrastructure/scheduled/OrphanedFileCleanupJob.java`
- `backend/src/main/java/com/dtached/uniform/api/controller/CoachUniformRequestController.java`
- `backend/src/main/java/com/dtached/uniform/application/service/UniformFileService.java`
- `backend/src/main/java/com/dtached/uniform/domain/entity/UniformRequestFile.java`
- `backend/src/main/java/com/dtached/uniform/domain/enums/UniformFileKind.java`
- `backend/src/main/java/com/dtached/team/api/controller/StaffController.java`
- `backend/src/main/java/com/dtached/team/api/request/UploadMediaRequest.java`
- `backend/src/main/java/com/dtached/config/RateLimitFilter.java`
- `backend/src/main/java/com/dtached/config/SecurityConfig.java`
- `backend/src/main/java/com/dtached/audit/application/service/AuditService.java`
- `backend/src/main/resources/application-docker.yml`
- `backend/src/main/resources/application-staging.yml`
- `frontend/src/components/admin/media/AdminMediaManager.tsx`
- `frontend/src/components/pages/MediaPage.tsx`
- `frontend/src/lib/api/media.ts`
- `frontend/src/lib/api/admin.ts`
- `frontend/src/lib/api/uniform.ts`
