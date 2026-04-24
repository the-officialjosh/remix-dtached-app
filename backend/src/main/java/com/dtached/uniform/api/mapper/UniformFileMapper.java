package com.dtached.uniform.api.mapper;

import com.dtached.media.application.service.StorageService;
import com.dtached.uniform.api.dto.response.UniformRequestResponse.FileResponse;
import com.dtached.uniform.domain.entity.UniformRequestFile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class UniformFileMapper {

    private final StorageService storage;

    public FileResponse toResponse(UniformRequestFile f) {
        return new FileResponse(
                f.getId(),
                f.getKind(),
                f.getOriginalFilename(),
                f.getSizeBytes(),
                presign(f.getStorageKey()));
    }

    private String presign(String key) {
        try {
            return storage.getPresignedUrl(key);
        } catch (IllegalStateException e) {
            log.debug("Storage not configured; returning null downloadUrl for key {}", key);
            return null;
        }
    }
}
