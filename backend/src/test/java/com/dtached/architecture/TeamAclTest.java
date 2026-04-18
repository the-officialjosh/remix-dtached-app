package com.dtached.architecture;

import com.dtached.team.port.TeamQueryPort;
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
 * ArchUnit enforcement of Phase 2a of issue #324: the Team ACL.
 *
 * <p>Keeps non-team domains ({@code payment.application..},
 * {@code registration.application..}) from ever re-acquiring a direct
 * dependency on {@code team.infrastructure.repository..}. The port is
 * {@link TeamQueryPort} plus the read-model DTOs in
 * {@code com.dtached.team.port}.</p>
 *
 * <p><strong>Intentional carve-outs.</strong> JPA {@code @ManyToOne}
 * relations on entities — {@code Payment.team},
 * {@code EventRegistration.team}, etc. — remain model-level mappings onto
 * the {@code Team} entity. They are not service-layer lookups and the
 * ACL does not try to replace them. This test therefore bans
 * {@code team.infrastructure.repository..} from the target application
 * packages but DOES NOT ban {@code team.domain.entity..} — entity-level
 * references are how JPA relations work, and breaking that would require
 * a much larger refactor (separate repositories, denormalised foreign
 * keys, etc.).</p>
 *
 * <p>If this test fails, the fix is NOT to relax the rule. The fix is to
 * extend {@link TeamQueryPort} with a narrow method covering the new
 * need, then route the caller through the port.</p>
 */
class TeamAclTest {

    // Anchor the scan on the port package plus the two caller domains so
    // every relevant class is in the import set.
    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackages(
                    "com.dtached.team.port",
                    "com.dtached.team.infrastructure.adapter",
                    "com.dtached.team.infrastructure.repository",
                    "com.dtached.team.domain.entity",
                    "com.dtached.payment.port",
                    "com.dtached.payment.application.service",
                    "com.dtached.payment.application.checkout",
                    "com.dtached.registration.application.service");

    @Test
    void classpathIncludesTeamPortPackage() {
        // Sanity check: the rule below only has bite if the classpath scan
        // actually sees the port classes. If someone renames the package we
        // want a loud failure here, not a silently empty rule.
        long portClassCount = PRODUCTION_CLASSES.stream()
                .filter(c -> c.getPackageName().equals("com.dtached.team.port"))
                .count();
        assertTrue(portClassCount >= 2,
                "Expected at least 2 classes under com.dtached.team.port "
                        + "(found " + portClassCount + "). Did the package rename?");
    }

    @Test
    void paymentServicesMustNotImportTeamRepositories() {
        // Scoped to payment.application.service.. — the checkout strategies
        // (payment.application.checkout..) still legitimately need the Team
        // entity to populate the JPA Payment.team @ManyToOne relation when
        // building draft Payment rows. That's entity-relational-mapping, not
        // a service-layer lookup, so it's exempt from this ACL. See
        // plan §5.2 Phase 2a for the rationale; Phase 2b may migrate those
        // strategies to Hibernate getReference() or an equivalent pattern.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.payment.application.service..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.team.infrastructure.repository..")
                .because(
                        "Phase 2a (#324): payment.application.service.. must talk to "
                                + "the Team bounded context through TeamQueryPort. Direct "
                                + "TeamRepository / TeamStaffRepository imports re-create "
                                + "the cross-domain coupling the port is designed to break. "
                                + "If you need a new lookup, add a method to TeamQueryPort "
                                + "and implement it in DefaultTeamQueryPort.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void registrationApplicationMustNotImportTeamRepositories() {
        // TODO(#324 Phase 2b): this rule currently exempts
        // registration.application.service.TeamRegistrationHandler because it
        // legitimately needs a managed Team entity to populate the
        // EventRegistration.team JPA @ManyToOne relation when a caller
        // registers a team for an event. Migrating that away requires either
        // Hibernate.getReference on a Team stub (TODO: verify it plays with
        // our soft-delete @SQLRestriction) or a separate registration path
        // keyed by teamId. Both are bigger than Phase 2a's scope.
        //
        // For now we enforce the rule on the REST of registration.application..
        // so any NEW caller automatically has to go through TeamQueryPort.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.registration.application..")
                .and().doNotHaveFullyQualifiedName(
                        "com.dtached.registration.application.service.TeamRegistrationHandler")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.team.infrastructure.repository..")
                .because(
                        "Phase 2a (#324): registration.application.. must reach Team "
                                + "read state through TeamQueryPort, not by injecting "
                                + "repositories directly. TeamRegistrationHandler is "
                                + "temporarily exempt — see TODO.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void teamPortMustNotDependOnTeamInfrastructure() {
        // The port itself is an interface surface; if an adapter-side class
        // leaks into it, consumers end up with a transitive dependency on
        // infrastructure and the whole boundary collapses.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.team.port..")
                .should().dependOnClassesThat().resideInAPackage(
                        "com.dtached.team.infrastructure..")
                .because(
                        "team.port is the interface + read-model surface. Any "
                                + "infrastructure type leaking in defeats the ACL.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void paymentPortMustNotImportTeamInfrastructureOrEntities() {
        // Secondary safety net: payment.port itself once carried dead
        // imports of TeamStaffRepository / TeamStaff (cleaned up in Phase
        // 2a). Keep it from regressing.
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.dtached.payment.port..")
                .should().dependOnClassesThat(new com.tngtech.archunit.base.DescribedPredicate<>(
                        "in com.dtached.team.infrastructure.. or com.dtached.team.domain.entity..") {
                    @Override
                    public boolean test(JavaClass javaClass) {
                        String name = javaClass.getFullName();
                        return name.startsWith("com.dtached.team.infrastructure.")
                                || name.startsWith("com.dtached.team.domain.entity.");
                    }
                })
                .because(
                        "payment.port is payment's own interface surface. It must "
                                + "depend only on TeamQueryPort + team.port DTOs, never "
                                + "on team.infrastructure or team entity classes.");

        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void teamQueryPortAdapterLivesUnderTeamInfrastructure() {
        // Positive rule: the adapter must live on the team side of the
        // boundary so consumers never pull the repository transitively.
        ArchRule rule = classes()
                .that().implement(TeamQueryPort.class)
                .should().resideInAPackage("com.dtached.team.infrastructure.adapter..")
                .because(
                        "TeamQueryPort adapters belong on the team side so the "
                                + "TeamRepository stays an implementation detail of the "
                                + "team module.");

        rule.check(PRODUCTION_CLASSES);
    }
}
