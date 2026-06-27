package com.dtached.event.application.service;

import com.dtached.event.api.response.PublicScheduleResponse;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventScheduleItem;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.FieldCondition;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.entity.Venue;
import java.util.Map;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.EventScheduleItemRepository;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Unit test for {@link PublicScheduleService}.
 *
 * <p>Seeds games across two dates and two fields and verifies: day grouping,
 * per-day chronological sort, day-ASC sort, exclusion of games with null
 * startTime and CANCELLED / POSTPONED statuses, and team/field/division
 * projection. Issue #726 — Tournament v2 A.4.
 */
@ExtendWith(MockitoExtension.class)
class PublicScheduleServiceTest {

    @Mock private EventRepository eventRepository;
    @Mock private GameRepository gameRepository;
    @Mock private EventScheduleItemRepository scheduleItemRepository;

    @InjectMocks private PublicScheduleService service;

    private TournamentEvent event;
    private Team alpha;
    private Team bravo;
    private Team charlie;
    private Field fieldA;
    private Field fieldB;
    private EventDivision elite;

    @BeforeEach
    void setUp() {
        event = TournamentEvent.builder().name("Summer Cup").status("PUBLISHED").build();
        event.setId(1L);

        alpha = team(10L, "Alpha", "https://cdn/alpha.png");
        bravo = team(11L, "Bravo", "https://cdn/bravo.png");
        charlie = team(12L, "Charlie", null);

        fieldA = Field.builder().name("Field A").location("North side").build();
        fieldA.setId(100L);
        fieldB = Field.builder().name("Field B").location(null).build();
        fieldB.setId(101L);

        elite = EventDivision.builder().event(event).name("Elite").build();
        elite.setId(500L);
    }

    private Team team(long id, String name, String logo) {
        Team t = Team.builder().name(name).logoUrl(logo).build();
        t.setId(id);
        return t;
    }

    private Game game(long id, Team home, Team away, Field f, EventDivision div,
                      LocalDateTime start, String status) {
        Game g = Game.builder()
                .homeTeam(home).awayTeam(away)
                .fieldEntity(f)
                .division(div)
                .event(event)
                .startTime(start)
                .status(status)
                .homeScore(0).awayScore(0)
                .build();
        g.setId(id);
        return g;
    }

    @Test
    void getSchedule_returns404WhenEventMissing() {
        when(eventRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getSchedule(999L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("event_not_found");
    }

    @Test
    void getSchedule_returns404WhenEventIdNull() {
        assertThatThrownBy(() -> service.getSchedule(null))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void getSchedule_groupsGamesByDate_ascending_andSortsWithinDay() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        // Day 2 game, Day 1 late game, Day 1 early game — intentionally out of order.
        Game day2 = game(3L, alpha, bravo, fieldA, elite,
                LocalDateTime.of(2026, 6, 28, 9, 0), "SCHEDULED");
        Game day1Late = game(2L, bravo, charlie, fieldB, elite,
                LocalDateTime.of(2026, 6, 27, 14, 0), "LIVE");
        Game day1Early = game(1L, alpha, charlie, fieldA, elite,
                LocalDateTime.of(2026, 6, 27, 9, 0), "SCHEDULED");
        when(gameRepository.findByEventId(1L))
                .thenReturn(List.of(day2, day1Late, day1Early));

        PublicScheduleResponse response = service.getSchedule(1L);

        assertThat(response.getEventId()).isEqualTo(1L);
        assertThat(response.getEventName()).isEqualTo("Summer Cup");
        assertThat(response.getDays()).hasSize(2);

        // Day 1 first.
        assertThat(response.getDays().get(0).getDate()).isEqualTo(LocalDate.of(2026, 6, 27));
        List<PublicScheduleResponse.PublicScheduleGame> day1Games =
                response.getDays().get(0).getGames();
        assertThat(day1Games).hasSize(2);
        // Sorted by startTime ASC within the day.
        assertThat(day1Games.get(0).getId()).isEqualTo(1L);
        assertThat(day1Games.get(1).getId()).isEqualTo(2L);

        // Day 2.
        assertThat(response.getDays().get(1).getDate()).isEqualTo(LocalDate.of(2026, 6, 28));
        assertThat(response.getDays().get(1).getGames()).hasSize(1);
        assertThat(response.getDays().get(1).getGames().get(0).getId()).isEqualTo(3L);
    }

    @Test
    void getSchedule_dropsGamesWithNullStartTime() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        Game scheduled = game(1L, alpha, bravo, fieldA, elite,
                LocalDateTime.of(2026, 6, 27, 9, 0), "SCHEDULED");
        Game noStart = game(2L, alpha, bravo, fieldA, elite, null, "SCHEDULED");
        when(gameRepository.findByEventId(1L)).thenReturn(List.of(scheduled, noStart));

        PublicScheduleResponse response = service.getSchedule(1L);
        assertThat(response.getDays()).hasSize(1);
        assertThat(response.getDays().get(0).getGames()).hasSize(1);
        assertThat(response.getDays().get(0).getGames().get(0).getId()).isEqualTo(1L);
    }

    @Test
    void getSchedule_dropsCancelledAndPostponed_caseInsensitive() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        Game live = game(1L, alpha, bravo, fieldA, elite,
                LocalDateTime.of(2026, 6, 27, 9, 0), "LIVE");
        Game cancelled = game(2L, alpha, charlie, fieldA, elite,
                LocalDateTime.of(2026, 6, 27, 10, 0), "cancelled");
        Game postponed = game(3L, bravo, charlie, fieldA, elite,
                LocalDateTime.of(2026, 6, 27, 11, 0), "POSTPONED");
        when(gameRepository.findByEventId(1L))
                .thenReturn(List.of(live, cancelled, postponed));

        PublicScheduleResponse response = service.getSchedule(1L);
        assertThat(response.getDays()).hasSize(1);
        assertThat(response.getDays().get(0).getGames()).hasSize(1);
        assertThat(response.getDays().get(0).getGames().get(0).getStatus()).isEqualTo("LIVE");
    }

