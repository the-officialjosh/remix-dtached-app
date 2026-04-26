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
import com.dtached.event.port.EventQueryPort;
import com.dtached.event.port.EventSummary;
import com.dtached.event.port.PackageQuote;
import com.dtached.event.port.PackageSnapshot;
import com.dtached.event.port.RegistrationPaymentStatus;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * Default {@link EventQueryPort} adapter, backed by the existing event +
 * registration repositories. Lives on the event side of the boundary so the
 * repositories stay an implementation detail of the event module.
 *
 * <p>Consolidates the read-side of the retired
 * {@code payment.port.EventGateway} +
 * {@code event.infrastructure.adapter.EventGatewayAdapter} pair (Phase 2b of
 * #324). The write-side of the old pair — applying
 * {@code RegistrationFulfillment} intents — moved into
 * {@link DefaultRegistrationFulfillmentGateway}.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
class DefaultEventQueryPort implements EventQueryPort {

    private final EventRepository eventRepository;
    private final GameRepository gameRepository;
    private final EventPackageRepository packageRepo;
    private final EventRegistrationRepository registrationRepo;
    private final TeamStaffRepository teamStaffRepo;
    private final UserRepository userRepo;

    // ─── Generic event / game queries ────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public boolean existsEventById(Long eventId) {
        if (eventId == null) {
            return false;
        }
        return eventRepository.existsById(eventId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> findEventIdBySlug(String slug) {
        if (slug == null || slug.isBlank()) {
            return Optional.empty();
        }
        return eventRepository.findBySlug(slug).map(TournamentEvent::getId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsGameById(Long gameId) {
        if (gameId == null) {
            return false;
        }
        return gameRepository.existsById(gameId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EventSummary> findEventSummaryById(Long eventId) {
        if (eventId == null) {
            return Optional.empty();
        }
        return eventRepository.findById(eventId).map(DefaultEventQueryPort::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public long countEvents() {
        return eventRepository.countNonArchivedEvents();
    }

    @Override
    @Transactional(readOnly = true)
    public long countGamesByStatus(String status) {
        if (status == null) {
            return 0L;
        }
        return gameRepository.countByStatus(status);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findAllEventBannerUrls() {
        return eventRepository.findAll().stream()
                .map(TournamentEvent::getBannerUrl)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventDeadlineSummary> findEventsWithUpcomingDeadline(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            return Collections.emptyList();
        }
        return eventRepository.findWithUpcomingDeadline(from, to).stream()
                .map(e -> new EventDeadlineSummary(e.getId(), e.getName(), e.getRegistrationDeadline()))
                .toList();
    }

    // ─── Payment-checkout read methods ───────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public CheckoutContext loadCheckoutContext(long registrationId, long actingUserId) {
        EventRegistration reg = registrationRepo.findByIdWithEventTeamPackage(registrationId)
                .orElseThrow(() -> new NoSuchElementException(
                        "EventRegistration not found: " + registrationId));
        return toCheckoutContext(reg);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CheckoutContext> loadCheckoutContexts(List<Long> registrationIds,
                                                      long actingUserId) {
        if (registrationIds == null || registrationIds.isEmpty()) {
            return Collections.emptyList();
        }
        return registrationRepo.findAllByIdWithEventTeamPackage(registrationIds).stream()
                .map(this::toCheckoutContext)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PackageQuote quotePackage(long packageId, long registrationId) {
        EventRegistration reg = registrationRepo.findById(registrationId)
                .orElseThrow(() -> new NoSuchElementException(
                        "EventRegistration not found: " + registrationId));

        EventPackage currentPkg = reg.getSelectedPackage();
        if (currentPkg == null) {
            throw new IllegalStateException(
                    "Registration " + registrationId + " has no package selected.");
        }

        EventPackage newPkg = packageRepo.findById(packageId)
                .orElseThrow(() -> new NoSuchElementException(
                        "EventPackage not found: " + packageId));

        if (!"TEAM".equals(newPkg.getScope())) {
            throw new IllegalStateException("Target package is not a team package.");
        }
        if (newPkg.getEvent() == null
                || !newPkg.getEvent().getId().equals(reg.getEvent().getId())) {
            throw new IllegalStateException(
                    "Target package does not belong to this event.");
        }

        BigDecimal currentPrice = Optional.ofNullable(currentPkg.getPrice())
                .orElse(BigDecimal.ZERO);
        BigDecimal newPrice = Optional.ofNullable(newPkg.getPrice())
                .orElse(BigDecimal.ZERO);
        BigDecimal difference = newPrice.subtract(currentPrice);

        if (difference.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException(
                    "New package is not more expensive than current package.");
        }

        long diffCents = difference.multiply(BigDecimal.valueOf(100)).longValueExact();
        String description = "Upgrade: " + currentPkg.getName() + " -> " + newPkg.getName()
                + " — " + reg.getEvent().getName();

        return new PackageQuote(currentPkg.getId(), newPkg.getId(), diffCents, description);
    }

    // ─── Admin ops — K.6 schedule completion (issue #839) ───────────

    @Override
    @Transactional(readOnly = true)
    public List<Object[]> scheduleCompletionByEvent() {
        return gameRepository.scheduleCompletionByEvent();
    }

    // ─── Admin ops — K.7 game status counts (issue #844) ────────────

    @Override
    @Transactional(readOnly = true)
    public List<Object[]> gameStatusCountsByEvent() {
        return gameRepository.gameStatusCountsByEvent();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTeamAuthorized(long userId, long teamId) {
        Optional<User> maybeUser = userRepo.findById(userId);
        if (maybeUser.isEmpty()) {
            log.debug("isTeamAuthorized: user {} not found", userId);
            return false;
        }
        User user = maybeUser.get();
        if (user.getRole() == UserRole.ADMIN) {
            return true;
        }
        return teamStaffRepo.findByUserIdAndTeamId(userId, teamId)
                .filter(staff -> "ACTIVE".equals(staff.getStatus()))
                .isPresent();
    }

    // ─── internals ───────────────────────────────────────────────────

    private CheckoutContext toCheckoutContext(EventRegistration reg) {
        TournamentEvent evt = reg.getEvent();
        boolean open = "PUBLISHED".equals(evt.getStatus())
                && (evt.getRegistrationDeadline() == null
                || !LocalDate.now().isAfter(evt.getRegistrationDeadline()));

        PackageSnapshot pkg = toSnapshot(reg.getSelectedPackage());
        RegistrationPaymentStatus status = parsePaymentStatus(reg.getPaymentStatus());

        return new CheckoutContext(
                reg.getId(),
                reg.getTeam().getId(),
                reg.getTeam().getName(),
                evt.getId(),
                evt.getName(),
                status,
                pkg,
                open,
                "CAD");
    }

    private static PackageSnapshot toSnapshot(EventPackage pkg) {
        if (pkg == null) {
            return null;
        }
        BigDecimal price = Optional.ofNullable(pkg.getPrice()).orElse(BigDecimal.ZERO);
        long cents = price.multiply(BigDecimal.valueOf(100)).longValueExact();
        return new PackageSnapshot(pkg.getId(), pkg.getName(), pkg.getScope(), cents);
    }

    private RegistrationPaymentStatus parsePaymentStatus(String raw) {
        if (raw == null) {
            return RegistrationPaymentStatus.UNPAID;
        }
        try {
            return RegistrationPaymentStatus.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            log.warn("Unknown payment status '{}' — defaulting to UNPAID", raw);
            return RegistrationPaymentStatus.UNPAID;
        }
    }

    private static EventSummary toSummary(TournamentEvent e) {
        return new EventSummary(
                e.getId(),
                e.getName(),
                e.getStatus(),
                e.getStartDate(),
                e.getEndDate(),
                e.getRegistrationDeadline(),
                e.getBannerUrl());
    }
}
