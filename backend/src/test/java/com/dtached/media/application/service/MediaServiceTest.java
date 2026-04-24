package com.dtached.media.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.media.api.response.MediaDTO;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.MediaVisibility;
import com.dtached.media.infrastructure.mapper.MediaMapper;
import com.dtached.media.infrastructure.repository.MediaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MediaServiceTest {

    @Mock private MediaRepository mediaRepository;
    @Mock private MediaMapper mediaMapper;
    @Mock private AuditService auditService;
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

    // ─── Visibility: publish ─────────────────────────────────────────

    @Test
    void publishMedia_shouldSetPublicAndTimestamp() {
        Media media = Media.builder().id(10L).visibility(MediaVisibility.DRAFT).build();
        when(mediaRepository.findById(10L)).thenReturn(Optional.of(media));
        when(mediaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MediaDTO dto = MediaDTO.builder().id(10L).visibility("PUBLIC").build();
        when(mediaMapper.toDTO(any())).thenReturn(dto);

        MediaDTO result = mediaService.publishMedia(10L);

        assertEquals(MediaVisibility.PUBLIC, media.getVisibility());
        assertNotNull(media.getPublishedAt());
        assertEquals("PUBLIC", result.getVisibility());
        verify(auditService).logAction(eq("MEDIA"), eq(10L), eq("PUBLISH"), any(), any(), any());
    }

    @Test
    void publishMedia_idempotent_whenAlreadyPublic() {
        Media media = Media.builder().id(11L).visibility(MediaVisibility.PUBLIC).build();
        when(mediaRepository.findById(11L)).thenReturn(Optional.of(media));

        MediaDTO dto = MediaDTO.builder().id(11L).visibility("PUBLIC").build();
        when(mediaMapper.toDTO(media)).thenReturn(dto);

        mediaService.publishMedia(11L);

        // save() not called — already public
        verify(mediaRepository, never()).save(any());
        // audit not called — no state change
        verify(auditService, never()).logAction(any(), any(), any(), any(), any(), any());
    }

    @Test
    void publishMedia_notFound_throwsIllegalArgumentException() {
        when(mediaRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> mediaService.publishMedia(999L));
    }

    // ─── Visibility: unpublish ───────────────────────────────────────

    @Test
    void unpublishMedia_shouldResetToDraftAndClearTimestamp() {
        Media media = Media.builder().id(20L).visibility(MediaVisibility.PUBLIC).build();
        when(mediaRepository.findById(20L)).thenReturn(Optional.of(media));
        when(mediaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MediaDTO dto = MediaDTO.builder().id(20L).visibility("DRAFT").build();
        when(mediaMapper.toDTO(any())).thenReturn(dto);

        MediaDTO result = mediaService.unpublishMedia(20L);

        assertEquals(MediaVisibility.DRAFT, media.getVisibility());
        assertNull(media.getPublishedAt());
        assertEquals("DRAFT", result.getVisibility());
        verify(auditService).logAction(eq("MEDIA"), eq(20L), eq("UNPUBLISH"), any(), any(), any());
    }

    @Test
    void unpublishMedia_idempotent_whenAlreadyDraft() {
        Media media = Media.builder().id(21L).visibility(MediaVisibility.DRAFT).build();
        when(mediaRepository.findById(21L)).thenReturn(Optional.of(media));

        MediaDTO dto = MediaDTO.builder().id(21L).visibility("DRAFT").build();
        when(mediaMapper.toDTO(media)).thenReturn(dto);

        mediaService.unpublishMedia(21L);

        verify(mediaRepository, never()).save(any());
        verify(auditService, never()).logAction(any(), any(), any(), any(), any(), any());
    }
}
