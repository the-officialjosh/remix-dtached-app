package com.dtached.media.application.service;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.port.EventQueryPort;
import com.dtached.media.api.request.UpsertLivestreamRequest;
import com.dtached.media.api.response.LivestreamResponse;
import com.dtached.media.domain.entity.Livestream;
import com.dtached.media.domain.entity.LivestreamProvider;
import com.dtached.media.domain.entity.LivestreamStatus;
import com.dtached.media.infrastructure.repository.LivestreamRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LivestreamServiceTest {

    @Mock private LivestreamRepository livestreamRepository;
    @Mock private EventQueryPort eventQueryPort;
    @Mock private EntityManager entityManager;
    @Mock private LivestreamUrlValidator urlValidator;

    @InjectMocks private LivestreamService service;

    @Test
    void create_rejectsWhenBothTargetsSet() {
        UpsertLivestreamRequest req = UpsertLivestreamRequest.builder()
                .gameId(1L).eventId(2L)
                .provider(LivestreamProvider.YOUTUBE).url("https://x").build();

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Exactly one");
        verify(livestreamRepository, never()).save(any());
    }

    @Test
    void create_rejectsWhenNoTargetSet() {
        UpsertLivestreamRequest req = UpsertLivestreamRequest.builder()
                .provider(LivestreamProvider.CUSTOM).url("https://x").build();

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_resolvesGameAndPersists() {
        Game game = Game.builder().build();
        game.setId(9L);
        UpsertLivestreamRequest req = UpsertLivestreamRequest.builder()
                .gameId(9L).provider(LivestreamProvider.YOUTUBE)
                .url("https://yt/live").title("Final").isLive(true).build();

        when(eventQueryPort.existsGameById(9L)).thenReturn(true);
        when(entityManager.getReference(Game.class, 9L)).thenReturn(game);
        when(livestreamRepository.save(any(Livestream.class))).thenAnswer(inv -> {
            Livestream l = inv.getArgument(0);
            l.setId(77L);
            return l;
        });

        LivestreamResponse r = service.create(req);
        assertThat(r.getId()).isEqualTo(77L);
        assertThat(r.getGameId()).isEqualTo(9L);
        assertThat(r.getEventId()).isNull();
        assertThat(r.getIsLive()).isTrue();
    }

    @Test
    void create_throwsWhenEventMissing() {
        UpsertLivestreamRequest req = UpsertLivestreamRequest.builder()
                .eventId(404L).provider(LivestreamProvider.TWITCH)
                .url("https://tw/x").build();

        when(eventQueryPort.existsEventById(404L)).thenReturn(false);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void update_replacesFields() {
        TournamentEvent event = TournamentEvent.builder().build();
        event.setId(3L);
        Livestream existing = Livestream.builder()
                .event(event).provider(LivestreamProvider.YOUTUBE)
                .url("https://yt/old").isLive(false).build();
        existing.setId(50L);

        UpsertLivestreamRequest req = UpsertLivestreamRequest.builder()
                .eventId(3L).provider(LivestreamProvider.VIMEO)
                .url("https://vm/new").isLive(true).build();

        when(livestreamRepository.findById(50L)).thenReturn(Optional.of(existing));
        when(eventQueryPort.existsEventById(3L)).thenReturn(true);
        when(entityManager.getReference(TournamentEvent.class, 3L)).thenReturn(event);
        when(livestreamRepository.save(any(Livestream.class))).thenAnswer(inv -> inv.getArgument(0));

        LivestreamResponse r = service.update(50L, req);
        assertThat(r.getProvider()).isEqualTo(LivestreamProvider.VIMEO);
        assertThat(r.getUrl()).isEqualTo("https://vm/new");
        assertThat(r.getIsLive()).isTrue();
    }

    @Test
    void delete_throwsWhenMissing() {
        when(livestreamRepository.existsById(99L)).thenReturn(false);
        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void transition_scheduledToLive_setsStatusAndIsLive() {
        Livestream existing = Livestream.builder()
                .status(LivestreamStatus.SCHEDULED).isLive(false).build();
        existing.setId(1L);
        when(livestreamRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(livestreamRepository.save(any(Livestream.class))).thenAnswer(inv -> inv.getArgument(0));

        LivestreamResponse r = service.transitionStatus(1L, LivestreamStatus.LIVE);
        assertThat(r.getStatus()).isEqualTo(LivestreamStatus.LIVE);
        assertThat(r.getIsLive()).isTrue();
    }

    @Test
    void transition_liveToEnded_clearsIsLive() {
        Livestream existing = Livestream.builder()
                .status(LivestreamStatus.LIVE).isLive(true).build();
        existing.setId(2L);
        when(livestreamRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(livestreamRepository.save(any(Livestream.class))).thenAnswer(inv -> inv.getArgument(0));

        LivestreamResponse r = service.transitionStatus(2L, LivestreamStatus.ENDED);
        assertThat(r.getStatus()).isEqualTo(LivestreamStatus.ENDED);
        assertThat(r.getIsLive()).isFalse();
    }

    @Test
    void transition_scheduledToEnded_allowsCancel() {
        Livestream existing = Livestream.builder()
                .status(LivestreamStatus.SCHEDULED).isLive(false).build();
        existing.setId(3L);
        when(livestreamRepository.findById(3L)).thenReturn(Optional.of(existing));
        when(livestreamRepository.save(any(Livestream.class))).thenAnswer(inv -> inv.getArgument(0));

        LivestreamResponse r = service.transitionStatus(3L, LivestreamStatus.ENDED);
        assertThat(r.getStatus()).isEqualTo(LivestreamStatus.ENDED);
    }

    @Test
    void transition_endedToAnything_rejected() {
        Livestream existing = Livestream.builder()
                .status(LivestreamStatus.ENDED).isLive(false).build();
        existing.setId(4L);
        when(livestreamRepository.findById(4L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.transitionStatus(4L, LivestreamStatus.LIVE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Illegal");
        verify(livestreamRepository, never()).save(any());
    }

    @Test
    void transition_liveToScheduled_rejected() {
        Livestream existing = Livestream.builder()
                .status(LivestreamStatus.LIVE).isLive(true).build();
        existing.setId(5L);
        when(livestreamRepository.findById(5L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.transitionStatus(5L, LivestreamStatus.SCHEDULED))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void transition_missingLivestream_throws404() {
        when(livestreamRepository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.transitionStatus(404L, LivestreamStatus.LIVE))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
