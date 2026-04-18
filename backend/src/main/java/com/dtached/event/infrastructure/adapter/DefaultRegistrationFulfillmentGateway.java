package com.dtached.event.infrastructure.adapter;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.notification.application.service.NotificationService;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.shared.domain.enums.UserRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

/**
 * Write-side adapter for {@link RegistrationFulfillmentGateway} — applies a
 * sealed {@link RegistrationFulfillment} intent onto an
 * {@link EventRegistration} row.
 *
 * <p>Split out of the retired {@code EventGatewayAdapter} in Phase 2b of
 * #324: read-side moved to {@link DefaultEventQueryPort}, write-side landed
 * here. Lives on the event side of the boundary so the registration +
 * package repositories stay an implementation detail of the event module.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
class DefaultRegistrationFulfillmentGateway implements RegistrationFulfillmentGateway {

    private final EventRegistrationRepository registrationRepo;
    private final EventPackageRepository packageRepo;
    private final UserRepository userRepo;
    private final NotificationService notificationService;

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

    private void applyTeamEntryPaid(EventRegistration reg,
                                    RegistrationFulfillment.TeamEntryPaid t) {
        reg.setPaymentStatus("PAID");
        reg.setStatus("CONFIRMED");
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
}
