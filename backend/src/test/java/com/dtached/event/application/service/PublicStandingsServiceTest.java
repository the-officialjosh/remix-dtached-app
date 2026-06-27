package com.dtached.event.application.service;

import com.dtached.event.api.response.DivisionStandingsDTO;
import com.dtached.event.api.response.PublicStandingsResponseDTO;
import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.mapper.StandingsMapper;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pure Mockito unit test for {@link PublicStandingsService}.
 *
 * <p>Verifies per-division ranking, tie-breaking order (pts → PD → winPct →
 * teamName), multi-division grouping (named + null), empty-list behaviour,
 * and the "most recent published event" fallback when no eventId supplied.
 * Issue #748.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PublicStandingsServiceTest {

    @Mock private StandingsEntryRepository standingsEntryRepository;
    @Mock private EventRepository eventRepository;
    @Mock private StandingsMapper standingsMapper;
    @Mock private GameRepository gameRepository;

    @InjectMocks private PublicStandingsService service;

    private TournamentEvent event;

    @BeforeEach
    void setUp() {
        event = TournamentEvent.builder().name("Summer Cup").status("PUBLISHED").build();
        event.setId(1L);

        // Delegate mapper to a real mapping so the service can sort by the DTO fields.
        when(standingsMapper.toRowDTO(any(StandingsEntry.class))).thenAnswer(inv -> {
            StandingsEntry e = inv.getArgument(0);
            return StandingsRowDTO.builder()
                    .teamId(e.getTeam() != null ? e.getTeam().getId() : null)
                    .teamName(e.getTeam() != null ? e.getTeam().getName() : null)
                    .wins(e.getW())
                    .losses(e.getL())
                    .ties(e.getT())
                    .gamesPlayed(e.getGp())
                    .pointsFor(e.getPf())
                    .pointsAgainst(e.getPa())
                    .pointsDifferential(e.getPd())
                    .tournamentPoints(e.getPts())
                    .winPct(e.getWinPct())
                    .seed(e.getSeed())
                    .build();
        });
    }

    private StandingsEntry entry(long teamId, String teamName, EventDivision div,
                                 int pts, int pd, String winPct) {
        Team team = Team.builder().name(teamName).build();
        team.setId(teamId);
        return StandingsEntry.builder()
                .event(event)
                .team(team)
                .division(div)
                .gp(0).w(0).l(0).t(0).pf(0).pa(0)
                .pd(pd).pts(pts)
                .winPct(new BigDecimal(winPct))
                .build();
    }

    @Test
    void ranks_teams_by_points_desc_within_division() {
        EventDivision div = EventDivision.builder().name("Elite").build();
        div.setId(10L);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(standingsEntryRepository.findByEventId(1L)).thenReturn(List.of(
                entry(1L, "Bravo", div, 6, 10, "0.6000"),
                entry(2L, "Alpha", div, 9, 5, "0.9000"),
                entry(3L, "Charlie", div, 3, -5, "0.3000")
        ));

        PublicStandingsResponseDTO res = service.getStandings(1L);
        DivisionStandingsDTO d = res.getDivisions().get(0);

        assertThat(d.getEntries()).extracting(StandingsRowDTO::getTeamName)
                .containsExactly("Alpha", "Bravo", "Charlie");
        assertThat(d.getEntries()).extracting(StandingsRowDTO::getRank)
                .containsExactly(1, 2, 3);
    }

    @Test
    void breaks_ties_by_differential_then_winPct_then_teamName() {
        EventDivision div = EventDivision.builder().name("Elite").build();
        div.setId(10L);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(standingsEntryRepository.findByEventId(1L)).thenReturn(List.of(
                // Same pts, differential tie-break puts Beta ahead of Alpha
                entry(1L, "Alpha", div, 6, 5, "0.6000"),
                entry(2L, "Beta",  div, 6, 10, "0.6000"),
                // Same pts + diff: winPct tie-break
                entry(3L, "Gamma", div, 3, 0, "0.5000"),
                entry(4L, "Delta", div, 3, 0, "0.7500"),
                // Same pts + diff + winPct: teamName asc
                entry(5L, "Zulu",   div, 3, 0, "0.5000"),
                entry(6L, "Yankee", div, 3, 0, "0.5000")
        ));

        PublicStandingsResponseDTO res = service.getStandings(1L);
        DivisionStandingsDTO d = res.getDivisions().get(0);

        assertThat(d.getEntries()).extracting(StandingsRowDTO::getTeamName)
                .containsExactly("Beta", "Alpha", "Delta", "Gamma", "Yankee", "Zulu");
    }

    @Test
    void groups_entries_by_division_with_null_bucket() {
        EventDivision elite = EventDivision.builder().name("Elite").build();
        elite.setId(10L);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(standingsEntryRepository.findByEventId(1L)).thenReturn(List.of(
                entry(1L, "Alpha", elite, 6, 5, "0.6000"),
                entry(2L, "Bravo", null, 3, 0, "0.3000")
        ));

        PublicStandingsResponseDTO res = service.getStandings(1L);

        assertThat(res.getDivisions()).hasSize(2);
        assertThat(res.getDivisions().get(0).getDivisionName()).isEqualTo("Elite");
        assertThat(res.getDivisions().get(1).getDivisionId()).isNull();
        assertThat(res.getDivisions().get(1).getDivisionName()).isNull();
    }

    @Test
    void empty_entries_returns_empty_divisions() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(standingsEntryRepository.findByEventId(1L)).thenReturn(List.of());

        PublicStandingsResponseDTO res = service.getStandings(1L);
        assertThat(res.getDivisions()).isEmpty();
        assertThat(res.getUpdatedAt()).isNull();
        assertThat(res.getEventName()).isEqualTo("Summer Cup");
    }

    @Test
    void falls_back_to_most_recent_published_event_when_id_omitted() {
        TournamentEvent older = TournamentEvent.builder().name("Old").status("PUBLISHED").build();
        older.setId(99L);
        when(eventRepository.findByStatusOrderByStartDateDesc("PUBLISHED"))
                .thenReturn(List.of(event, older));
        when(standingsEntryRepository.findByEventId(1L)).thenReturn(List.of());

        PublicStandingsResponseDTO res = service.getStandings(null);
        assertThat(res.getEventId()).isEqualTo(1L);
        assertThat(res.getEventName()).isEqualTo("Summer Cup");
    }

    @Test
    void no_published_event_throws_404() {
        when(eventRepository.findByStatusOrderByStartDateDesc("PUBLISHED"))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service.getStandings(null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("no_published_event");
    }

    // ─── #970: list all teams at 0-0 + prefer the event that has games ───

    private EventDivision division(long id, String name) {
        EventDivision d = EventDivision.builder().name(name).build();
        d.setId(id);
        return d;
    }

    private Team team(long id, String name) {
        Team t = Team.builder().name(name).build();
        t.setId(id);
        return t;
    }

    private Game game(Team home, Team away, EventDivision div) {
        return Game.builder().event(event).homeTeam(home).awayTeam(away).division(div)
                .startTime(java.time.LocalDateTime.of(2026, 6, 28, 10, 0)).status("SCHEDULED").build();
    }

    @Test
    void getStandings_addsZeroZeroRowsForScheduledTeamsWithNoEntry() {
        EventDivision u16 = division(11L, "16U");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(standingsEntryRepository.findByEventId(1L)).thenReturn(List.of()); // nothing played yet
        when(gameRepository.findByEventId(1L)).thenReturn(List.of(
                game(team(23L, "DH Boyz"), team(9L, "Most Wanted"), u16)));

        PublicStandingsResponseDTO res = service.getStandings(1L);

        assertThat(res.getDivisions()).hasSize(1);
        DivisionStandingsDTO div = res.getDivisions().get(0);
        assertThat(div.getDivisionName()).isEqualTo("16U");
        assertThat(div.getEntries()).extracting(StandingsRowDTO::getTeamName)
                .containsExactlyInAnyOrder("DH Boyz", "Most Wanted");
        assertThat(div.getEntries()).allSatisfy(r -> assertThat(r.getGamesPlayed()).isZero());
    }

    @Test
    void getStandings_nullEventId_prefersPublishedEventThatHasGames() {
        TournamentEvent comp = TournamentEvent.builder().name("OL vs DL").status("PUBLISHED").build();
        comp.setId(6L);
        // Published list has the competition first, then the real tournament (event id 1).
        when(eventRepository.findByStatusOrderByStartDateDesc("PUBLISHED")).thenReturn(List.of(comp, event));
        when(gameRepository.existsByEventId(6L)).thenReturn(false); // competition: no games
        when(gameRepository.existsByEventId(1L)).thenReturn(true);   // tournament: has games
        when(standingsEntryRepository.findByEventId(1L)).thenReturn(List.of());

        PublicStandingsResponseDTO res = service.getStandings(null);

        assertThat(res.getEventId()).isEqualTo(1L); // skipped #6, landed on the games event
    }
}
