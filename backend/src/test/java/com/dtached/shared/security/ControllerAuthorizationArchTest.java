package com.dtached.shared.security;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.util.List;
import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Issue #684 W2b: every mutating endpoint (POST/PUT/PATCH/DELETE) in the
 * 7 mixed-auth controllers audited in this workstream must be authorized
 * via {@link PreAuthorize} (method- or class-level) or explicitly marked
 * {@link PublicEndpoint}. Accidentally shipping an un-annotated mutating
 * endpoint is a P0 security bug — ArchUnit catches it before CI even runs.
 *
 * <p>Scope note: the rule is deliberately narrowed to the 7 W2b controllers
 * plus the 2 W2a controllers already covered by PR #666
 * ({@code NotificationController}, {@code ProfileController}). Other
 * controllers in {@code com.dtached..api.controller} remain covered by
 * SecurityConfig path matchers and are part of deferred W2c work — when
 * they are annotated, remove them from the allow-list below and the rule
 * will start enforcing them.
 */
class ControllerAuthorizationArchTest {

    /**
     * Fully-qualified controller class names whose mutating endpoints are
     * required (by this rule) to carry @PreAuthorize or @PublicEndpoint.
     * These are the W2b (#684) + W2a (#666) controllers.
     */
    private static final Set<String> ENFORCED_CONTROLLERS = Set.of(
            // W2b (#684) — mixed public/authenticated controllers
            "com.dtached.auth.api.controller.TotpController",
            "com.dtached.auth.api.controller.WebAuthnController",
            "com.dtached.registration.api.controller.DocuSignController",
            "com.dtached.media.api.controller.UploadController",
            "com.dtached.team.api.controller.MembershipController",
            "com.dtached.team.api.controller.TransferController",
            "com.dtached.event.api.controller.MatchingController",
            // W2a (#666) — already class-level @PreAuthorize'd
            "com.dtached.notification.api.controller.NotificationController",
            "com.dtached.player.api.controller.ProfileController"
    );

    private static final JavaClasses CONTROLLER_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackages("com.dtached");

    @Test
    void classpathIncludesEnforcedControllers() {
        // Sanity check: the rule below has no bite if the scan never sees
        // the target controllers. If someone renames or moves one, fail
        // here with a useful message instead of silently passing.
        List<String> found = CONTROLLER_CLASSES.stream()
                .map(JavaClass::getFullName)
                .filter(ENFORCED_CONTROLLERS::contains)
                .toList();
        assertTrue(found.size() == ENFORCED_CONTROLLERS.size(),
                "Expected all enforced controllers on the classpath, missing: "
                        + ENFORCED_CONTROLLERS.stream()
                                .filter(n -> !found.contains(n))
                                .toList());
    }

    @Test
    void mutatingEndpointsMustBeAuthorizedOrExplicitlyPublic() {
        ArchRule rule = methods()
                .that(areMutatingEndpointsInEnforcedControllers())
                .should(beAuthorizedOrPublic())
                .because(
                        "Issue #684 W2b: every POST/PUT/PATCH/DELETE in the audited "
                                + "controllers must either be authorized via @PreAuthorize "
                                + "(method- or class-level) or explicitly marked "
                                + "@PublicEndpoint. Accidentally shipping an un-annotated "
                                + "mutating endpoint is a P0 security bug. If a new public "
                                + "endpoint is needed, annotate it @PublicEndpoint with a "
                                + "reason; otherwise add @PreAuthorize.");

        rule.check(CONTROLLER_CLASSES);
    }

    private static DescribedPredicate<JavaMethod> areMutatingEndpointsInEnforcedControllers() {
        return new DescribedPredicate<>("are mutating endpoints in the W2a/W2b enforced controllers") {
            @Override
            public boolean test(JavaMethod method) {
                if (!ENFORCED_CONTROLLERS.contains(method.getOwner().getFullName())) {
                    return false;
                }
                return method.isAnnotatedWith(PostMapping.class)
                        || method.isAnnotatedWith(PutMapping.class)
                        || method.isAnnotatedWith(PatchMapping.class)
                        || method.isAnnotatedWith(DeleteMapping.class);
            }
        };
    }

    private static ArchCondition<JavaMethod> beAuthorizedOrPublic() {
        return new ArchCondition<>("be annotated with @PreAuthorize (method or class) or @PublicEndpoint") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                boolean methodAuthorized = method.isAnnotatedWith(PreAuthorize.class)
                        || method.isAnnotatedWith(PublicEndpoint.class);
                boolean classAuthorized = method.getOwner().isAnnotatedWith(PreAuthorize.class);
                if (!methodAuthorized && !classAuthorized) {
                    String message = String.format(
                            "Method %s.%s is a mutating endpoint but lacks @PreAuthorize "
                                    + "(method or class-level) and @PublicEndpoint — "
                                    + "authorization policy is undefined.",
                            method.getOwner().getFullName(),
                            method.getName());
                    events.add(SimpleConditionEvent.violated(method, message));
                }
            }
        };
    }
}
