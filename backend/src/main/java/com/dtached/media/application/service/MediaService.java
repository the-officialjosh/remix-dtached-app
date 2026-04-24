package com.dtached.media.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.media.api.response.EventGalleryDTO;
import com.dtached.media.api.response.MediaDTO;
import com.dtached.media.domain.entity.MediaVisibility;
import com.dtached.media.infrastructure.mapper.MediaMapper;
import com.dtached.media.domain.entity.Media;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.media.infrastructure.repository.MediaRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.dtached.team.application.service.StaffService;

@Service
@RequiredArgsConstructor
@Slf4j
public class MediaService {

    private final MediaRepository mediaRepository;
    private final MediaMapper mediaMapper;
    private final StorageService storageService;
    private final EntityManager entityManager;
    private final AuditService auditService;

    public List<MediaDTO> getByPlayerId(Long playerId) {
        return mediaMapper.toDTOList(mediaRepository.findByPlayerId(playerId));
    }

    public List<MediaDTO> getByTeamId(Long teamId) {
        return mediaMapper.toDTOList(mediaRepository.findByTeamId(teamId));
    }

    public List<MediaDTO> getByEventId(Long eventId) {
        return mediaMapper.toDTOList(mediaRepository.findByEventId(eventId));
    }

    /**
     * Return all media grouped by event, ordered by most recent upload first.
     * Media without an event is grouped under eventId=null.
     */
    public List<EventGalleryDTO> getGalleryGroupedByEvent() {
        List<Media> all = mediaRepository.findAllByOrderByUploadedAtDesc();

        // Group by event id (null key = unlinked media)
        Map<Long, List<Media>> grouped = new LinkedHashMap<>();
        for (Media m : all) {
            Long eid = m.getEvent() != null ? m.getEvent().getId() : null;
            grouped.computeIfAbsent(eid, k -> new ArrayList<>()).add(m);
        }

        List<EventGalleryDTO> result = new ArrayList<>();
        for (var entry : grouped.entrySet()) {
            List<Media> photos = entry.getValue();
            Media sample = photos.stream()
                    .filter(m -> m.getEvent() != null)
                    .findFirst()
                    .orElse(null);

            result.add(EventGalleryDTO.builder()
                    .eventId(entry.getKey())
                    .eventName(sample != null ? sample.getEvent().getName() : null)
                    .eventBannerUrl(sample != null ? sample.getEvent().getBannerUrl() : null)
                    .mediaCount(photos.size())
                    .photos(mediaMapper.toDTOList(photos))
                    .build());
        }
        return result;
    }

    // ─── Admin operations ───

    /**
     * Returns true if cloud storage is enabled.
     */
    public boolean isStorageEnabled() {
        return storageService.isEnabled();
    }

    /**
     * Look up an event by ID for media upload association.
     * Returns null if eventId is null.
     *
     * @throws IllegalArgumentException if the event is not found
     */
    public TournamentEvent findEventForUpload(Long eventId) {
        if (eventId == null) return null;
        TournamentEvent event = entityManager.find(TournamentEvent.class, eventId);
        if (event == null) {
            throw new IllegalArgumentException("Event not found with id: " + eventId);
        }
        return event;
    }

    /**
     * Upload a single file to cloud storage, persist a Media record, and return its DTO.
     *
     * @throws java.io.IOException if the underlying storage service encounters an I/O error
     */
    @Transactional
    public MediaDTO uploadMedia(MultipartFile file, TournamentEvent event,
                                String caption, String album, String tags) throws java.io.IOException {
        String key = storageService.uploadFile(file, "media");
        String proxyUrl = "/api/files/" + key;

        Media media = Media.builder()
                .url(proxyUrl)
                .type("photo")
                .event(event)
                .caption(caption)
                .album(album)
                .tags(tags)
                .uploadedAt(LocalDateTime.now())
                .build();

        media = mediaRepository.save(media);
        return mediaMapper.toDTO(media);
    }

