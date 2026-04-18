package com.dtached.architecture;

import com.dtached.event.port.EventQueryPort;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.application.service.PaymentService;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ArchUnit enforcement of RFC C1: the Payment-Event ACL.
 *
 * <p>Keeps {@code com.dtached.payment..} from ever re-acquiring a direct
 * dependency on Event-side classes. Without this rule the port rots
 * (empirically) within a sprint — someone writes "just one quick
 * {@code import EventRegistration}" and the coupling is back.</p>
 *
 * <p>Phase 2b of #324 moved the read-side port to
 * {@link com.dtached.event.port.EventQueryPort} (replacing the retired
 * inverted-ownership {@code payment.port.EventGateway}). The Payment module
 * still defines {@link com.dtached.payment.port.RegistrationFulfillmentGateway}
 * as its own write-side port.</p>
 *
 * <p>If this test fails, the fix is NOT to relax the rule. The fix is to
 * route the new dependency through {@link com.dtached.event.port.EventQueryPort}
 * or {@link com.dtached.payment.port.RegistrationFulfillmentGateway} — extend
 * them if needed, keep the Event types behind the adapter.</p>
 */
class PaymentEventAclTest {

    // Anchor the scan on the port package, the service package, AND the
    // checkout package so every relevant class is in the import set.
    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackagesOf(EventQueryPort.class, PaymentService.class, CheckoutOrchestrator.class,
                    RegistrationFulfillmentGateway.class);

    @Test
    void classpathIncludesPaymentPortPackage() {
        // Sanity check: the rule below only has bite if the classpath scan
        // actually sees the port classes. If someone renames the package we
        // want a loud failure here, not a silently empty rule.
        long portClassCount = PRODUCTION_CLASSES.stream()
                .filter(c -> c.getPackageName().equals("com.dtached.payment.port"))
                .count();
        // After Phase 2b (#324) the read-model DTOs + EventGateway moved
        // to com.dtached.event.port. Payment's own port package now only
        // carries the write-side fulfillment contracts.
        assertTrue(portClassCount >= 2,
                "Expected at least 2 classes under com.dtached.payment.port "
                        + "(found " + portClassCount + "). Did the package rename?");
    }

    @Test
    void classpathIncludesPaymentServices() {
        // Sanity check: Payment*Service classes must be in the scan.
        long paymentServiceCount = PRODUCTION_CLASSES.stream()
                .filter(c -> c.getPackageName().equals("com.dtached.payment.application.service"))
                .filter(c -> c.getSimpleName().startsWith("Payment"))
                .count();
        assertTrue(paymentServiceCount >= 3,
                "Expected at least 3 Payment* services in com.dtached.payment.application.service "
                        + "(found " + paymentServiceCount + "). Renamed package?");
    }

