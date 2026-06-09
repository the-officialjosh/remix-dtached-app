package com.dtached.team.infrastructure.repository;

import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;

/**
 * {@link DataJpaTest} for {@link TeamStaffRepository#findByTeamIdAndRoleWithUser}.
 *
 * <p>Verifies that the {@code JOIN FETCH} on {@code TeamStaff.user} eagerly
 * loads the associated {@link User} so that callers (e.g. the async
 * {@code MembershipNotificationListener}) can read {@code staff.getUser().getId()}
 * after the Hibernate session has closed.
 *
 * <p>Assertions use {@link Hibernate#isInitialized} because {@code @DataJpaTest}
 * wraps each method in an open transaction; simply reading a lazy association
 * would transparently trigger an extra SELECT, masking a missing JOIN FETCH.
 *
 * <p>Flyway is disabled so H2 can build the schema from entities — production
 * migrations use PostgreSQL-only syntax that H2 rejects.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class TeamStaffRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private TeamStaffRepository repository;

    @Test
    void findByTeamIdAndRoleWithUser_returnsHeadCoachWithHydratedUser() {
        // Seed a team, two users, and two staff rows — one HEAD_COACH, one ASSISTANT_COACH.
        Team team = em.persist(Team.builder().name("Bandits").build());

        User coachUser = em.persist(User.builder()
                .email("hcoach@test.com")
                .firstName("Head")
                .lastName("Coach")
                .build());

        User assistantUser = em.persist(User.builder()
                .email("acoach@test.com")
                .firstName("Asst")
                .lastName("Coach")
                .build());

        em.persist(TeamStaff.builder()
                .team(team)
                .user(coachUser)
                .role(TeamStaffRole.HEAD_COACH)
                .build());

        em.persist(TeamStaff.builder()
                .team(team)
                .user(assistantUser)
                .role(TeamStaffRole.ASSISTANT_COACH)
                .build());

        em.flush();
        em.clear(); // Evict all — forces query to load from DB.

        List<TeamStaff> results = repository.findByTeamIdAndRoleWithUser(
                team.getId(), TeamStaffRole.HEAD_COACH);

        assertThat(results).hasSize(1);

        TeamStaff headCoach = results.get(0);

        // Primary assertion: JOIN FETCH must have eagerly loaded the user.
        // Reading headCoach.getUser() without isInitialized would transparently
        // trigger a lazy SELECT while the session is still open — masking a
        // dropped JOIN FETCH. isInitialized proves the proxy is already resolved.
        assertThat(Hibernate.isInitialized(headCoach.getUser()))
                .as("user must be eager-fetched by JOIN FETCH").isTrue();

        // Secondary assertions: role filter and data integrity.
        assertThat(headCoach.getRole()).isEqualTo(TeamStaffRole.HEAD_COACH);
        assertThat(headCoach.getUser().getEmail()).isEqualTo("hcoach@test.com");
    }

    @Test
    void findByTeamIdAndRoleWithUser_returnsEmptyWhenNoHeadCoach() {
        Team team = em.persist(Team.builder().name("Empty Team").build());

        User assistantUser = em.persist(User.builder()
                .email("aonly@test.com")
                .build());

        em.persist(TeamStaff.builder()
                .team(team)
                .user(assistantUser)
                .role(TeamStaffRole.ASSISTANT_COACH)
                .build());

        em.flush();
        em.clear();

        List<TeamStaff> results = repository.findByTeamIdAndRoleWithUser(
                team.getId(), TeamStaffRole.HEAD_COACH);

        assertThat(results).isEmpty();
    }

    @Test
    void findByTeamIdAndRoleWithUser_returnsBothRowsWhenTwoHeadCoachesExist() {
        // Simulates data-corruption scenario: two HEAD_COACH rows on the same team
        // (possible due to missing unique constraint on (team_id, role)).
        // The query must return all matching rows — the listener picks the first
        // and emits a warn-level log rather than throwing IncorrectResultSizeDataAccessException.
        Team team = em.persist(Team.builder().name("Corrupted Team").build());

        User coach1 = em.persist(User.builder()
                .email("coach1@test.com")
                .firstName("First")
                .lastName("Coach")
                .build());

        User coach2 = em.persist(User.builder()
                .email("coach2@test.com")
                .firstName("Second")
                .lastName("Coach")
                .build());

        em.persist(TeamStaff.builder()
                .team(team)
                .user(coach1)
                .role(TeamStaffRole.HEAD_COACH)
                .build());

        em.persist(TeamStaff.builder()
                .team(team)
                .user(coach2)
                .role(TeamStaffRole.HEAD_COACH)
                .build());

        em.flush();
        em.clear();

        List<TeamStaff> results = repository.findByTeamIdAndRoleWithUser(
                team.getId(), TeamStaffRole.HEAD_COACH);

        assertThat(results).hasSize(2);
        assertThat(results).allMatch(s -> s.getRole() == TeamStaffRole.HEAD_COACH);
        // Both users must be eagerly loaded.
        assertThat(results).allMatch(s -> Hibernate.isInitialized(s.getUser()));
    }

    @Test
    void findAllWithUserAndTeam_eagerFetchesUserAndTeam() {
        Team team = em.persist(Team.builder().name("Bandits").build());
        User coach = em.persist(User.builder().email("hc@test.com").firstName("Head").lastName("Coach").build());
        em.persist(TeamStaff.builder().team(team).user(coach).role(TeamStaffRole.HEAD_COACH).build());

        em.flush();
        em.clear();

        List<TeamStaff> results = repository.findAllWithUserAndTeam();

        assertThat(results).hasSize(1);
        assertThat(Hibernate.isInitialized(results.get(0).getUser()))
                .as("user must be eager-fetched by JOIN FETCH").isTrue();
        assertThat(Hibernate.isInitialized(results.get(0).getTeam()))
                .as("team must be eager-fetched by JOIN FETCH").isTrue();
        assertThat(results.get(0).getUser().getEmail()).isEqualTo("hc@test.com");
        assertThat(results.get(0).getTeam().getName()).isEqualTo("Bandits");
    }
}
