package com.dtached.event.infrastructure.adapter;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.port.CheckoutContext;
import com.dtached.event.port.EventDeadlineSummary;
import com.dtached.event.port.EventSummary;
import com.dtached.event.port.PackageQuote;
import com.dtached.event.port.PackageSnapshot;
import com.dtached.event.port.RegistrationPaymentStatus;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Adapter tests for {@link DefaultEventQueryPort} — the read side of the
 * retired {@code EventGatewayAdapter} plus the new admin / media /
 * notification query methods introduced in Phase 2b of #324.
 *
 * <ul>
 *     <li>{@code BigDecimal} price -> {@code long} cents (exact)</li>
 *     <li>{@code registrationOpen} = PUBLISHED AND deadline not passed</li>
 *     <li>authorization cross-check (admin bypass + ACTIVE staff)</li>
 *     <li>narrow read models for admin / notification / media callers</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class DefaultEventQueryPortTest {

    @Mock private EventRepository eventRepository;
    @Mock private GameRepository gameRepository;
    @Mock private EventPackageRepository packageRepo;
    @Mock private EventRegistrationRepository registrationRepo;
    @Mock private TeamStaffRepository teamStaffRepo;
    @Mock private UserRepository userRepo;

    @InjectMocks private DefaultEventQueryPort adapter;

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
                .bannerUrl("/api/files/banner.png")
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
        assertEquals(24999L, snap.priceCents());
    }

    @Test
    void loadCheckoutContext_nullPackageYieldsNullSnapshot() {
        reg.setSelectedPackage(null);
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        assertNull(adapter.loadCheckoutContext(40L, 99L).selectedPackage());
    }

    @Test
    void loadCheckoutContext_draftEventIsNotOpen() {
        event.setStatus("DRAFT");
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        assertFalse(adapter.loadCheckoutContext(40L, 99L).registrationOpen());
    }

    @Test
    void loadCheckoutContext_deadlinePassedIsNotOpen() {
        event.setRegistrationDeadline(LocalDate.now().minusDays(1));
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        assertFalse(adapter.loadCheckoutContext(40L, 99L).registrationOpen());
    }

    @Test
    void loadCheckoutContext_nullDeadlineStillOpenIfPublished() {
        event.setRegistrationDeadline(null);
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        assertTrue(adapter.loadCheckoutContext(40L, 99L).registrationOpen());
    }

    @Test
    void loadCheckoutContext_paidRegistrationReportsPaidStatus() {
        reg.setPaymentStatus("PAID");
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.of(reg));

        assertEquals(RegistrationPaymentStatus.PAID,
                adapter.loadCheckoutContext(40L, 99L).paymentStatus());
    }

    @Test
    void loadCheckoutContext_missingRegistrationThrowsNoSuchElement() {
        when(registrationRepo.findByIdWithEventTeamPackage(40L)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class,
                () -> adapter.loadCheckoutContext(40L, 99L));
    }

    // ─── loadCheckoutContexts (batched) ───

    @Test
    void loadCheckoutContexts_returnsHydratedContextsFromBatchRepoCall() {
        EventRegistration reg2 = EventRegistration.builder()
                .id(41L).event(event).team(team).selectedPackage(pkg)
                .paymentStatus("UNPAID").status("PENDING")
                .purchasedSlots(0).paidSlots(0).build();
        when(registrationRepo.findAllByIdWithEventTeamPackage(List.of(40L, 41L)))
                .thenReturn(List.of(reg, reg2));

        List<CheckoutContext> ctxs = adapter.loadCheckoutContexts(List.of(40L, 41L), 99L);

        assertEquals(2, ctxs.size());
        assertEquals(40L, ctxs.get(0).registrationId());
        assertEquals(41L, ctxs.get(1).registrationId());
        verify(registrationRepo).findAllByIdWithEventTeamPackage(List.of(40L, 41L));
    }

    @Test
    void loadCheckoutContexts_emptyListShortCircuits() {
        assertTrue(adapter.loadCheckoutContexts(List.of(), 99L).isEmpty());
        org.mockito.Mockito.verifyNoInteractions(registrationRepo);
    }

    @Test
    void loadCheckoutContexts_nullListShortCircuits() {
        assertTrue(adapter.loadCheckoutContexts(null, 99L).isEmpty());
        org.mockito.Mockito.verifyNoInteractions(registrationRepo);
    }

    // ─── quotePackage ───

    @Test
    void quotePackage_returnsPositiveDifferenceInCents() {
        EventPackage newPkg = EventPackage.builder()
                .id(31L).name("Team Entry + Uniforms + Media").scope("TEAM")
                .price(new BigDecimal("349.99")).event(event).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.of(newPkg));

        PackageQuote q = adapter.quotePackage(31L, 40L);

        assertEquals(30L, q.currentPackageId());
        assertEquals(31L, q.newPackageId());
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

        assertThrows(IllegalStateException.class, () -> adapter.quotePackage(31L, 40L));
    }

    @Test
    void quotePackage_differentEventThrows() {
        TournamentEvent other = TournamentEvent.builder().id(21L).status("PUBLISHED").build();
        EventPackage newPkg = EventPackage.builder()
                .id(31L).name("Other event").scope("TEAM")
                .price(new BigDecimal("500.00")).event(other).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.of(newPkg));

        assertThrows(IllegalStateException.class, () -> adapter.quotePackage(31L, 40L));
    }

    @Test
    void quotePackage_nonTeamScopeThrows() {
        EventPackage newPkg = EventPackage.builder()
                .id(31L).name("Player pkg").scope("PLAYER")
                .price(new BigDecimal("500.00")).event(event).build();
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));
        when(packageRepo.findById(31L)).thenReturn(Optional.of(newPkg));

        assertThrows(IllegalStateException.class, () -> adapter.quotePackage(31L, 40L));
    }

    @Test
    void quotePackage_currentPackageMissingThrows() {
        reg.setSelectedPackage(null);
        when(registrationRepo.findById(40L)).thenReturn(Optional.of(reg));

        assertThrows(IllegalStateException.class, () -> adapter.quotePackage(31L, 40L));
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

    // ─── admin / notification / media read models ───

    @Test
    void existsEventById_nullIdReturnsFalseWithoutRepoHit() {
        assertFalse(adapter.existsEventById(null));
        org.mockito.Mockito.verifyNoInteractions(eventRepository);
    }

    @Test
    void findEventSummaryById_mapsAllFields() {
        when(eventRepository.findById(20L)).thenReturn(Optional.of(event));

        EventSummary summary = adapter.findEventSummaryById(20L).orElseThrow();

        assertEquals(20L, summary.id());
        assertEquals("Spring Cup", summary.name());
        assertEquals("PUBLISHED", summary.status());
        assertEquals("/api/files/banner.png", summary.bannerUrl());
    }

    @Test
    void findEventSummaryById_nullIdReturnsEmpty() {
        assertTrue(adapter.findEventSummaryById(null).isEmpty());
        org.mockito.Mockito.verifyNoInteractions(eventRepository);
    }

    @Test
    void countEvents_delegatesToRepository() {
        when(eventRepository.countNonArchivedEvents()).thenReturn(42L);
        assertEquals(42L, adapter.countEvents());
    }

    @Test
    void countGamesByStatus_delegatesToRepository() {
        when(gameRepository.countByStatus("live")).thenReturn(3L);
        assertEquals(3L, adapter.countGamesByStatus("live"));
    }

    @Test
    void countGamesByStatus_nullStatusReturnsZeroWithoutRepoHit() {
        assertEquals(0L, adapter.countGamesByStatus(null));
        org.mockito.Mockito.verifyNoInteractions(gameRepository);
    }

    @Test
    void findAllEventBannerUrls_filtersNullBanners() {
        TournamentEvent e2 = TournamentEvent.builder().id(21L).name("Fall Cup")
                .status("PUBLISHED").startDate(LocalDate.now()).endDate(LocalDate.now()).build();
        when(eventRepository.findAll()).thenReturn(List.of(event, e2));

        List<String> urls = adapter.findAllEventBannerUrls();

        assertEquals(1, urls.size());
        assertEquals("/api/files/banner.png", urls.get(0));
    }

    @Test
    void findEventsWithUpcomingDeadline_mapsToDeadlineSummary() {
        LocalDate from = LocalDate.now();
        LocalDate to = from.plusDays(7);
        when(eventRepository.findWithUpcomingDeadline(from, to)).thenReturn(List.of(event));

        List<EventDeadlineSummary> summaries = adapter.findEventsWithUpcomingDeadline(from, to);

        assertEquals(1, summaries.size());
        assertEquals(20L, summaries.get(0).id());
        assertEquals("Spring Cup", summaries.get(0).name());
    }

    @Test
    void findEventsWithUpcomingDeadline_nullBoundsReturnEmpty() {
        assertTrue(adapter.findEventsWithUpcomingDeadline(null, LocalDate.now()).isEmpty());
        assertTrue(adapter.findEventsWithUpcomingDeadline(LocalDate.now(), null).isEmpty());
        org.mockito.Mockito.verifyNoInteractions(eventRepository);
    }
}
