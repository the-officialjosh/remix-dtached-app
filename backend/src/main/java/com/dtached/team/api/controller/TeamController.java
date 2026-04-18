package com.dtached.team.api.controller;

import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.application.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teams")
@RequiredArgsConstructor
public class TeamController {

    private final TeamService teamService;

    @GetMapping
    public List<TeamDTO> getTeams(@RequestParam(defaultValue = "7v7") String type) {
        return teamService.getTeamsByType(type);
    }
}
