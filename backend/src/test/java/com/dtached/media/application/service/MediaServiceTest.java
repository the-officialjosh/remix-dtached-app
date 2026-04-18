package com.dtached.media.application.service;

import com.dtached.media.api.response.MediaDTO;
import com.dtached.media.infrastructure.mapper.MediaMapper;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.infrastructure.repository.MediaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MediaServiceTest {

    @Mock private MediaRepository mediaRepository;
    @Mock private MediaMapper mediaMapper;
    @InjectMocks private MediaService mediaService;

    @Test
    void getByPlayerId_shouldMapAndReturn() {
        Media media = Media.builder().id(1L).build();
        MediaDTO dto = MediaDTO.builder().id(1L).build();
        when(mediaRepository.findByPlayerId(10L)).thenReturn(List.of(media));
        when(mediaMapper.toDTOList(List.of(media))).thenReturn(List.of(dto));

        List<MediaDTO> result = mediaService.getByPlayerId(10L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getId());
    }

    @Test
    void getByTeamId_shouldMapAndReturn() {
        Media media = Media.builder().id(2L).build();
        MediaDTO dto = MediaDTO.builder().id(2L).build();
        when(mediaRepository.findByTeamId(20L)).thenReturn(List.of(media));
        when(mediaMapper.toDTOList(List.of(media))).thenReturn(List.of(dto));

        List<MediaDTO> result = mediaService.getByTeamId(20L);

        assertEquals(1, result.size());
    }

    @Test
    void getByPlayerId_shouldReturnEmptyForNoMedia() {
        when(mediaRepository.findByPlayerId(99L)).thenReturn(List.of());
        when(mediaMapper.toDTOList(List.of())).thenReturn(List.of());

        assertTrue(mediaService.getByPlayerId(99L).isEmpty());
    }
}
