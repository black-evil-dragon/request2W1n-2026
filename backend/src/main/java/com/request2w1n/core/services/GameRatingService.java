package com.request2w1n.core.services;

import com.request2w1n.core.dto.LeaderboardEntryResponse;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.User;
import com.request2w1n.core.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Service
public class GameRatingService {
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    /**
     * Таблица лидеров (топ-20 по рейтингу).
     */
    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> leaderboard() {
        return userRepository.findAllByOrderByRatingDesc(PageRequest.of(0, 20)).stream()
                .map(LeaderboardEntryResponse::from)
                .toList();
    }

    int ratingGap(Game game, int myRating) {
        User creator = game.getBlackPlayer() != null ? game.getBlackPlayer() : game.getRedPlayer();
        if (creator == null) {
            return Integer.MAX_VALUE;
        }
        return Math.abs(creator.getRating() - myRating);
    }

    void applyElo(Game game) {
        User black = game.getBlackPlayer();
        User red = game.getRedPlayer();
        int ratingA = black.getRating();
        int ratingB = red.getRating();
        double expectedBlack = 1.0 / (1.0 + Math.pow(10.0, (ratingB - ratingA) / 400.0));
        double expectedRed = 1.0 - expectedBlack;
        double scoreBlack = switch (game.getWinner()) {
            case BLACK -> 1.0;
            case RED -> 0.0;
            case DRAW -> 0.5;
        };
        double scoreRed = 1.0 - scoreBlack;
        black.setRating(Math.max(0, ratingA + (int) Math.round(30 * (scoreBlack - expectedBlack))));
        red.setRating(Math.max(0, ratingB + (int) Math.round(30 * (scoreRed - expectedRed))));
    }

    int ratingOf(Long userId) {
        return currentUserService.getById(userId).getRating();
    }
}