    /**
     * List all media for admin view, optionally filtered by event.
     */
    public List<MediaDTO> listAdminMedia(Long eventId) {
        List<Media> mediaList = (eventId != null)
                ? mediaRepository.findByEventId(eventId)
                : mediaRepository.findAllByOrderByUploadedAtDesc();
        return mediaMapper.toDTOList(mediaList);
    }

    /**
     * Staff-side upload: persist a Media record from a pre-resolved URL and
     * already-loaded associations. Entity lookups are done by the caller
     * (see {@link StaffService#uploadMedia}) — this method only owns the
     * Media creation + mapping and stays out of Player/Team/Event repos.
     *
     * <p>Raw {@code Map<String, Object>} preserved to avoid changing the
     * existing /api/staff/media request shape (issue #530 acceptance).
     */
    @Transactional
    public MediaDTO createFromUrl(User uploader, Player player, Team team,
                                   TournamentEvent event, Map<String, Object> data) {
        Media.MediaBuilder builder = Media.builder()
                .url((String) data.get("url"))
                .type(data.getOrDefault("type", "photo").toString())
                .isPremium(Boolean.valueOf(data.getOrDefault("isPremium", false).toString()))
                .uploadedBy(uploader);

        if (player != null) builder.player(player);
        if (team != null) builder.team(team);
        if (event != null) builder.event(event);
        if (data.containsKey("caption")) builder.caption((String) data.get("caption"));
        if (data.containsKey("album")) builder.album((String) data.get("album"));
        if (data.containsKey("tags")) builder.tags((String) data.get("tags"));

        Media media = mediaRepository.save(builder.build());
        return mediaMapper.toDTO(media);
    }

    /**
     * Publish a media record — sets visibility=PUBLIC and records publishedAt.
     * Idempotent: calling on an already-PUBLIC record returns the current DTO.
     *
     * @return updated MediaDTO
     * @throws IllegalArgumentException if the media record does not exist
     */
    @Transactional
    public MediaDTO publishMedia(Long mediaId) {
        Media media = mediaRepository.findById(mediaId)
                .orElseThrow(() -> new IllegalArgumentException("Media not found: " + mediaId));

        if (media.getVisibility() != MediaVisibility.PUBLIC) {
            media.setVisibility(MediaVisibility.PUBLIC);
            media.setPublishedAt(LocalDateTime.now());
            media = mediaRepository.save(media);

            try {
                auditService.logAction("MEDIA", mediaId, "PUBLISH", null, null,
                        "Media #" + mediaId + " published");
            } catch (Exception e) {
                log.warn("Audit log failed for PUBLISH media #{}: {}", mediaId, e.getMessage());
            }
        }

        return mediaMapper.toDTO(media);
    }

    /**
     * Unpublish a media record — resets visibility to DRAFT and clears publishedAt.
     * Idempotent when already DRAFT.
     *
     * @return updated MediaDTO
     * @throws IllegalArgumentException if the media record does not exist
     */
    @Transactional
    public MediaDTO unpublishMedia(Long mediaId) {
        Media media = mediaRepository.findById(mediaId)
                .orElseThrow(() -> new IllegalArgumentException("Media not found: " + mediaId));

        if (media.getVisibility() != MediaVisibility.DRAFT) {
            media.setVisibility(MediaVisibility.DRAFT);
            media.setPublishedAt(null);
            media = mediaRepository.save(media);

            try {
                auditService.logAction("MEDIA", mediaId, "UNPUBLISH", null, null,
                        "Media #" + mediaId + " unpublished");
            } catch (Exception e) {
                log.warn("Audit log failed for UNPUBLISH media #{}: {}", mediaId, e.getMessage());
            }
        }

        return mediaMapper.toDTO(media);
    }

    /**
     * Delete a media record and its associated S3 file.
     * Returns true if found and deleted, false if not found.
     */
    @Transactional
    public boolean deleteMedia(Long id) {
        Media media = mediaRepository.findById(id).orElse(null);
        if (media == null) {
            return false;
        }
        String url = media.getUrl();
        if (url != null && url.startsWith("/api/files/")) {
            String s3Key = url.substring("/api/files/".length());
            storageService.deleteFile(s3Key);
        }
        mediaRepository.delete(media);
        return true;
    }
}
