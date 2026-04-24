package com.dtached.uniform.application.service;

import com.dtached.media.application.service.StorageService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestFile;
import com.dtached.uniform.domain.enums.UniformFileKind;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestFileRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * File attachment lifecycle for uniform requests — kept separate from
 * {@link UniformRequestService} so the field-heavy request-CRUD service
 * doesn't also take on S3 plumbing concerns.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class UniformFileService {

    private final UniformRequestRepository requestRepo;
    private final UniformRequestFileRepository fileRepo;
    private final StorageService storage;

    /**
     * Attach a file to a DRAFT uniform request. LOGO is single-valued —
     * any existing LOGO is replaced (old S3 object + DB row removed).
     * DESIGN_REFERENCE is multi-valued and appends.
     */
    @Transactional
    public UniformRequestFile attachFile(Long requestId, MultipartFile file, UniformFileKind kind)
            throws IOException {
        UniformRequest req = requestRepo.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("UniformRequest not found: " + requestId));
        if (req.getStatus() != UniformRequestStatus.DRAFT) {
            throw new IllegalStateException("Can only attach files to DRAFT requests; current status: " + req.getStatus());
        }

        if (kind == UniformFileKind.LOGO) {
            List<UniformRequestFile> existing = fileRepo.findByUniformRequestIdAndKind(requestId, UniformFileKind.LOGO);
            for (UniformRequestFile old : existing) {
                storage.deleteFile(old.getStorageKey());
                fileRepo.delete(old);
            }
        }

        String folder = "uniform-requests/" + requestId + "/" + kind.name().toLowerCase();
        String storageKey = storage.uploadDesignFile(file, folder);

        UniformRequestFile saved = fileRepo.save(UniformRequestFile.builder()
                .uniformRequest(req)
                .kind(kind)
                .storageKey(storageKey)
                .originalFilename(file.getOriginalFilename())
                .sizeBytes(file.getSize())
                .mimeType(file.getContentType())
                .build());
        log.info("Attached {} file {} to uniform request {}", kind, saved.getId(), requestId);
        return saved;
    }

    /**
     * Remove a file from a DRAFT uniform request. 404s if the file is
     * not attached to that request, preventing an attacker from deleting
     * another team's files via ID guessing.
     */
    @Transactional
    public void removeFile(Long requestId, Long fileId) {
        UniformRequest req = requestRepo.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("UniformRequest not found: " + requestId));
        if (req.getStatus() != UniformRequestStatus.DRAFT) {
            throw new IllegalStateException("Can only remove files from DRAFT requests; current status: " + req.getStatus());
        }
        UniformRequestFile f = fileRepo.findById(fileId)
                .orElseThrow(() -> new EntityNotFoundException("File not found: " + fileId));
        if (f.getUniformRequest() == null || !requestId.equals(f.getUniformRequest().getId())) {
            throw new EntityNotFoundException("File not found: " + fileId);
        }
        storage.deleteFile(f.getStorageKey());
        fileRepo.delete(f);
        log.info("Removed file {} from uniform request {}", fileId, requestId);
    }
}
