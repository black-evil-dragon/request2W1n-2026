package com.request2w1n.core.controllers;

import com.request2w1n.core.dto.LeaderboardEntryResponse;
import com.request2w1n.core.services.GameRatingService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class LeaderboardController {
    private final GameRatingService ratings;

    @GetMapping("/api/leaderboard")
    public List<LeaderboardEntryResponse> leaderboard() {
        return ratings.leaderboard();
    }
}