    @Test
    void getSchedule_projectsTeamFieldDivisionMetadata() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        Game g = game(1L, alpha, bravo, fieldA, elite,
                LocalDateTime.of(2026, 6, 27, 9, 0), "SCHEDULED");
        g.setHomeScore(14);
        g.setAwayScore(7);
        g.setRoundLabel("Pool A");
        g.setGameNumber(12);
        when(gameRepository.findByEventId(1L)).thenReturn(List.of(g));

        PublicScheduleResponse.PublicScheduleGame dto =
                service.getSchedule(1L).getDays().get(0).getGames().get(0);

        assertThat(dto.getHomeTeam().getId()).isEqualTo(10L);
        assertThat(dto.getHomeTeam().getName()).isEqualTo("Alpha");
        assertThat(dto.getHomeTeam().getLogo()).isEqualTo("https://cdn/alpha.png");
        assertThat(dto.getAwayTeam().getId()).isEqualTo(11L);
        assertThat(dto.getAwayTeam().getLogo()).isEqualTo("https://cdn/bravo.png");
        assertThat(dto.getField().getId()).isEqualTo(100L);
        assertThat(dto.getField().getName()).isEqualTo("Field A");
        assertThat(dto.getField().getLocation()).isEqualTo("North side");
        assertThat(dto.getDivision().getId()).isEqualTo(500L);
        assertThat(dto.getDivision().getName()).isEqualTo("Elite");
        assertThat(dto.getHomeScore()).isEqualTo(14);
        assertThat(dto.getAwayScore()).isEqualTo(7);
        assertThat(dto.getRoundLabel()).isEqualTo("Pool A");
        assertThat(dto.getGameNumber()).isEqualTo(12);
    }

    @Test
    void getSchedule_fallsBackToFreeformFieldWhenFieldEntityNull() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        Game g = Game.builder()
                .homeTeam(alpha).awayTeam(bravo)
                .event(event)
                .startTime(LocalDateTime.of(2026, 6, 27, 9, 0))
                .status("SCHEDULED")
                .field("Side Pitch")
                .homeScore(0).awayScore(0)
                .build();
        g.setId(1L);
        when(gameRepository.findByEventId(1L)).thenReturn(List.of(g));

        PublicScheduleResponse.ScheduleFieldRef field =
                service.getSchedule(1L).getDays().get(0).getGames().get(0).getField();
        assertThat(field).isNotNull();
        assertThat(field.getId()).isNull();
        assertThat(field.getName()).isEqualTo("Side Pitch");
    }

    @Test
    void getSchedule_includesAgendaItemsOnTheirDay() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(gameRepository.findByEventId(1L)).thenReturn(List.of());
        EventScheduleItem reg = EventScheduleItem.builder()
                .event(event).label("Registration").labelFr("Inscription")
                .startTime(LocalDateTime.of(2026, 6, 27, 13, 0)).sortOrder(0).build();
        when(scheduleItemRepository.findByEventIdOrderByStartTimeAscSortOrderAsc(1L))
                .thenReturn(List.of(reg));

        PublicScheduleResponse response = service.getSchedule(1L);

        assertThat(response.getDays()).hasSize(1);
        PublicScheduleResponse.ScheduleDay day = response.getDays().get(0);
        assertThat(day.getDate()).isEqualTo(LocalDate.of(2026, 6, 27));
        assertThat(day.getGames()).isEmpty();
        assertThat(day.getAgenda())
                .extracting(PublicScheduleResponse.PublicAgendaItem::getLabel)
                .containsExactly("Registration");
        assertThat(day.getAgenda().get(0).getLabelFr()).isEqualTo("Inscription");
    }

    @Test
    void getSchedule_projectsVenueAndFieldDetails_whenLinked() {
        // A.8 follow-up (#918) — schedule cards now expose field number,
        // condition, weather snapshot, and parent venue (name / amenities).
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        Venue venue = Venue.builder()
                .name("North Complex")
                .location("123 Sportsplex Ave")
                .capacity(2500)
                .amenities(Map.of("parking", true, "lights", true))
                .build();
        venue.setId(900L);

        Field richField = Field.builder()
                .name("North A")
                .fieldNumber(1)
                .fieldCondition(FieldCondition.GOOD)
                .weatherTempCelsius(24)
                .weatherHumidityPct(65)
                .lastConditionUpdateAt(LocalDateTime.of(2026, 6, 27, 8, 30))
                .venue(venue)
                .build();
        richField.setId(200L);

        Game g = game(1L, alpha, bravo, richField, elite,
                LocalDateTime.of(2026, 6, 27, 9, 0), "SCHEDULED");
        when(gameRepository.findByEventId(1L)).thenReturn(List.of(g));

        PublicScheduleResponse.ScheduleFieldRef ref =
                service.getSchedule(1L).getDays().get(0).getGames().get(0).getField();
        assertThat(ref).isNotNull();
        assertThat(ref.getId()).isEqualTo(200L);
        assertThat(ref.getName()).isEqualTo("North A");
        assertThat(ref.getFieldNumber()).isEqualTo(1);
        assertThat(ref.getCondition()).isEqualTo("GOOD");
        assertThat(ref.getWeatherTempCelsius()).isEqualTo(24);
        assertThat(ref.getWeatherHumidityPct()).isEqualTo(65);
        assertThat(ref.getLastConditionUpdateAt())
                .isEqualTo(LocalDateTime.of(2026, 6, 27, 8, 30));
        assertThat(ref.getVenue()).isNotNull();
        assertThat(ref.getVenue().getId()).isEqualTo(900L);
        assertThat(ref.getVenue().getName()).isEqualTo("North Complex");
        assertThat(ref.getVenue().getCapacity()).isEqualTo(2500);
        assertThat(ref.getVenue().getAmenities()).containsEntry("parking", true);
    }

    @Test
    void getSchedule_omitsVenueWhenFieldHasNoVenueLink() {
        // Legacy event-scoped fields don't link to a venue — venue stays null.
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        Game g = game(1L, alpha, bravo, fieldA, elite,
                LocalDateTime.of(2026, 6, 27, 9, 0), "SCHEDULED");
        when(gameRepository.findByEventId(1L)).thenReturn(List.of(g));

        PublicScheduleResponse.ScheduleFieldRef ref =
                service.getSchedule(1L).getDays().get(0).getGames().get(0).getField();
        assertThat(ref.getVenue()).isNull();
        assertThat(ref.getCondition()).isNull();
        assertThat(ref.getWeatherTempCelsius()).isNull();
    }

    @Test
    void getSchedule_emptyWhenNoGames() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(gameRepository.findByEventId(1L)).thenReturn(List.of());

        PublicScheduleResponse response = service.getSchedule(1L);
        assertThat(response.getDays()).isEmpty();
    }
}
