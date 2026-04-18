package com.dtached.architecture;

import com.dtached.notification.port.EmailLogPort;
import com.dtached.notification.port.EmailPort;
import com.dtached.notification.port.NotificationPort;
import com.dtached.notification.port.RecipientResolverPort;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ArchUnit enforcement of Phase 2c of issue #324: the Notification ACL.
 *
 * <p>Locks down the boundary between the notification module and the rest
 * of the codebase. External callers must reach notification services
 * through the narrow interfaces in {@code com.dtached.notification.port}
 * ({@link NotificationPort}, {@link EmailPort}, {@link RecipientResolverPort},
 * {@link EmailLogPort}). The concrete services ({@code NotificationService},
 * {@code EmailService}, {@code RecipientResolverService}) and the email log
 * entity / repository are implementation details of the notification module.
 *
 * <p>If this test fails, the fix is NOT to relax the rule. The fix is to
 * extend the appropriate port interface with a narrow method covering the
 * new need, then route the caller through the port.</p>
 */
class NotificationAclTest {

    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackages("com.dtached");

    @Test
    void classpathIncludesNotificationPortPackage() {
        // Sanity check: the rules below only have bite if the classpath
        // scan actually sees the port classes.
        long portClassCount = PRODUCTION_CLASSES.stream()
                .filter(c -> c.getPackageName().equals("com.dtached.notification.port"))
                .count();
        assertTrue(portClassCount >= 2,
                "Expected at least 2 classes under com.dtached.notification.port "
                        + "(found " + portClassCount + "). Did the package rename?");
    }

    @Test
    void externalCallersMustNotDependOnNotificationApplication() {
        // Only notification.* itself (listeners, services talking to each
        // other) may depend on notification.application. Everyone else goes
        // through the port.
        ArchRule rule = noClasses()
                .that().resideOutsideOfPackage("com.dtached.notification..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.notification.application..")
                .because(
                        "Phase 2c (#324): external callers must reach the notification "
                                + "module through com.dtached.notification.port.* "
                                + "(NotificationPort / EmailPort / RecipientResolverPort "
                                + "/ EmailLogPort). Direct NotificationService / "
                                + "EmailService / RecipientResolverService imports "
                                + "re-create the coupling the ports exist to break.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void externalCallersMustNotDependOnNotificationInfrastructure() {
        // Repositories, adapters, and scheduled jobs under
        // notification.infrastructure are the concrete implementation of
        // the ports and must stay inside the notification module.
        ArchRule rule = noClasses()
                .that().resideOutsideOfPackage("com.dtached.notification..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.notification.infrastructure..")
                .because(
                        "Phase 2c (#324): notification.infrastructure.. is an "
                                + "implementation detail of the notification module. "
                                + "External callers must use com.dtached.notification.port.* "
                                + "instead.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void externalCallersMustNotDependOnNotificationDomainEntities() {
        // The Notification entity and EmailLog entity are owned by the
        // notification module. Read-model types exposed on the ports
        // (e.g. EmailLogEntry) live under notification.port.
        ArchRule rule = noClasses()
                .that().resideOutsideOfPackage("com.dtached.notification..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.notification.domain.entity..")
                .because(
                        "Phase 2c (#324): notification domain entities "
                                + "(Notification, EmailLog) are owned by the notification "
                                + "module. Ports expose flat read-model value types "
                                + "(EmailLogEntry) instead.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void notificationPortMustNotDependOnNotificationInfrastructure() {
        // The port itself is an interface surface; any infrastructure
        // type leaking into it gives consumers a transitive dependency
        // on infrastructure and the boundary collapses.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.notification.port..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.notification.infrastructure..")
                .because(
                        "notification.port is the interface + read-model surface. Any "
                                + "infrastructure type leaking in defeats the ACL.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void notificationPortMustNotDependOnNotificationDomainEntities() {
        // Port DTOs are flat records; they must not expose a JPA entity
        // (that's exactly the coupling we're trying to break).
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.notification.port..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.notification.domain.entity..")
                .because(
                        "notification.port records must be plain value types. Any "
                                + "notification entity leaking into the port surface "
                                + "rebuilds the coupling the port exists to break.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void notificationPortMustNotDependOnNotificationApplication() {
        // The port surface defines the contract; implementations live in
        // the infrastructure adapter package. The port itself must not
        // pull in application services.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.notification.port..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.notification.application..")
                .because(
                        "notification.port is a pure contract surface. Pulling in "
                                + "notification.application would make consumers "
                                + "transitively depend on the very services the port "
                                + "is hiding.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void notificationPortAdaptersLiveUnderNotificationInfrastructure() {
        // Positive rule: every port adapter must live on the notification
        // side of the boundary so the services / repositories stay an
        // implementation detail of the module.
        ArchRule notificationPortRule = classes()
                .that().implement(NotificationPort.class)
                .should().resideInAPackage("com.dtached.notification.infrastructure.adapter..")
                .because("NotificationPort adapters belong on the notification side.");
        ArchRule emailPortRule = classes()
                .that().implement(EmailPort.class)
                .should().resideInAPackage("com.dtached.notification.infrastructure.adapter..")
                .because("EmailPort adapters belong on the notification side.");
        ArchRule recipientResolverPortRule = classes()
                .that().implement(RecipientResolverPort.class)
                .should().resideInAPackage("com.dtached.notification.infrastructure.adapter..")
                .because("RecipientResolverPort adapters belong on the notification side.");
        ArchRule emailLogPortRule = classes()
                .that().implement(EmailLogPort.class)
                .should().resideInAPackage("com.dtached.notification.infrastructure.adapter..")
                .because("EmailLogPort adapters belong on the notification side.");

        notificationPortRule.check(PRODUCTION_CLASSES);
        emailPortRule.check(PRODUCTION_CLASSES);
        recipientResolverPortRule.check(PRODUCTION_CLASSES);
        emailLogPortRule.check(PRODUCTION_CLASSES);
    }
}
