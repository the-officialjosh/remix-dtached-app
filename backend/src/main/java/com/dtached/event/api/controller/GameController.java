package com.dtached.event.api.controller;

import com.dtached.event.api.response.GameDTO;
import com.dtached.event.application.service.GameService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;

    @GetMapping("/games")
    public List<GameDTO> getGames(@RequestParam(defaultValue = "7v7") String type) {
        return gameService.getGamesByType(type);
    }
}
