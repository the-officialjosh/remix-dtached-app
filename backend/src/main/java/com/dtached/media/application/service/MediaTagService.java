package com.dtached.media.application.service;

import com.dtached.media.api.request.CreateMediaTagRequest;
import com.dtached.media.api.response.MediaTagResponse;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.MediaTag;
import com.dtached.media.domain.entity.MediaTagEntityType;
import com.dtached.media.infrastructure.repository.MediaRepository;
import com.dtached.media.infrastructure.repository.MediaTagRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CRUD + lookup surface for the polymorphic {@link MediaTag} association.
 *
 * <p>Creation is idempotent: re-tagging the same (media, entityType, entityId)
 * triple returns the existing row instead of throwing a unique-constraint
 * violation, because the admin UI fires "toggle" actions and a double-click
 * should be a no-op, not a 500.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MediaTagService {

    private final MediaTagRepository mediaTagRepository;
    private final MediaRepository mediaRepository;

    @Transactional
    public MediaTagResponse create(CreateMediaTagRequest request) {
        Media media = mediaRepository.findById(request.getMediaId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Media not found: " + request.getMediaId()));

        return mediaTagRepository
                .findByMedia_Id(media.getId()).stream()
                .filter(t -> t.getEntityType() == request.getEntityType()
                        && t.getEntityId().equals(request.getEntityId()))
                .findFirst()
                .map(this::toResponse)
                .orElseGet(() -> {
                    MediaTag saved = mediaTagRepository.save(MediaTag.builder()
                            .media(media)
                            .entityType(request.getEntityType())
                            .entityId(request.getEntityId())
                            .build());
                    return toResponse(saved);
                });
    }

    @Transactional
    public void delete(Long tagId) {
        if (!mediaTagRepository.existsById(tagId)) {
            throw new EntityNotFoundException("MediaTag not found: " + tagId);
        }
        mediaTagRepository.deleteById(tagId);
    }

    @Transactional(readOnly = true)
    public List<MediaTagResponse> listByMedia(Long mediaId) {
        return mediaTagRepository.findByMedia_Id(mediaId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MediaTagResponse> listByEntity(MediaTagEntityType type, Long entityId) {
        return mediaTagRepository.findByEntityTypeAndEntityId(type, entityId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Media> findMediaForEntity(MediaTagEntityType type, Long entityId) {
        return mediaTagRepository.findMediaByEntity(type, entityId);
    }

    private MediaTagResponse toResponse(MediaTag tag) {
        return MediaTagResponse.builder()
                .id(tag.getId())
                .mediaId(tag.getMedia().getId())
                .entityType(tag.getEntityType())
                .entityId(tag.getEntityId())
                .createdAt(tag.getCreatedAt())
                .build();
    }
}