    @Test
    void paymentServicesMustNotImportEventEntities() {
        ArchRule rule = classes()
                .that().haveSimpleNameStartingWith("Payment")
                .and().resideInAPackage("com.dtached.payment.application.service..")
                .should().onlyDependOnClassesThat(new com.tngtech.archunit.base.DescribedPredicate<>(
                        "not in com.dtached.event.. (except com.dtached.event.port..) and not an Event entity") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        // Post-Phase 2b (#324): event.port.. is the legit
                        // cross-domain surface. Anything else in
                        // com.dtached.event.. is still off-limits.
                        if (name.startsWith("com.dtached.event.port.")) {
                            return true;
                        }
                        if (name.startsWith("com.dtached.event.")) {
                            return false;
                        }
                        return !name.equals("com.dtached.registration.domain.entity.EventRegistration")
                                && !name.equals("com.dtached.event.domain.entity.EventPackage")
                                && !name.equals("com.dtached.event.domain.entity.TournamentEvent");
                    }
                })
                .because(
                        "RFC C1 / Phase 2b (#324): Payment* services must talk to "
                                + "Event only through event.port interfaces "
                                + "(EventQueryPort) and payment.port write-side "
                                + "(RegistrationFulfillmentGateway). Direct imports of "
                                + "EventRegistration / EventPackage / TournamentEvent "
                                + "(or anything else in com.dtached.event..) re-create "
                                + "the bidirectional coupling the ports are designed "
                                + "to break.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void paymentPortMustNotDependOnEventOrModelEventClasses() {
        // payment.port is reduced to the write-side fulfillment contracts
        // after Phase 2b (#324) — it has no reason to touch Event state.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.payment.port")
                .should().dependOnClassesThat(new com.tngtech.archunit.base.DescribedPredicate<>(
                        "Event package or Event entity") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        if (name.startsWith("com.dtached.event.")) {
                            return true;
                        }
                        return name.equals("com.dtached.registration.domain.entity.EventRegistration")
                                || name.equals("com.dtached.event.domain.entity.EventPackage")
                                || name.equals("com.dtached.event.domain.entity.TournamentEvent");
                    }
                })
                .because(
                        "RFC C1: payment.port is the interface surface. Any Event JPA "
                                + "type leaking in defeats the whole ACL.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void paymentServicesMustNotUseEventRegistrationOrPackageRepositoryDirectly() {
        ArchRule rule = noClasses()
                .that().haveSimpleNameStartingWith("Payment")
                .and().resideInAPackage("com.dtached.payment.application.service..")
                .should().dependOnClassesThat().haveFullyQualifiedName(
                        "com.dtached.registration.infrastructure.repository.EventRegistrationRepository")
                .orShould().dependOnClassesThat().haveFullyQualifiedName(
                        "com.dtached.event.infrastructure.repository.EventPackageRepository")
                .because(
                        "Payment* services must go through the EventQueryPort / "
                                + "RegistrationFulfillmentGateway ports. Repository access "
                                + "is reserved for the event.infrastructure.adapter.. "
                                + "implementations.");

        rule.check(PRODUCTION_CLASSES);
    }

    // ─── RFC C2 extension: checkout orchestrator + strategies ─────────

    @Test
    void checkoutLayerMustNotImportEventEntities() {
        // The strategies + orchestrator live under com.dtached.payment.application.checkout.
        // They face the same ACL as the PaymentService used to — Phase 2b
        // (#324) made event.port.. the legit cross-domain surface, but any
        // other event.. type is still off-limits.
        ArchRule rule = classes()
                .that().resideInAPackage("com.dtached.payment.application.checkout..")
                .should().onlyDependOnClassesThat(new com.tngtech.archunit.base.DescribedPredicate<>(
                        "not in com.dtached.event.. (except com.dtached.event.port..) and not an Event entity") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        if (name.startsWith("com.dtached.event.port.")) {
                            return true;
                        }
                        if (name.startsWith("com.dtached.event.")) {
                            return false;
                        }
                        return !name.equals("com.dtached.registration.domain.entity.EventRegistration")
                                && !name.equals("com.dtached.event.domain.entity.EventPackage")
                                && !name.equals("com.dtached.event.domain.entity.TournamentEvent");
                    }
                })
                .because("RFC C2 / Phase 2b (#324): checkout strategies + "
                        + "orchestrator must stay behind the event.port + "
                        + "payment.port interfaces. Direct Event-entity imports "
                        + "would defeat the ACL.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void checkoutLayerMustNotUseEventRepositoriesDirectly() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.payment.application.checkout..")
                .should().dependOnClassesThat().haveFullyQualifiedName(
                        "com.dtached.registration.infrastructure.repository.EventRegistrationRepository")
                .orShould().dependOnClassesThat().haveFullyQualifiedName(
                        "com.dtached.event.infrastructure.repository.EventPackageRepository")
                .because("Strategy beans must reach Event state via the gateway, "
                        + "not by injecting its repositories.");

        rule.check(PRODUCTION_CLASSES);
    }
}
