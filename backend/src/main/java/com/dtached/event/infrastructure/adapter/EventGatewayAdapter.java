package com.dtached.event.infrastructure.adapter;

import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.payment.port.CheckoutContext;
import com.dtached.payment.port.EventGateway;
import com.dtached.payment.port.PackageQuote;
import com.dtached.payment.port.PackageSnapshot;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.payment.port.RegistrationPaymentStatus;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.application.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Event-module implementation of the Payment-owned ports.
 *
 * <p>This is the <strong>only</strong> place the two bounded contexts meet:
 * Payment speaks in flat DTOs + sealed intents, Event speaks in JPA entities.
 * Everything crossing the boundary passes through here.</p>
 *
 * <p><strong>What the adapter hides from Payment:</strong></p>
 * <ol>
 *     <li><b>BigDecimal -> long cents.</b> Single rounding policy
 *         ({@code price * 100} via {@code longValueExact}). Payment never sees
 *         a {@code BigDecimal}.</li>
 *     <li><b>Lazy JPA traversal.</b> {@code findByIdWithEventTeamPackage} issues
 *         one {@code JOIN FETCH} query in place of the 3-4 lazy loads
 *         PaymentService used to trigger.</li>
 *     <li><b>Registration-open business logic.</b> PUBLISHED + deadline check —
 *         previously NOT enforced in PaymentService (bug surface).</li>
 *     <li><b>Authorization cross-check.</b> {@link TeamStaffRepository} stays
 *         in the Event module.</li>
 *     <li><b>Fulfillment dispatch.</b> Pattern-matched {@code switch} on a
 *         sealed {@link RegistrationFulfillment} replaces scattered
 *         {@code switch(paymentType)} branches.</li>
 * </ol>
 *
 * @see com.dtached.payment.port.EventGateway
 * @see com.dtached.payment.port.RegistrationFulfillmentGateway
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventGatewayAdapter
        implements EventGateway, RegistrationFulfillmentGateway {

    private final EventRegistrationRepository registrationRepo;
    private final EventPackageRepository packageRepo;
    private final TeamStaffRepository teamStaffRepo;
    private final UserRepository userRepo;
    private final NotificationService notificationService;

    // ─── EventGateway (read-side) ─────────────────────────────────────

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

    // ─── RegistrationFulfillmentGateway (write-side) ──────────────────

    @Override
    @Transactional
    public void apply(RegistrationFulfillment intent) {
        EventRegistration reg = registrationRepo.findById(intent.registrationId())
                .orElseThrow(() -> new NoSuchElementException(
                        "EventRegistration not found: " + intent.registrationId()));

        switch (intent) {
            case RegistrationFulfillment.TeamEntryPaid t -> applyTeamEntryPaid(reg, t);
            case RegistrationFulfillment.PackageUpgraded u -> applyPackageUpgraded(reg, u);
            case RegistrationFulfillment.Refunded r -> applyRefunded(reg, r);
        }

        registrationRepo.save(reg);
    }

    // ─── internals ────────────────────────────────────────────────────

    private void applyTeamEntryPaid(EventRegistration reg,
                                    RegistrationFulfillment.TeamEntryPaid t) {
        reg.setPaymentStatus("PAID");
        reg.setStatus("CONFIRMED");
        // Legacy slot tracking: only bump if the registration was created with
        // purchasedSlots > 0 (pre-flat-pricing rows).
        if (reg.getPurchasedSlots() != null && reg.getPurchasedSlots() > 0) {
            int current = reg.getPaidSlots() == null ? 0 : reg.getPaidSlots();
            reg.setPaidSlots(current + t.slotsPaid());
        }
        log.info("Registration {} marked PAID/CONFIRMED (package={})",
                reg.getId(),
                reg.getSelectedPackage() != null ? reg.getSelectedPackage().getName() : "none");
    }

    private void applyPackageUpgraded(EventRegistration reg,
                                      RegistrationFulfillment.PackageUpgraded u) {
        packageRepo.findById(u.newPackageId()).ifPresentOrElse(
                newPkg -> {
                    reg.setSelectedPackage(newPkg);
                    log.info("Registration {} upgraded to package {}", reg.getId(), newPkg.getId());
                },
                () -> {
                    log.error("PackageUpgraded intent references unknown package {} for registration {}",
                            u.newPackageId(), reg.getId());
                    notifyAdminsOfFailedUpgrade(reg.getId(), u.newPackageId());
                });
    }

    private void notifyAdminsOfFailedUpgrade(long registrationId, long missingPackageId) {
        String title = "Package upgrade failed — deleted package";
        String message = String.format(
                "Registration %d was upgraded to package %d, but that package no longer exists. "
                + "The customer was charged but the upgrade was not applied. Manual resolution required.",
                registrationId, missingPackageId);
        userRepo.findByRole(UserRole.ADMIN).forEach(admin ->
                notificationService.send(admin.getId(), "SYSTEM", title, message, null));
    }

    private void applyRefunded(EventRegistration reg,
                               RegistrationFulfillment.Refunded r) {
        reg.setPaymentStatus("REFUNDED");
        log.info("Registration {} marked REFUNDED", reg.getId());
    }

    private PackageSnapshot toSnapshot(EventPackage pkg) {
        if (pkg == null) {
            return null;
        }
        BigDecimal price = Optional.ofNullable(pkg.getPrice()).orElse(BigDecimal.ZERO);
        long cents = price.multiply(BigDecimal.valueOf(100)).longValueExact();
        return new PackageSnapshot(pkg.getId(), pkg.getName(), pkg.getScope(), cents);
    }

    /**
     * Defensive mapping — if the DB ever holds an unexpected status string
     * (legacy rows, manual edits), default to UNPAID so checkout can proceed.
     */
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
}
