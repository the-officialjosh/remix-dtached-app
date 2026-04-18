package com.dtached.architecture;

import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.port.EventGateway;
import com.dtached.payment.application.service.PaymentService;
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
 * <p>If this test fails, the fix is NOT to relax the rule. The fix is to
 * route the new dependency through {@link com.dtached.payment.port.EventGateway}
 * or {@link com.dtached.payment.port.RegistrationFulfillmentGateway} — extend
 * them if needed, keep the Event types behind the adapter.</p>
 */
class PaymentEventAclTest {

    // Anchor the scan on the port package, the service package, AND the
    // checkout package so every relevant class is in the import set.
    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackagesOf(EventGateway.class, PaymentService.class, CheckoutOrchestrator.class);

    @Test
    void classpathIncludesPaymentPortPackage() {
        // Sanity check: the rule below only has bite if the classpath scan
        // actually sees the port classes. If someone renames the package we
        // want a loud failure here, not a silently empty rule.
        long portClassCount = PRODUCTION_CLASSES.stream()
                .filter(c -> c.getPackageName().equals("com.dtached.payment.port"))
                .count();
        assertTrue(portClassCount >= 7,
                "Expected at least 7 classes under com.dtached.payment.port "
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
                        "not in com.dtached.event.. and not an Event entity") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        if (name.startsWith("com.dtached.event.")) {
                            return false;
                        }
                        return !name.equals("com.dtached.registration.domain.entity.EventRegistration")
                                && !name.equals("com.dtached.event.domain.entity.EventPackage")
                                && !name.equals("com.dtached.event.domain.entity.TournamentEvent");
                    }
                })
                .because(
                        "RFC C1: Payment* services must talk to Event only through "
                                + "payment.port interfaces (EventGateway, "
                                + "RegistrationFulfillmentGateway). Direct imports of "
                                + "EventRegistration / EventPackage / TournamentEvent "
                                + "(or anything in com.dtached.event..) re-create the "
                                + "bidirectional coupling the port is designed to break.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void paymentPortMustNotDependOnEventOrModelEventClasses() {
        // The port DTOs must themselves stay clean — if someone adds a
        // method to EventGateway that returns EventRegistration, this fires.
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
                        "Payment* services must go through the EventGateway / "
                                + "RegistrationFulfillmentGateway ports. Repository access "
                                + "is reserved for the event.adapter.EventGatewayAdapter.");

        rule.check(PRODUCTION_CLASSES);
    }

    // ─── RFC C2 extension: checkout orchestrator + strategies ─────────

    @Test
    void checkoutLayerMustNotImportEventEntities() {
        // The strategies + orchestrator live under com.dtached.payment.application.checkout.
        // They face the same ACL as the PaymentService used to — RFC C2
        // didn't broaden the blast radius, it narrowed it.
        ArchRule rule = classes()
                .that().resideInAPackage("com.dtached.payment.application.checkout..")
                .should().onlyDependOnClassesThat(new com.tngtech.archunit.base.DescribedPredicate<>(
                        "not in com.dtached.event.. and not an Event entity") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        if (name.startsWith("com.dtached.event.")) {
                            return false;
                        }
                        return !name.equals("com.dtached.registration.domain.entity.EventRegistration")
                                && !name.equals("com.dtached.event.domain.entity.EventPackage")
                                && !name.equals("com.dtached.event.domain.entity.TournamentEvent");
                    }
                })
                .because("RFC C2: checkout strategies + orchestrator must stay "
                        + "behind the payment.port interfaces. Direct Event-entity "
                        + "imports would defeat the RFC C1 ACL.");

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
