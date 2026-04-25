package com.dtached.media.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.media.domain.entity.Livestream;
import com.dtached.media.domain.entity.LivestreamProvider;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@link LivestreamRepository} — issue #800.
 *
 * <p>Validates the custom {@code findLiveNow} JPQL (is_live = true filter)
 * and per-target lookups order by {@code startsAt DESC}.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class LivestreamRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private LivestreamRepository repository;

    @Test
    void findLiveNow_returnsOnlyLiveOrderedByStartsAtDesc() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(1))
                .endDate(LocalDate.now().plusDays(2))
                .build());

        LocalDateTime now = LocalDateTime.now();
        Livestream liveA = em.persist(Livestream.builder()
                .event(event).provider(LivestreamProvider.YOUTUBE)
                .url("https://yt/a").isLive(true).startsAt(now.minusMinutes(10))
                .build());
        Livestream liveB = em.persist(Livestream.builder()
                .event(event).provider(LivestreamProvider.TWITCH)
                .url("https://tw/b").isLive(true).startsAt(now.minusMinutes(2))
                .build());
        em.persist(Livestream.builder()
                .event(event).provider(LivestreamProvider.VIMEO)
                .url("https://vm/c").isLive(false).startsAt(now)
                .build());
        em.flush();
        em.clear();

        List<Livestream> results = repository.findLiveNow();
        assertThat(results).extracting(Livestream::getUrl)
                .containsExactly("https://tw/b", "https://yt/a");
    }

    @Test
    void findByGameId_orderedByStartsAtDesc() {
        Team home = em.persist(Team.builder().name("Home").build());
        Team away = em.persist(Team.builder().name("Away").build());
        Game game = em.persist(Game.builder().homeTeam(home).awayTeam(away).build());
        LocalDateTime now = LocalDateTime.now();
        em.persist(Livestream.builder()
                .game(game).provider(LivestreamProvider.CUSTOM)
                .url("https://c/1").startsAt(now.minusHours(2)).build());
        em.persist(Livestream.builder()
                .game(game).provider(LivestreamProvider.CUSTOM)
                .url("https://c/2").startsAt(now.minusMinutes(5)).build());
        em.flush();
        em.clear();

        List<Livestream> results = repository.findByGame_IdOrderByStartsAtDesc(game.getId());
        assertThat(results).extracting(Livestream::getUrl)
                .containsExactly("https://c/2", "https://c/1");
    }
}
