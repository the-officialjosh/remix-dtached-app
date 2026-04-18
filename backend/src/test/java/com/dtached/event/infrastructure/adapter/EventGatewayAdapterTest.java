package com.dtached.event.infrastructure.adapter;

import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.payment.port.CheckoutContext;
import com.dtached.payment.port.PackageQuote;
import com.dtached.payment.port.PackageSnapshot;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationPaymentStatus;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.application.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.dtached.player.domain.entity.Player;

/**
 * Adapter tests for {@link EventGatewayAdapter} — asserts the adapter correctly
 * translates between the JPA Event model and the Payment port DTOs:
 *
 * <ul>
 *     <li>{@code BigDecimal} price -> {@code long} cents (exact)</li>
 *     <li>{@code registrationOpen} = PUBLISHED AND deadline not passed</li>
 *     <li>sealed {@link RegistrationFulfillment} dispatch</li>
 *     <li>authorization cross-check (admin bypass + ACTIVE staff)</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class EventGatewayAdapterTest {

    @Mock
    private EventRegistrationRepository registrationRepo;
    @Mock
    private EventPackageRepository packageRepo;
    @Mock
    private TeamStaffRepository teamStaffRepo;
    @Mock
    private UserRepository userRepo;
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private EventGatewayAdapter adapter;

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

    // ─── loadCheckoutContext ───

    @Test
    void loadCheckoutContext_populatesAllFieldsAndConvertsCents() {
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        CheckoutContext ctx = adapter.loadCheckoutContext(40L, 99L);

        assertEquals(40L, ctx.registrationId());
        assertEquals(10L, ctx.teamId());
        assertEquals("Lions", ctx.teamName());
        assertEquals(20L, ctx.eventId());
        assertEquals("Spring Cup", ctx.eventName());
        assertEquals(RegistrationPaymentStatus.UNPAID, ctx.paymentStatus());
        assertTrue(ctx.registrationOpen());
        assertEquals("CAD", ctx.currency());

        PackageSnapshot snap = ctx.selectedPackage();
        assertNotNull(snap);
        assertEquals(30L, snap.packageId());
        assertEquals("Team Entry + Uniforms", snap.name());
        assertEquals("TEAM", snap.scope());
        // 249.99 CAD -> 24999 cents, exact
        assertEquals(24999L, snap.priceCents());
    }

    @Test
    void loadCheckoutContext_nullPackageYieldsNullSnapshot() {
        reg.setSelectedPackage(null);
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        CheckoutContext ctx = adapter.loadCheckoutContext(40L, 99L);

        assertNull(ctx.selectedPackage());
    }

    @Test
    void loadCheckoutContext_draftEventIsNotOpen() {
        event.setStatus("DRAFT");
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        CheckoutContext ctx = adapter.loadCheckoutContext(40L, 99L);

        assertFalse(ctx.registrationOpen());
    }

    @Test
    void loadCheckoutContext_deadlinePassedIsNotOpen() {
        event.setRegistrationDeadline(LocalDate.now().minusDays(1));
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        CheckoutContext ctx = adapter.loadCheckoutContext(40L, 99L);

        assertFalse(ctx.registrationOpen());
    }

    @Test
    void loadCheckoutContext_nullDeadlineStillOpenIfPublished() {
        event.setRegistrationDeadline(null);
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        CheckoutContext ctx = adapter.loadCheckoutContext(40L, 99L);

        assertTrue(ctx.registrationOpen());
    }

    @Test
    void loadCheckoutContext_paidRegistrationReportsPaidStatus() {
        reg.setPaymentStatus("PAID");
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        CheckoutContext ctx = adapter.loadCheckoutContext(40L, 99L);

        assertEquals(RegistrationPaymentStatus.PAID, ctx.paymentStatus());
    }

    @Test
    void loadCheckoutContext_missingRegistrationThrowsNoSuchElement() {
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class,
                () -> adapter.loadCheckoutContext(40L, 99L));
    }

    // ─── loadCheckoutContexts (batched — issue #379) ───

    @Test
    void loadCheckoutContexts_returnsHydratedContextsFromBatchRepoCall() {
        EventRegistration reg2 = EventRegistration.builder()
                .id(41L)
                .event(event)
                .team(team)
                .selectedPackage(pkg)
                .paymentStatus("UNPAID")
                .status("PENDING")
                .purchasedSlots(0)
                .paidSlots(0)
                .build();
        when(registrationRepo.findAllByIdWithEventTeamPackage(List.of(40L, 41L)))
                .thenReturn(List.of(reg, reg2));

        List<CheckoutContext> ctxs = adapter.loadCheckoutContexts(List.of(40L, 41L), 99L);

        assertEquals(2, ctxs.size());
        assertEquals(40L, ctxs.get(0).registrationId());
        assertEquals(41L, ctxs.get(1).registrationId());
        assertEquals("Spring Cup", ctxs.get(0).eventName());
        assertEquals("Lions", ctxs.get(0).teamName());
        assertEquals(24999L, ctxs.get(0).selectedPackage().priceCents());
        // One call to the repository's batch method — not N calls to the single-item method.
        verify(registrationRepo).findAllByIdWithEventTeamPackage(List.of(40L, 41L));
    }

    @Test
    void loadCheckoutContexts_emptyListShortCircuits() {
        List<CheckoutContext> ctxs = adapter.loadCheckoutContexts(List.of(), 99L);

        assertTrue(ctxs.isEmpty());
        // No repo call for an empty input — avoids a pointless "WHERE id IN ()" query.
        org.mockito.Mockito.verifyNoInteractions(registrationRepo);
    }

    @Test
    void loadCheckoutContexts_nullListShortCircuits() {
        List<CheckoutContext> ctxs = adapter.loadCheckoutContexts(null, 99L);

        assertTrue(ctxs.isEmpty());
        org.mockito.Mockito.verifyNoInteractions(registrationRepo);
    }

    // ─── quotePackage ───

    @Test
    void quotePackage_returnsPositiveDifferenceInCents() {
        EventPackage newPkg = EventPackage.builder()
                .id(31L)
                .name("Team Entry + Uniforms + Media")
                .scope("TEAM")
                .price(new BigDecimal("349.99"))
                .event(event)
                .build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.of(newPkg));

        PackageQuote q = adapter.quotePackage(31L, 40L);

        assertEquals(30L, q.currentPackageId());
        assertEquals(31L, q.newPackageId());
        // (349.99 - 249.99) -> 100.00 -> 10000 cents
        assertEquals(10000L, q.differenceCents());
        assertTrue(q.description().contains("Upgrade"));
    }

    @Test
    void quotePackage_sameOrLowerPriceThrows() {
        EventPackage newPkg = EventPackage.builder()
                .id(31L).name("Cheaper").scope("TEAM")
                .price(new BigDecimal("100.00")).event(event).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.of(newPkg));

        assertThrows(IllegalStateException.class,
                () -> adapter.quotePackage(31L, 40L));
    }

    @Test
    void quotePackage_differentEventThrows() {
        TournamentEvent other = TournamentEvent.builder().id(21L).status("PUBLISHED").build();
        EventPackage newPkg = EventPackage.builder()
                .id(31L).name("Other event").scope("TEAM")
                .price(new BigDecimal("500.00")).event(other).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.of(newPkg));

        assertThrows(IllegalStateException.class,
                () -> adapter.quotePackage(31L, 40L));
    }

    @Test
    void quotePackage_nonTeamScopeThrows() {
        EventPackage newPkg = EventPackage.builder()
                .id(31L).name("Player pkg").scope("PLAYER")
                .price(new BigDecimal("500.00")).event(event).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.of(newPkg));

        assertThrows(IllegalStateException.class,
                () -> adapter.quotePackage(31L, 40L));
    }

    @Test
    void quotePackage_currentPackageMissingThrows() {
        reg.setSelectedPackage(null);
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        assertThrows(IllegalStateException.class,
                () -> adapter.quotePackage(31L, 40L));
    }

    // ─── isTeamAuthorized ───

    @Test
    void isTeamAuthorized_adminAlwaysTrue() {
        User admin = User.builder().id(1L).role(UserRole.ADMIN).build();
        when(userRepo.findById(1L)).thenReturn(Optional.of(admin));

        assertTrue(adapter.isTeamAuthorized(1L, 10L));
    }

    @Test
    void isTeamAuthorized_activeStaffTrue() {
        User coach = User.builder().id(2L).role(UserRole.COACH).build();
        TeamStaff staff = TeamStaff.builder().team(team).status("ACTIVE").build();
        when(userRepo.findById(2L)).thenReturn(Optional.of(coach));
        when(teamStaffRepo.findByUserIdAndTeamId(2L, 10L)).thenReturn(Optional.of(staff));

        assertTrue(adapter.isTeamAuthorized(2L, 10L));
    }

    @Test
    void isTeamAuthorized_inactiveStaffFalse() {
        User coach = User.builder().id(2L).role(UserRole.COACH).build();
        TeamStaff staff = TeamStaff.builder().team(team).status("INACTIVE").build();
        when(userRepo.findById(2L)).thenReturn(Optional.of(coach));
        when(teamStaffRepo.findByUserIdAndTeamId(2L, 10L)).thenReturn(Optional.of(staff));

        assertFalse(adapter.isTeamAuthorized(2L, 10L));
    }

    @Test
    void isTeamAuthorized_noStaffRowFalse() {
        User coach = User.builder().id(2L).role(UserRole.COACH).build();
        when(userRepo.findById(2L)).thenReturn(Optional.of(coach));
        when(teamStaffRepo.findByUserIdAndTeamId(2L, 10L)).thenReturn(Optional.empty());

        assertFalse(adapter.isTeamAuthorized(2L, 10L));
    }

    @Test
    void isTeamAuthorized_unknownUserFalse() {
        when(userRepo.findById(99L)).thenReturn(Optional.empty());

        assertFalse(adapter.isTeamAuthorized(99L, 10L));
    }

    // ─── apply(TeamEntryPaid) ───

    @Test
    void apply_teamEntryPaid_marksPaidConfirmed() {
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        adapter.apply(new RegistrationFulfillment.TeamEntryPaid(40L, 0));

        assertEquals("PAID", reg.getPaymentStatus());
        assertEquals("CONFIRMED", reg.getStatus());
        verify(registrationRepo).save(reg);
    }

    @Test
    void apply_teamEntryPaid_incrementsPaidSlotsWhenLegacyTracking() {
        reg.setPurchasedSlots(10);
        reg.setPaidSlots(3);
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        adapter.apply(new RegistrationFulfillment.TeamEntryPaid(40L, 2));

        assertEquals(5, reg.getPaidSlots());
    }

    @Test
    void apply_teamEntryPaid_ignoresSlotsWhenNoLegacyTracking() {
        reg.setPurchasedSlots(0);
        reg.setPaidSlots(0);
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        adapter.apply(new RegistrationFulfillment.TeamEntryPaid(40L, 7));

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

        adapter.apply(new RegistrationFulfillment.PackageUpgraded(40L, 31L));

        assertEquals(newPkg, reg.getSelectedPackage());
        verify(registrationRepo).save(reg);
    }

    @Test
    void apply_packageUpgraded_missingPackageLeavesExistingInPlace() {
        EventPackage original = reg.getSelectedPackage();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.empty());
        when(userRepo.findByRole(UserRole.ADMIN)).thenReturn(List.of());

        adapter.apply(new RegistrationFulfillment.PackageUpgraded(40L, 31L));

        assertEquals(original, reg.getSelectedPackage());
    }

    @Test
    void apply_packageUpgraded_missingPackageNotifiesAllAdmins() {
        User admin1 = User.builder().id(1L).role(UserRole.ADMIN).build();
        User admin2 = User.builder().id(2L).role(UserRole.ADMIN).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.empty());
        when(userRepo.findByRole(UserRole.ADMIN)).thenReturn(List.of(admin1, admin2));

        adapter.apply(new RegistrationFulfillment.PackageUpgraded(40L, 31L));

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

        adapter.apply(new RegistrationFulfillment.PackageUpgraded(40L, 31L));

        // The save must still be called so other fulfillment work on the same
        // registration is not lost.
        verify(registrationRepo).save(reg);
    }

    // ─── apply(Refunded) ───

    @Test
    void apply_refunded_marksRefunded() {
        reg.setPaymentStatus("PAID");
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        adapter.apply(new RegistrationFulfillment.Refunded(40L));

        assertEquals("REFUNDED", reg.getPaymentStatus());
        verify(registrationRepo).save(reg);
    }

    @Test
    void apply_missingRegistrationThrowsNoSuchElement() {
        when(registrationRepo.findById(40L)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class,
                () -> adapter.apply(new RegistrationFulfillment.TeamEntryPaid(40L, 1)));
    }
}
