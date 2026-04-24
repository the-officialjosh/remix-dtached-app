package com.dtached.uniform.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformQuoteServiceTest {

    @Mock UniformRequestRepository requestRepo;
    @Mock UniformRequestStatusEventRepository eventRepo;
    @Mock UserService userService;
    @Mock ApplicationEventPublisher events;
    // Real status machine — it's a pure, stateless component.
    private final UniformStatusMachine statusMachine = new UniformStatusMachine();

    UniformQuoteService service;

    UniformRequest pending;
    User admin;

    @BeforeEach
    void setUp() {
        service = new UniformQuoteService(requestRepo, eventRepo, userService, statusMachine, events);
        admin = User.builder().id(1L).email("admin@dtached.com").build();
        pending = UniformRequest.builder()
                .id(10L)
                .status(UniformRequestStatus.PENDING)
                .build();
    }

    @Test
    void sendQuote_transitionsPendingToQuoted() {
        when(userService.findByEmail("admin@dtached.com")).thenReturn(admin);
        when(requestRepo.findById(10L)).thenReturn(Optional.of(pending));
        when(requestRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UniformRequest out = service.sendQuote(10L, 65000, "CAD",
                "Includes shipping", "admin@dtached.com");

        assertThat(out.getStatus()).isEqualTo(UniformRequestStatus.QUOTED);
        assertThat(out.getQuoteAmountCents()).isEqualTo(65000);
        assertThat(out.getQuoteCurrency()).isEqualTo("CAD");
        assertThat(out.getQuoteNotes()).isEqualTo("Includes shipping");
        assertThat(out.getQuotedBy()).isEqualTo(admin);
        assertThat(out.getQuotedAt()).isNotNull();

        verify(events).publishEvent(any(UniformRequestQuoted.class));
        verify(eventRepo).save(any());
    }

    @Test
    void sendQuote_revisesExistingQuoteWithoutChangingStatus() {
        pending.setStatus(UniformRequestStatus.QUOTED);
        pending.setQuoteAmountCents(50000);
        when(userService.findByEmail("admin@dtached.com")).thenReturn(admin);
        when(requestRepo.findById(10L)).thenReturn(Optional.of(pending));
        when(requestRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UniformRequest out = service.sendQuote(10L, 70000, "CAD",
                "Revised", "admin@dtached.com");

        assertThat(out.getStatus()).isEqualTo(UniformRequestStatus.QUOTED);
        assertThat(out.getQuoteAmountCents()).isEqualTo(70000);
        assertThat(out.getQuoteNotes()).isEqualTo("Revised");
    }

    @Test
    void sendQuote_rejectsWhenAlreadyPaid() {
        pending.setStatus(UniformRequestStatus.PAID);
        when(userService.findByEmail("admin@dtached.com")).thenReturn(admin);
        when(requestRepo.findById(10L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.sendQuote(10L, 70000, "CAD", "",
                "admin@dtached.com"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void sendQuote_rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> service.sendQuote(10L, 0, "CAD", "",
                "admin@dtached.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sendQuote_auditFailureDoesNotRollBack() {
        when(userService.findByEmail("admin@dtached.com")).thenReturn(admin);
        when(requestRepo.findById(10L)).thenReturn(Optional.of(pending));
        when(requestRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(eventRepo.save(any())).thenThrow(new RuntimeException("audit table locked"));

        UniformRequest out = service.sendQuote(10L, 65000, "CAD", "",
                "admin@dtached.com");

        assertThat(out.getStatus()).isEqualTo(UniformRequestStatus.QUOTED);
        verify(events).publishEvent(any(UniformRequestQuoted.class));
    }
}
