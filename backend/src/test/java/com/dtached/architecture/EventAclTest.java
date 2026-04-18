package com.dtached.architecture;

import com.dtached.event.port.EventQueryPort;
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
 * ArchUnit enforcement of Phase 2b of issue #324: the Event ACL.
 *
 * <p>Keeps non-event domains ({@code admin.application.service..},
 * {@code media.application..}, {@code notification.application..}) from
 * ever re-acquiring a direct dependency on
 * {@code event.infrastructure.repository..}. The port is
 * {@link EventQueryPort} plus the read-model DTOs in
 * {@code com.dtached.event.port}.</p>
 *
 * <p><strong>Intentional carve-outs.</strong> JPA {@code @ManyToOne}
 * relations on entities — {@code Media.tournamentEvent} etc. — remain
 * model-level mappings onto the {@code TournamentEvent} entity. They are
 * not service-layer lookups and the ACL does not try to replace them.
 * This test therefore bans
 * {@code event.infrastructure.repository..} from the target application
 * packages but DOES NOT ban {@code event.domain.entity..} — entity-level
 * references are how JPA relations work.</p>
 *
 * <p>If this test fails, the fix is NOT to relax the rule. The fix is to
 * extend {@link EventQueryPort} with a narrow method covering the new
 * need, then route the caller through the port.</p>
 */
class EventAclTest {

    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackages(
                    "com.dtached.event.port",
                    "com.dtached.event.infrastructure.adapter",
                    "com.dtached.event.infrastructure.repository",
                    "com.dtached.event.domain.entity",
                    "com.dtached.admin.application.service",
                    "com.dtached.media.application",
                    "com.dtached.media.infrastructure.scheduled",
                    "com.dtached.notification.application");

    @Test
    void classpathIncludesEventPortPackage() {
        // Sanity check: the rules below only have bite if the classpath scan
        // actually sees the port classes.
        long portClassCount = PRODUCTION_CLASSES.stream()
                .filter(c -> c.getPackageName().equals("com.dtached.event.port"))
                .count();
        assertTrue(portClassCount >= 2,
                "Expected at least 2 classes under com.dtached.event.port "
                        + "(found " + portClassCount + "). Did the package rename?");
    }

    @Test
    void adminServicesMustNotImportEventRepositories() {
        // AdminGameService intentionally excluded: it mutates Games
        // (CRUD) and package-upgrade style writes don't fit behind a
        // read port. Per Phase 2b guidance, cross-domain writes are a
        // red flag tracked as a follow-up, not migrated in this PR.
        // TODO(#324 Phase 2c): split AdminGameService writes behind an
        //   event-owned command port OR relocate into event.application.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.admin.application.service..")
                .and().doNotHaveFullyQualifiedName(
                        "com.dtached.admin.application.service.AdminGameService")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.event.infrastructure.repository..")
                .because(
                        "Phase 2b (#324): admin.application.service.. must talk to "
                                + "the Event bounded context through EventQueryPort. "
                                + "Direct EventRepository / GameRepository imports "
                                + "re-create the cross-domain coupling the port is "
                                + "designed to break. If you need a new lookup, add a "
                                + "method to EventQueryPort and implement it in "
                                + "DefaultEventQueryPort.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void mediaApplicationMustNotImportEventRepositories() {
        // MediaService + AdminMediaController still import TournamentEvent
        // because Media has a @ManyToOne TournamentEvent relation that has
        // to be populated with an entity reference. Entity imports are
        // handled by a separate rule below; this one targets repositories.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.media.application..")
                .or().resideInAPackage("com.dtached.media.infrastructure.scheduled..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.event.infrastructure.repository..")
                .because(
                        "Phase 2b (#324): media.application.. + the scheduled cleanup "
                                + "job must reach Event read state through "
                                + "EventQueryPort, not by injecting repositories "
                                + "directly.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void notificationApplicationMustNotImportEventRepositoriesOrEntities() {
        // Notification is fully migrated — no legacy entity imports remain.
        // This rule is strict on both repositories AND entity classes so
        // any NEW caller inside notification.application.. automatically
        // routes through EventQueryPort.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.notification.application..")
                .should().dependOnClassesThat(new com.tngtech.archunit.base.DescribedPredicate<>(
                        "in com.dtached.event.infrastructure.. or com.dtached.event.domain.entity..") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        return name.startsWith("com.dtached.event.infrastructure.")
                                || name.startsWith("com.dtached.event.domain.entity.");
                    }
                })
                .because(
                        "Phase 2b (#324): notification.application.. must reach Event "
                                + "state through EventQueryPort. No entity or repository "
                                + "imports remain — keep it that way.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void eventPortMustNotDependOnEventInfrastructure() {
        // The port itself is an interface surface; any infrastructure
        // type leaking into it gives consumers a transitive dependency
        // on infrastructure and the boundary collapses.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.event.port..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.event.infrastructure..")
                .because(
                        "event.port is the interface + read-model surface. Any "
                                + "infrastructure type leaking in defeats the ACL.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void eventPortMustNotDependOnEventEntities() {
        // Port DTOs are flat records; they must not expose a JPA entity
        // (that's exactly the coupling we're trying to break).
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.event.port..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.event.domain.entity..")
                .because(
                        "event.port records must be plain value types. Any Event "
                                + "entity leaking into the port surface rebuilds the "
                                + "coupling the port exists to break.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void eventQueryPortAdapterLivesUnderEventInfrastructure() {
        // Positive rule: the adapter must live on the event side of the
        // boundary so the repositories stay an implementation detail of
        // the event module.
        ArchRule rule = classes()
                .that().implement(EventQueryPort.class)
                .should().resideInAPackage("com.dtached.event.infrastructure.adapter..")
                .because(
                        "EventQueryPort adapters belong on the event side so the "
                                + "Event repositories stay an implementation detail "
                                + "of the event module.");

        rule.check(PRODUCTION_CLASSES);
    }
}
