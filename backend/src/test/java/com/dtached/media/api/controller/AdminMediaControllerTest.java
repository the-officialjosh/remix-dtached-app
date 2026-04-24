package com.dtached.media.api.controller;

import com.dtached.media.api.response.MediaDTO;
import com.dtached.media.application.service.MediaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Status-code regression tests for AdminMediaController — pinning the 201/204
 * codes standardised in PR #457. Updated for service-layer delegation (Wave 3A-1).
 * Extended for visibility publish/unpublish endpoints (issue #794).
 */
@ExtendWith(MockitoExtension.class)
class AdminMediaControllerTest {

    private MockMvc mockMvc;

    @Mock private MediaService mediaService;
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
        when(mediaService.deleteMedia(1L)).thenReturn(true);

        mockMvc.perform(delete("/api/admin/media/1"))
                .andExpect(status().isNoContent());

        verify(mediaService).deleteMedia(1L);
    }

    @Test
    void deleteMedia_notFound_shouldReturn404() throws Exception {
        when(mediaService.deleteMedia(99L)).thenReturn(false);

        mockMvc.perform(delete("/api/admin/media/99"))
                .andExpect(status().isNotFound());
    }

    // ── POST /api/admin/media/bulk-upload → 201 (all success) ──

    @Test
    void bulkUpload_allSucceed_shouldReturn201() throws Exception {
        when(mediaService.isStorageEnabled()).thenReturn(true);
        when(mediaService.findEventForUpload(null)).thenReturn(null);

        MediaDTO dto = MediaDTO.builder().id(10L).build();
        when(mediaService.uploadMedia(any(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(dto);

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
        when(mediaService.isStorageEnabled()).thenReturn(true);
        when(mediaService.findEventForUpload(null)).thenReturn(null);

        MediaDTO dto = MediaDTO.builder().id(11L).build();
        when(mediaService.uploadMedia(any(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(dto)
                .thenThrow(new RuntimeException("S3 error"));

        MockMultipartFile file1 = new MockMultipartFile(
                "files", "good.jpg", "image/jpeg", "bytes1".getBytes());
        MockMultipartFile file2 = new MockMultipartFile(
                "files", "bad.jpg", "image/jpeg", "bytes2".getBytes());

        mockMvc.perform(multipart("/api/admin/media/bulk-upload").file(file1).file(file2))
                .andExpect(status().is(207))
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errorCount").value(1));
    }

    // ── PUT /api/admin/media/{id}/publish → 200 ──

    @Test
    void publishMedia_shouldReturn200WithDTO() throws Exception {
        MediaDTO dto = MediaDTO.builder().id(5L).visibility("PUBLIC").build();
        when(mediaService.publishMedia(5L)).thenReturn(dto);

        mockMvc.perform(put("/api/admin/media/5/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.visibility").value("PUBLIC"));

        verify(mediaService).publishMedia(5L);
    }

    @Test
    void publishMedia_notFound_shouldReturn404() throws Exception {
        when(mediaService.publishMedia(999L)).thenThrow(new IllegalArgumentException("Media not found: 999"));

        mockMvc.perform(put("/api/admin/media/999/publish"))
                .andExpect(status().isNotFound());
    }

    // ── PUT /api/admin/media/{id}/unpublish → 200 ──

    @Test
    void unpublishMedia_shouldReturn200WithDTO() throws Exception {
        MediaDTO dto = MediaDTO.builder().id(6L).visibility("DRAFT").build();
        when(mediaService.unpublishMedia(6L)).thenReturn(dto);

        mockMvc.perform(put("/api/admin/media/6/unpublish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.visibility").value("DRAFT"));

        verify(mediaService).unpublishMedia(6L);
    }

    @Test
    void unpublishMedia_notFound_shouldReturn404() throws Exception {
        when(mediaService.unpublishMedia(999L)).thenThrow(new IllegalArgumentException("Media not found: 999"));

        mockMvc.perform(put("/api/admin/media/999/unpublish"))
                .andExpect(status().isNotFound());
    }
}
