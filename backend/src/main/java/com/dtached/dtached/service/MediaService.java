package com.dtached.dtached.service;

import com.dtached.dtached.dto.EventGalleryDTO;
import com.dtached.dtached.dto.MediaDTO;
import com.dtached.dtached.mapper.MediaMapper;
import com.dtached.dtached.model.Media;
import com.dtached.dtached.repository.MediaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MediaService {

    private final MediaRepository mediaRepository;
    private final MediaMapper mediaMapper;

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
}
