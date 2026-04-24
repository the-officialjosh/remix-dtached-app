package com.dtached.media.application.service;

import com.dtached.media.api.request.PlayerHighlightRequest;
import com.dtached.media.api.request.PlayerHighlightUpdateRequest;
import com.dtached.media.api.response.PlayerHighlightResponse;
import com.dtached.media.domain.entity.HighlightLabel;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.PlayerHighlight;
import com.dtached.media.infrastructure.repository.MediaRepository;
import com.dtached.media.infrastructure.repository.PlayerHighlightRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerHighlightServiceTest {

    @Mock private PlayerHighlightRepository repository;
    @Mock private PlayerRepository playerRepository;
    @Mock private MediaRepository mediaRepository;
    @InjectMocks private PlayerHighlightService service;

    @Test
    void tagHighlight_rejectsDuplicate() {
        when(repository.existsByPlayer_IdAndMedia_Id(1L, 2L)).thenReturn(true);
        PlayerHighlightRequest req = new PlayerHighlightRequest();
        req.setMediaId(2L);

        assertThatThrownBy(() -> service.tagHighlight(1L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void tagHighlight_createsWithDefaults() {
        Player player = Player.builder().id(1L).firstName("J").lastName("D").build();
        Media media = Media.builder().id(2L).url("https://cdn/a.jpg").build();

        when(repository.existsByPlayer_IdAndMedia_Id(1L, 2L)).thenReturn(false);
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(mediaRepository.findById(2L)).thenReturn(Optional.of(media));
        when(repository.save(any(PlayerHighlight.class))).thenAnswer(inv -> {
            PlayerHighlight h = inv.getArgument(0);
            h.setId(99L);
            return h;
        });

        PlayerHighlightRequest req = new PlayerHighlightRequest();
        req.setMediaId(2L);
        req.setLabel(HighlightLabel.GAME_WINNER);

        PlayerHighlightResponse result = service.tagHighlight(1L, req);

        assertThat(result.getId()).isEqualTo(99L);
        assertThat(result.getLabel()).isEqualTo("GAME_WINNER");
        assertThat(result.isFeatured()).isFalse();
    }

    @Test
    void update_partialUpdate_onlyModifiesSetFields() {
        PlayerHighlight existing = PlayerHighlight.builder()
                .id(10L)
                .label(HighlightLabel.ASSIST)
                .isFeatured(false)
                .orderIndex(3)
                .build();
        when(repository.findById(10L)).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PlayerHighlightUpdateRequest patch = new PlayerHighlightUpdateRequest();
        patch.setIsFeatured(true);
        service.update(10L, patch);

        assertThat(existing.getIsFeatured()).isTrue();
        assertThat(existing.getLabel()).isEqualTo(HighlightLabel.ASSIST);
        assertThat(existing.getOrderIndex()).isEqualTo(3);
    }

    @Test
    void reorder_rejectsForeignIds() {
        Player player = Player.builder().id(1L).build();
        Media m = Media.builder().id(2L).build();
        PlayerHighlight ownHighlight = PlayerHighlight.builder()
                .id(10L).player(player).media(m).orderIndex(0).isFeatured(false).build();
        when(repository.findByPlayer_IdOrderByIsFeaturedDescOrderIndexAsc(1L))
                .thenReturn(List.of(ownHighlight));

        assertThatThrownBy(() -> service.reorder(1L, List.of(10L, 99L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not belong to player");
    }

    @Test
    void reorder_assignsIndexInListOrder() {
        Player p = Player.builder().id(1L).build();
        Media m1 = Media.builder().id(100L).build();
        Media m2 = Media.builder().id(101L).build();
        PlayerHighlight h1 = PlayerHighlight.builder()
                .id(10L).player(p).media(m1).orderIndex(5).isFeatured(false).build();
        PlayerHighlight h2 = PlayerHighlight.builder()
                .id(11L).player(p).media(m2).orderIndex(3).isFeatured(false).build();
        when(repository.findByPlayer_IdOrderByIsFeaturedDescOrderIndexAsc(1L))
                .thenReturn(List.of(h1, h2));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.reorder(1L, List.of(11L, 10L));

        assertThat(h2.getOrderIndex()).isEqualTo(0);
        assertThat(h1.getOrderIndex()).isEqualTo(1);
    }
}
