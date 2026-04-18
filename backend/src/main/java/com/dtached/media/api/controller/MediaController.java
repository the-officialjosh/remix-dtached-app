package com.dtached.media.api.controller;

import com.dtached.media.api.response.EventGalleryDTO;
import com.dtached.media.api.response.MediaDTO;
import com.dtached.media.application.service.MediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MediaController {

    private final MediaService mediaService;

    @GetMapping("/media")
    public List<MediaDTO> getMedia(
            @RequestParam(required = false) Long player_id,
            @RequestParam(required = false) Long team_id,
            @RequestParam(required = false) Long event_id
    ) {
        if (player_id != null) return mediaService.getByPlayerId(player_id);
        if (team_id != null) return mediaService.getByTeamId(team_id);
        if (event_id != null) return mediaService.getByEventId(event_id);
        return Collections.emptyList();
    }

    @GetMapping("/media/gallery")
    public List<EventGalleryDTO> getGallery() {
        return mediaService.getGalleryGroupedByEvent();
    }
}
