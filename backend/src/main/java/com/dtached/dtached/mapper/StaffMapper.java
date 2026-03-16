package com.dtached.dtached.mapper;

import com.dtached.dtached.dto.*;
import com.dtached.dtached.model.*;
import org.mapstruct.*;

import java.util.List;

@Mapper(componentModel = "spring")
public interface StaffMapper {

    // ─── Player list ───

    @Mapping(source = "user.email", target = "email")
    @Mapping(source = "team.name", target = "team")
    StaffPlayerDTO toStaffPlayerDTO(Player player);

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

    @Mapping(target = "name", expression = "java((user.getFirstName() != null ? user.getFirstName() : \"\") + \" \" + (user.getLastName() != null ? user.getLastName() : \"\"))")
    @Mapping(target = "role", expression = "java(user.getRole() != null ? user.getRole().name() : null)")
    StaffRecentUserDTO toStaffRecentUserDTO(User user);

    List<StaffRecentUserDTO> toStaffRecentUserDTOList(List<User> users);
}
