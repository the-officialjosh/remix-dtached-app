package com.dtached.team.infrastructure.mapper;


import com.dtached.team.api.response.ScoringPlayerDTO;
import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.event.domain.entity.Game;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.admin.api.response.StaffDashboardDTO;
import com.dtached.admin.api.response.StaffPlayerDTO;
import com.dtached.admin.api.response.StaffTeamDTO;
import com.dtached.admin.api.response.StaffGameDTO;
import com.dtached.admin.api.response.StaffCoachAppDTO;
import com.dtached.event.domain.entity.*;
import org.mapstruct.*;

import java.util.List;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

@Mapper(componentModel = "spring")
public interface StaffMapper {

    // ─── Player list ───

    @Mapping(source = "user.email", target = "email")
    @Mapping(source = "team.name", target = "team")
    StaffPlayerDTO toStaffPlayerDTO(Player player);

    ScoringPlayerDTO toScoringPlayerDTO(Player player);

    List<StaffPlayerDTO> toStaffPlayerDTOList(List<Player> players);

    // ─── Team list ───

    @Mapping(source = "teamTag", target = "abbreviation")
    @Mapping(target = "playerCount", expression = "java(team.getPlayers() != null ? team.getPlayers().size() : 0)")
    StaffTeamDTO toStaffTeamDTO(Team team);

    List<StaffTeamDTO> toStaffTeamDTOList(List<Team> teams);

    // ─── Game list ───

    @Mapping(source = "homeTeam.name", target = "homeTeam")
    @Mapping(source = "awayTeam.name", target = "awayTeam")
    @Mapping(source = "startTime", target = "gameDate")
    StaffGameDTO toStaffGameDTO(Game game);

    List<StaffGameDTO> toStaffGameDTOList(List<Game> games);

    // ─── Coach app list ───

    StaffCoachAppDTO toStaffCoachAppDTO(CoachApplication app);

    List<StaffCoachAppDTO> toStaffCoachAppDTOList(List<CoachApplication> apps);

    // ─── Recent user activity ───

    /**
     * Maps {@link User} to the unified {@link ActivityFeedItemDTO} used by
     * both the admin dashboard feed and the staff recent-activity list.
     * Fixed {@code type="registration"} for staff contract stability
     * (previous {@code StaffRecentUserDTO} had no type field; frontend
     * tolerates the extra key).
     */
    @Mapping(target = "type", constant = "registration")
    @Mapping(target = "name", expression = "java((user.getFirstName() != null ? user.getFirstName() : \"\") + \" \" + (user.getLastName() != null ? user.getLastName() : \"\"))")
    @Mapping(target = "role", expression = "java(user.getRole() != null ? user.getRole().name() : null)")
    ActivityFeedItemDTO toRecentUserActivityDTO(User user);

    List<ActivityFeedItemDTO> toRecentUserActivityDTOList(List<User> users);
}
