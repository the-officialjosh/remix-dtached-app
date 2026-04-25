package com.dtached.media.application.service;

import com.dtached.media.api.request.CreateMediaTagRequest;
import com.dtached.media.api.response.MediaTagResponse;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.MediaTag;
import com.dtached.media.domain.entity.MediaTagEntityType;
import com.dtached.media.infrastructure.repository.MediaRepository;
import com.dtached.media.infrastructure.repository.MediaTagRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MediaTagServiceTest {

    @Mock private MediaTagRepository mediaTagRepository;
    @Mock private MediaRepository mediaRepository;

    @InjectMocks private MediaTagService service;

    private Media media;

    @BeforeEach
    void setUp() {
        media = Media.builder().url("https://cdn/a.jpg").build();
        media.setId(7L);
    }

    @Test
    void create_persistsNewTagWhenNoneExists() {
        CreateMediaTagRequest req = CreateMediaTagRequest.builder()
                .mediaId(7L).entityType(MediaTagEntityType.EVENT).entityId(42L).build();

        when(mediaRepository.findById(7L)).thenReturn(Optional.of(media));
        when(mediaTagRepository.findByMedia_Id(7L)).thenReturn(List.of());
        when(mediaTagRepository.save(any(MediaTag.class))).thenAnswer(inv -> {
            MediaTag t = inv.getArgument(0);
            t.setId(1001L);
            return t;
        });

        MediaTagResponse response = service.create(req);

        assertThat(response.getId()).isEqualTo(1001L);
        assertThat(response.getMediaId()).isEqualTo(7L);
        assertThat(response.getEntityType()).isEqualTo(MediaTagEntityType.EVENT);
        assertThat(response.getEntityId()).isEqualTo(42L);
        verify(mediaTagRepository).save(any(MediaTag.class));
    }

    @Test
    void create_isIdempotent_returnsExistingTagWithoutSave() {
        MediaTag existing = MediaTag.builder()
                .media(media).entityType(MediaTagEntityType.TEAM).entityId(99L).build();
        existing.setId(500L);

        CreateMediaTagRequest req = CreateMediaTagRequest.builder()
                .mediaId(7L).entityType(MediaTagEntityType.TEAM).entityId(99L).build();

        when(mediaRepository.findById(7L)).thenReturn(Optional.of(media));
        when(mediaTagRepository.findByMedia_Id(7L)).thenReturn(List.of(existing));

        MediaTagResponse response = service.create(req);

        assertThat(response.getId()).isEqualTo(500L);
        verify(mediaTagRepository, never()).save(any());
    }

    @Test
    void create_throwsWhenMediaMissing() {
        CreateMediaTagRequest req = CreateMediaTagRequest.builder()
                .mediaId(404L).entityType(MediaTagEntityType.GAME).entityId(1L).build();

        when(mediaRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Media not found");

        verify(mediaTagRepository, never()).save(any());
    }

    @Test
    void delete_throwsWhenTagMissing() {
        when(mediaTagRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(EntityNotFoundException.class);
        verify(mediaTagRepository, never()).deleteById(any());
    }

    @Test
    void delete_removesExistingTag() {
        when(mediaTagRepository.existsById(77L)).thenReturn(true);
        service.delete(77L);
        verify(mediaTagRepository).deleteById(77L);
    }
}
