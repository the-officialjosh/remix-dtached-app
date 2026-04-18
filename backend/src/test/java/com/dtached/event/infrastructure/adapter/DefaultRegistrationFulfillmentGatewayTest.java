package com.dtached.event.infrastructure.adapter;

import com.dtached.event.domain.entity.EventPackage;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.application.service.NotificationService;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Write-side adapter tests for {@link DefaultRegistrationFulfillmentGateway} —
 * covers dispatch of the sealed {@link RegistrationFulfillment} intent.
 *
 * <p>Split out of the retired {@code EventGatewayAdapterTest} as part of
 * Phase 2b of #324; the read-side assertions migrated to
 * {@link DefaultEventQueryPortTest}.</p>
 */
@ExtendWith(MockitoExtension.class)
class DefaultRegistrationFulfillmentGatewayTest {

    @Mock
    private EventRegistrationRepository registrationRepo;
    @Mock
    private EventPackageRepository packageRepo;
    @Mock
    private UserRepository userRepo;
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private DefaultRegistrationFulfillmentGateway gateway;

    private Team team;
    private TournamentEvent event;
    private EventPackage pkg;
    private EventRegistration reg;

    @BeforeEach
    void setUp() {
        team = Team.builder().id(10L).name("Lions").build();
        event = TournamentEvent.builder()
                .id(20L)
                .name("Spring Cup")
                .status("PUBLISHED")
                .startDate(LocalDate.now().plusMonths(1))
                .endDate(LocalDate.now().plusMonths(1).plusDays(1))
                .registrationDeadline(LocalDate.now().plusDays(7))
                .build();
        pkg = EventPackage.builder()
                .id(30L)
                .name("Team Entry + Uniforms")
                .scope("TEAM")
                .price(new BigDecimal("249.99"))
                .event(event)
                .build();
        reg = EventRegistration.builder()
                .id(40L)
                .event(event)
                .team(team)
                .selectedPackage(pkg)
                .paymentStatus("UNPAID")
                .status("PENDING")
                .purchasedSlots(0)
                .paidSlots(0)
                .build();
    }

    // ─── apply(TeamEntryPaid) ───

    @Test
    void apply_teamEntryPaid_marksPaidConfirmed() {
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        gateway.apply(new RegistrationFulfillment.TeamEntryPaid(40L, 0));

        assertEquals("PAID", reg.getPaymentStatus());
        assertEquals("CONFIRMED", reg.getStatus());
        verify(registrationRepo).save(reg);
    }

    @Test
    void apply_teamEntryPaid_incrementsPaidSlotsWhenLegacyTracking() {
        reg.setPurchasedSlots(10);
        reg.setPaidSlots(3);
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        gateway.apply(new RegistrationFulfillment.TeamEntryPaid(40L, 2));

        assertEquals(5, reg.getPaidSlots());
    }

    @Test
    void apply_teamEntryPaid_ignoresSlotsWhenNoLegacyTracking() {
        reg.setPurchasedSlots(0);
        reg.setPaidSlots(0);
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        gateway.apply(new RegistrationFulfillment.TeamEntryPaid(40L, 7));

        assertEquals(0, reg.getPaidSlots());
    }

    // ─── apply(PackageUpgraded) ───

    @Test
    void apply_packageUpgraded_swapsSelectedPackage() {
        EventPackage newPkg = EventPackage.builder()
                .id(31L).name("new").scope("TEAM")
                .price(new BigDecimal("500.00")).event(event).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.of(newPkg));

        gateway.apply(new RegistrationFulfillment.PackageUpgraded(40L, 31L));

        assertEquals(newPkg, reg.getSelectedPackage());
        verify(registrationRepo).save(reg);
    }

    @Test
    void apply_packageUpgraded_missingPackageLeavesExistingInPlace() {
        EventPackage original = reg.getSelectedPackage();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.empty());
        when(userRepo.findByRole(UserRole.ADMIN)).thenReturn(List.of());

        gateway.apply(new RegistrationFulfillment.PackageUpgraded(40L, 31L));

        assertEquals(original, reg.getSelectedPackage());
    }

    @Test
    void apply_packageUpgraded_missingPackageNotifiesAllAdmins() {
        User admin1 = User.builder().id(1L).role(UserRole.ADMIN).build();
        User admin2 = User.builder().id(2L).role(UserRole.ADMIN).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.empty());
        when(userRepo.findByRole(UserRole.ADMIN)).thenReturn(List.of(admin1, admin2));

        gateway.apply(new RegistrationFulfillment.PackageUpgraded(40L, 31L));

        verify(notificationService).send(eq(1L), eq("SYSTEM"),
                contains("Package upgrade failed"),
                contains("Registration 40"),
                eq(null));
        verify(notificationService).send(eq(2L), eq("SYSTEM"),
                contains("Package upgrade failed"),
                contains("Registration 40"),
                eq(null));
    }

    @Test
    void apply_packageUpgraded_missingPackageStillSavesRegistration() {
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.empty());
        when(userRepo.findByRole(UserRole.ADMIN)).thenReturn(List.of());

        gateway.apply(new RegistrationFulfillment.PackageUpgraded(40L, 31L));

        // The save must still be called so other fulfillment work on the same
        // registration is not lost.
        verify(registrationRepo).save(reg);
    }

    // ─── apply(Refunded) ───

    @Test
    void apply_refunded_marksRefunded() {
        reg.setPaymentStatus("PAID");
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        gateway.apply(new RegistrationFulfillment.Refunded(40L));

        assertEquals("REFUNDED", reg.getPaymentStatus());
        verify(registrationRepo).save(reg);
    }

    @Test
    void apply_missingRegistrationThrowsNoSuchElement() {
        when(registrationRepo.findById(40L)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class,
                () -> gateway.apply(new RegistrationFulfillment.TeamEntryPaid(40L, 1)));
    }
}
