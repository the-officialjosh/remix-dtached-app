package com.dtached.controller;

import com.dtached.dto.MediaDTO;
import com.dtached.mapper.MediaMapper;
import com.dtached.model.Media;
import com.dtached.repository.MediaRepository;
import com.dtached.service.StorageService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Status-code regression tests for AdminMediaController — pinning the 201/204
 * codes standardised in PR #457.
 */
@ExtendWith(MockitoExtension.class)
class AdminMediaControllerTest {

    private MockMvc mockMvc;

    @Mock private StorageService storageService;
    @Mock private MediaRepository mediaRepository;
    @Mock private MediaMapper mediaMapper;
    @Mock private EntityManager entityManager;
    @InjectMocks private AdminMediaController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
    }

    // ── DELETE /api/admin/media/{id} → 204 NO_CONTENT ──

    @Test
    void deleteMedia_shouldReturn204() throws Exception {
        Media media = new Media();
        media.setId(1L);
        media.setUrl("/api/files/media/test.jpg");

        when(mediaRepository.findById(1L)).thenReturn(Optional.of(media));
        doNothing().when(storageService).deleteFile("media/test.jpg");
        doNothing().when(mediaRepository).delete(media);

        mockMvc.perform(delete("/api/admin/media/1"))
                .andExpect(status().isNoContent());

        verify(mediaRepository).delete(media);
    }

    @Test
    void deleteMedia_notFound_shouldReturn404() throws Exception {
        when(mediaRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/api/admin/media/99"))
                .andExpect(status().isNotFound());
    }

    // ── POST /api/admin/media/bulk-upload → 201 (all success) ──

    @Test
    void bulkUpload_allSucceed_shouldReturn201() throws Exception {
        when(storageService.isEnabled()).thenReturn(true);
        when(storageService.uploadFile(any(), eq("media"))).thenReturn("media/photo.jpg");

        Media savedMedia = new Media();
        savedMedia.setId(10L);
        MediaDTO dto = MediaDTO.builder().id(10L).build();

        when(mediaRepository.save(any())).thenReturn(savedMedia);
        when(mediaMapper.toDTO(savedMedia)).thenReturn(dto);

        MockMultipartFile file = new MockMultipartFile(
                "files", "photo.jpg", "image/jpeg", "fake-image-bytes".getBytes());

        mockMvc.perform(multipart("/api/admin/media/bulk-upload").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errorCount").value(0));
    }

    // ── POST /api/admin/media/bulk-upload → 207 (partial success) ──

    @Test
    void bulkUpload_partialFailure_shouldReturn207() throws Exception {
        when(storageService.isEnabled()).thenReturn(true);
        // First file succeeds, second throws
        when(storageService.uploadFile(any(), eq("media")))
                .thenReturn("media/good.jpg")
                .thenThrow(new RuntimeException("S3 error"));

        Media savedMedia = new Media();
        savedMedia.setId(11L);
        MediaDTO dto = MediaDTO.builder().id(11L).build();
        when(mediaRepository.save(any())).thenReturn(savedMedia);
        when(mediaMapper.toDTO(savedMedia)).thenReturn(dto);

        MockMultipartFile file1 = new MockMultipartFile(
                "files", "good.jpg", "image/jpeg", "bytes1".getBytes());
        MockMultipartFile file2 = new MockMultipartFile(
                "files", "bad.jpg", "image/jpeg", "bytes2".getBytes());

        mockMvc.perform(multipart("/api/admin/media/bulk-upload").file(file1).file(file2))
                .andExpect(status().is(207))
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errorCount").value(1));
    }
}
