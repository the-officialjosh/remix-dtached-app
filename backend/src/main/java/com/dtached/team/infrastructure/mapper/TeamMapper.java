package com.dtached.team.infrastructure.mapper;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.api.response.PendingMembershipDTO;
import com.dtached.team.api.response.CoachTeamDTO;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.api.response.TeamStaffMemberDTO;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.shared.domain.enums.TeamStaffRole;
import org.mapstruct.*;

import java.util.List;
import com.dtached.player.infrastructure.mapper.PlayerMapper;

@Mapper(componentModel = "spring", uses = {PlayerMapper.class})
public interface TeamMapper {

    @Mapping(target = "type", constant = "player")
    @Mapping(target = "role", ignore = true)
    PendingMembershipDTO pendingPlayer(Player player);

    @Mapping(target = "type", constant = "coach")
    @Mapping(target = "firstName", source = "user.firstName")
    @Mapping(target = "lastName", source = "user.lastName")
    PendingMembershipDTO pendingCoach(TeamStaff staff);


    @Mapping(source = "logoUrl", target = "logo")
    @Mapping(target = "coachName", expression = "java(getHeadCoachName(team))")
    @Mapping(target = "coachPhoto", ignore = true)
    @Mapping(source = "players", target = "roster")
    @Mapping(target = "staffMembers", expression = "java(mapStaffMembers(team))")
    TeamDTO toDTO(Team team);

    List<TeamDTO> toDTOList(List<Team> teams);

    @Mapping(target = "role", source = "role")
    CoachTeamDTO toCoachTeamDTO(Team team, String role);

    default String getHeadCoachName(Team team) {
        if (team == null || team.getStaff() == null) return null;
        return team.getStaff().stream()
                .filter(s -> s.getRole() == TeamStaffRole.HEAD_COACH)
                .findFirst()
                .map(s -> {
                    if (s.getUser() == null) return null;
                    return s.getUser().getFirstName() + " " + s.getUser().getLastName();
                })
                .orElse(null);
    }

    default List<TeamStaffMemberDTO> mapStaffMembers(Team team) {
        if (team == null || team.getStaff() == null) return List.of();
        return team.getStaff().stream()
                .map(this::toStaffMemberDTO)
                .toList();
    }

    default TeamStaffMemberDTO toStaffMemberDTO(TeamStaff staff) {
        if (staff == null || staff.getUser() == null) {
            return null;
        }
        return TeamStaffMemberDTO.builder()
                .id(staff.getId())
                .userId(staff.getUser().getId())
                .firstName(staff.getUser().getFirstName())
                .lastName(staff.getUser().getLastName())
                .email(staff.getUser().getEmail())
                .role(staff.getRole() != null ? staff.getRole().name() : null)
                .photoUrl(staff.getUser().getPhotoUrl())
                .build();
    }
}
