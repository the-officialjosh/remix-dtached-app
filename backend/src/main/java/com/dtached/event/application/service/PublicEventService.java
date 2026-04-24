package com.dtached.event.application.service;

import com.dtached.event.api.response.PublicEventResponse;
import com.dtached.event.api.response.PublicEventResponse.PublicGame;
import com.dtached.event.api.response.PublicEventResponse.PublicStanding;
import com.dtached.event.api.response.PublicEventResponse.PublicTeamSummary;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;

/**
 * Read-only aggregate loader for {@code GET /api/public/events/{slug}}.
 * Composes schedule / standings / teams / media payloads for the public
 * event page. No authentication, no privacy-gated fields (events are
 * organizer-curated metadata).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicEventService {

    private final EventRepository eventRepository;
    private final GameRepository gameRepository;
    private final StandingsEntryRepository standingsRepository;
    private final TeamRepository teamRepository;

    public PublicEventResponse getBySlug(String slug) {
        TournamentEvent event = eventRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "event not found"));

        List<PublicGame> schedule = gameRepository.findAll().stream()
                .filter(g -> g.getEvent() != null && g.getEvent().getId().equals(event.getId()))
                .sorted(Comparator.comparing(Game::getStartTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toPublicGame)
                .toList();

        List<PublicStanding> standings = standingsRepository.findByEventId(event.getId()).stream()
                .sorted(Comparator.comparingInt(StandingsEntry::getPts).reversed())
                .map(this::toPublicStanding)
                .toList();

        // TODO(follow-up): replace with a real join via event_registrations once the
        // registration -> team -> event graph is queryable from this module.
        List<PublicTeamSummary> teams = teamRepository.findAll().stream()
                .map(this::toPublicTeamSummary)
                .toList();

        return PublicEventResponse.builder()
                .id(event.getId())
                .slug(event.getSlug())
                .name(event.getName())
                .nameFr(event.getNameFr())
                .description(event.getDescription())
                .descriptionFr(event.getDescriptionFr())
                .location(event.getLocation())
                .city(event.getCity())
                .provinceState(event.getProvinceState())
                .startDate(event.getStartDate() == null ? null : event.getStartDate().toString())
                .endDate(event.getEndDate() == null ? null : event.getEndDate().toString())
                .format(event.getFormat())
                .status(event.getStatus())
                .eventType(event.getEventType())
                .bannerUrl(event.getBannerUrl())
                .schedule(schedule)
                .standings(standings)
                .teams(teams)
                .media(List.of())
                .build();
    }

    private PublicGame toPublicGame(Game g) {
        String fieldName = null;
        if (g.getFieldEntity() != null) {
            fieldName = g.getFieldEntity().getName();
        } else if (g.getField() != null) {
            fieldName = g.getField();
        }
        return PublicGame.builder()
                .id(g.getId())
                .homeTeamName(g.getHomeTeam() == null ? null : g.getHomeTeam().getName())
                .awayTeamName(g.getAwayTeam() == null ? null : g.getAwayTeam().getName())
                .homeScore(g.getHomeScore())
                .awayScore(g.getAwayScore())
                .status(g.getStatus())
                .kickoffAt(g.getStartTime() == null ? null : g.getStartTime().toString())
                .fieldName(fieldName)
                .build();
    }

    private PublicStanding toPublicStanding(StandingsEntry s) {
        Team t = s.getTeam();
        return PublicStanding.builder()
                .teamName(t == null ? null : t.getName())
                .teamSlug(t == null ? null : t.getSlug())
                .gp(s.getGp())
                .wins(s.getW())
                .losses(s.getL())
                .ties(s.getT())
                .pts(s.getPts())
                .pf(s.getPf())
                .pa(s.getPa())
                .pd(s.getPd())
                .build();
    }

    private PublicTeamSummary toPublicTeamSummary(Team t) {
        return PublicTeamSummary.builder()
                .id(t.getId())
                .slug(t.getSlug())
                .name(t.getName())
                .logoUrl(t.getLogoUrl())
                .city(t.getCity())
                .build();
    }
}
