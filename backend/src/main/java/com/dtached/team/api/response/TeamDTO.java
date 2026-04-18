package com.dtached.team.api.response;

import lombok.*;

import java.util.List;
import com.dtached.team.api.response.TeamStaffMemberDTO;
import com.dtached.player.api.response.PlayerDTO;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class TeamDTO {
    private Long id;
    private String name;
    private String type;
    private String logo;
    private String coachName;
    private String coachPhoto;
    private Integer gp;
    private Integer wins;
    private Integer losses;
    private Integer ties;
    private Integer pts;
    private Integer pf;
    private Integer pa;
    private Integer pd;
    private String city;
    private String provinceState;
    private String bio;
    private String teamTag;
    private Boolean rosterLocked;
    private String status;
    private String bannerUrl;
    private List<PlayerDTO> roster;
    private List<TeamStaffMemberDTO> staffMembers;
}
