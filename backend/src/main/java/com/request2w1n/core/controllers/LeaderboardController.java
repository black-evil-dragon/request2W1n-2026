package com.request2w1n.core.controllers;

import com.request2w1n.core.dto.LeaderboardEntryResponse;
import com.request2w1n.core.services.GameService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/leaderboard")
public class LeaderboardController {

    private final GameService gameService;

    @GetMapping
    public List<LeaderboardEntryResponse> leaderboard() {
        return gameService.leaderboard();
    }
}