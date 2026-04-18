package com.dtached.architecture;

import com.dtached.registration.port.RegistrationEventContextPort;
import com.dtached.registration.application.service.RegistrationService;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ArchUnit enforcement of issue #532: the Registration-Event ACL.
 *
 * <p>Keeps {@code com.dtached.registration.application.service..} from ever acquiring a
 * direct dependency on Event-side repositories. Without this rule the port
 * rots — someone writes "just one quick EventRepository" and the coupling
 * is back.
 *
 * <p>If this test fails, the fix is NOT to relax the rule. Route the new
 * dependency through {@link RegistrationEventContextPort} — extend it if needed,
 * keep the Event repo behind the adapter.
 */
class RegistrationEventAclTest {

    // Anchor the scan on the port package and the service package so every
    // relevant class is in the import set.
    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackagesOf(RegistrationEventContextPort.class, RegistrationService.class);

    @Test
    void classpathIncludesRegistrationPortPackage() {
        // Sanity check: the rule below only has bite if the classpath scan actually
        // sees the port class. If someone renames the package we want a loud failure
        // here, not a silently empty rule.
        long portClassCount = PRODUCTION_CLASSES.stream()
                .filter(c -> c.getPackageName().startsWith("com.dtached.registration.port"))
                .count();
        assertTrue(portClassCount >= 2,
                "Expected at least 2 classes under com.dtached.registration.port "
                        + "(found " + portClassCount + "). Did the package rename?");
    }

    @Test
    void classpathIncludesRegistrationHandlers() {
        // Sanity check: handler classes must be visible.
        long handlerCount = PRODUCTION_CLASSES.stream()
                .filter(c -> c.getPackageName().equals("com.dtached.registration.application.service"))
                .filter(c -> c.getSimpleName().endsWith("RegistrationHandler"))
                .count();
        assertTrue(handlerCount >= 2,
                "Expected at least 2 *RegistrationHandler classes in "
                        + "com.dtached.registration.application.service (found " + handlerCount
                        + "). Did the class names change?");
    }

    @Test
    void registrationHandlersMustNotImportEventRepositoriesDirectly() {
        // TeamRegistrationHandler and IndividualRegistrationHandler must go through
        // RegistrationEventContextPort, not inject Event repos directly.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.registration.application.service..")
                .should().dependOnClassesThat(new com.tngtech.archunit.base.DescribedPredicate<>(
                        "Event-domain repository") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        return name.equals("com.dtached.event.infrastructure.repository.EventRepository")
                                || name.equals("com.dtached.event.infrastructure.repository.EventDivisionRepository")
                                || name.equals("com.dtached.event.infrastructure.repository.EventPackageRepository");
                    }
                })
                .because(
                        "#532: registration handlers must read Event-domain data through "
                                + "RegistrationEventContextPort (com.dtached.registration.port). "
                                + "Direct imports of EventRepository / EventDivisionRepository / "
                                + "EventPackageRepository re-create the bidirectional coupling the "
                                + "port is designed to break. Extend the port if you need new data.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void registrationPortMustNotDependOnEventRepositories() {
        // The port itself must stay clean — if someone adds a method signature that
        // imports an Event repo type, this fires.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.registration.port..")
                .should().dependOnClassesThat(new com.tngtech.archunit.base.DescribedPredicate<>(
                        "Event-domain repository") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        return name.equals("com.dtached.event.infrastructure.repository.EventRepository")
                                || name.equals("com.dtached.event.infrastructure.repository.EventDivisionRepository")
                                || name.equals("com.dtached.event.infrastructure.repository.EventPackageRepository");
                    }
                })
                .because(
                        "#532: com.dtached.registration.port is the interface surface. "
                                + "Any Event repository type leaking in defeats the whole ACL.");

        rule.check(PRODUCTION_CLASSES);
    }
}
