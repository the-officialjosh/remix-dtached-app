package com.dtached.event.recap.application.service;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.recap.api.request.UpdateRecapRequest;
import com.dtached.event.recap.domain.entity.EventRecap;
import com.dtached.event.recap.domain.entity.RecapStatus;
import com.dtached.event.recap.infrastructure.repository.EventRecapRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventRecapServiceTest {

    @Mock private EventRecapRepository recapRepository;
    @Mock private EventRepository eventRepository;
    @Mock private RecapDraftGenerator draftGenerator;

    @InjectMocks private EventRecapService service;

    @Test
    void generateDraft_rejectsIfAlreadyExists() {
        when(recapRepository.existsByEvent_Id(1L)).thenReturn(true);
        assertThatThrownBy(() -> service.generateDraft(1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void generateDraft_throwsIfEventMissing() {
        when(recapRepository.existsByEvent_Id(2L)).thenReturn(false);
        when(eventRepository.findById(2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.generateDraft(2L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void generateDraft_persistsAsDraftWithGeneratedBody() {
        TournamentEvent event = TournamentEvent.builder()
                .name("May Cup")
                .startDate(LocalDate.of(2026, 5, 1))
                .endDate(LocalDate.of(2026, 5, 2))
                .format("7v7")
                .build();
        event.setId(3L);

        when(recapRepository.existsByEvent_Id(3L)).thenReturn(false);
        when(eventRepository.findById(3L)).thenReturn(Optional.of(event));
        when(draftGenerator.generate(event)).thenReturn("# Generated");
        when(recapRepository.save(any(EventRecap.class))).thenAnswer(inv -> inv.getArgument(0));

        EventRecap result = service.generateDraft(3L);
        assertThat(result.getStatus()).isEqualTo(RecapStatus.DRAFT);
        assertThat(result.getTitle()).isEqualTo("May Cup Recap");
        assertThat(result.getBodyMarkdown()).isEqualTo("# Generated");
    }

    @Test
    void update_partialUpdate_leavesOtherFieldsAlone() {
        EventRecap existing = EventRecap.builder()
                .title("Old").bodyMarkdown("# old body").status(RecapStatus.DRAFT).build();
        existing.setId(10L);
        when(recapRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(recapRepository.save(any(EventRecap.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateRecapRequest req = new UpdateRecapRequest();
        req.setTitle("New Title");
        EventRecap result = service.update(10L, req);
        assertThat(result.getTitle()).isEqualTo("New Title");
        assertThat(result.getBodyMarkdown()).isEqualTo("# old body");
    }

    @Test
    void publish_setsStatusAndTimestamp() {
        EventRecap existing = EventRecap.builder()
                .title("X").bodyMarkdown("body").status(RecapStatus.DRAFT).build();
        existing.setId(11L);
        when(recapRepository.findById(11L)).thenReturn(Optional.of(existing));
        when(recapRepository.save(any(EventRecap.class))).thenAnswer(inv -> inv.getArgument(0));

        EventRecap result = service.publish(11L);
        assertThat(result.getStatus()).isEqualTo(RecapStatus.PUBLISHED);
        assertThat(result.getPublishedAt()).isNotNull();
    }

    @Test
    void publish_idempotent_keepsOriginalTimestamp() {
        var original = java.time.LocalDateTime.now().minusDays(1);
        EventRecap existing = EventRecap.builder()
                .title("X").bodyMarkdown("body").status(RecapStatus.PUBLISHED).build();
        existing.setId(12L);
        existing.setPublishedAt(original);
        when(recapRepository.findById(12L)).thenReturn(Optional.of(existing));
        when(recapRepository.save(any(EventRecap.class))).thenAnswer(inv -> inv.getArgument(0));

        EventRecap result = service.publish(12L);
        assertThat(result.getPublishedAt()).isEqualTo(original);
    }

    @Test
    void unpublish_returnsToDraft() {
        EventRecap existing = EventRecap.builder()
                .title("X").bodyMarkdown("body").status(RecapStatus.PUBLISHED).build();
        existing.setId(13L);
        when(recapRepository.findById(13L)).thenReturn(Optional.of(existing));
        when(recapRepository.save(any(EventRecap.class))).thenAnswer(inv -> inv.getArgument(0));

        EventRecap result = service.unpublish(13L);
        assertThat(result.getStatus()).isEqualTo(RecapStatus.DRAFT);
    }
}
