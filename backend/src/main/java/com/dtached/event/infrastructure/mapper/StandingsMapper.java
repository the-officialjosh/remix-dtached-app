package com.dtached.event.infrastructure.mapper;

import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.domain.entity.StandingsEntry;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper for {@link StandingsEntry} → {@link StandingsRowDTO}.
 *
 * <p>Rank cannot be sourced from the entity — it's an index assigned after
 * the service sorts entries per division. Callers therefore receive a row
 * with {@code rank = 0} and must set it post-mapping. Issue #748.
 */
@Mapper(componentModel = "spring")
public interface StandingsMapper {

    @Mapping(target = "rank", ignore = true)
    @Mapping(source = "team.id", target = "teamId")
    @Mapping(source = "team.name", target = "teamName")
    @Mapping(source = "w", target = "wins")
    @Mapping(source = "l", target = "losses")
    @Mapping(source = "t", target = "ties")
    @Mapping(source = "gp", target = "gamesPlayed")
    @Mapping(source = "pf", target = "pointsFor")
    @Mapping(source = "pa", target = "pointsAgainst")
    @Mapping(source = "pd", target = "pointsDifferential")
    @Mapping(source = "pts", target = "tournamentPoints")
    @Mapping(source = "winPct", target = "winPct")
    @Mapping(source = "seed", target = "seed")
    @Mapping(source = "manualSeedOverride", target = "manualSeedOverride")
    StandingsRowDTO toRowDTO(StandingsEntry entry);
}
