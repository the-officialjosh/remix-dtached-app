package com.dtached.coach.infrastructure.repository;

import com.dtached.coach.domain.entity.CoachApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards {@link CoachApplicationRepository#countPendingCoachApplications} from regressing —
 * the public {@code /api/coach-applications/public} endpoint is shared by
 * {@code ContactPage}, which writes rows with {@code notes} starting with
 * {@code "[GENERAL CONTACT]"}. The admin dashboard's "pending coach apps" tile
 * must count only real coach applications; general-contact rows belong in the
 * Support Inbox.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CoachApplicationRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private CoachApplicationRepository repository;

    @Test
    void countPendingCoachApplications_excludesGeneralContactSubmissions() {
        em.persist(CoachApplication.builder()
                .fullName("Real Coach")
                .email("coach@example.com")
                .status("APPLIED")
                .notes("Real interest in coaching the U12 division.")
                .build());

        em.persist(CoachApplication.builder()
                .fullName("Contact Form User")
                .email("visitor@example.com")
                .teamName("[Contact: general]")
                .status("APPLIED")
                .notes("[GENERAL CONTACT] Subject: general\nMessage: hello")
                .build());

        em.persist(CoachApplication.builder()
                .fullName("Approved Coach")
                .email("approved@example.com")
                .status("APPROVED")
                .build());

        em.flush();
        em.clear();

        long pending = repository.countPendingCoachApplications("APPLIED");

        assertThat(pending)
                .as("only the real coach application should count as pending")
                .isEqualTo(1);
    }

    @Test
    void countPendingCoachApplications_handlesNullNotes() {
        em.persist(CoachApplication.builder()
                .fullName("Null Notes Coach")
                .email("null@example.com")
                .status("APPLIED")
                .notes(null)
                .build());

        em.flush();
        em.clear();

        assertThat(repository.countPendingCoachApplications("APPLIED")).isEqualTo(1);
    }

    @Test
    void countPendingCoachApplications_returnsZeroWhenOnlyContactSubmissionsPending() {
        em.persist(CoachApplication.builder()
                .fullName("Contact Only")
                .email("contact@example.com")
                .status("APPLIED")
                .notes("[GENERAL CONTACT] just asking")
                .build());

        em.flush();
        em.clear();

        assertThat(repository.countPendingCoachApplications("APPLIED")).isZero();
    }
}
