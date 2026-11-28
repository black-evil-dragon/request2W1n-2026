package com.request2w1n.core.services;

import com.request2w1n.core.dto.LeaderboardEntryResponse;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.repositories.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GameRatingService {
    private static final int ELO_FACTOR = 30;
    private final UserRepository users;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> leaderboard() {
        return users.findAllByOrderByRatingDescIdAsc(PageRequest.of(0, 20))
                .stream().map(LeaderboardEntryResponse::from).toList();
    }

    @Transactional
    public void applyResult(Game game) {
        if (game.getMode() != GameMode.ONLINE || game.getWinner() == null ||
                game.getBlackPlayer() == null || game.getRedPlayer() == null) return;
        Long blackId = game.getBlackPlayer().getId();
        Long redId = game.getRedPlayer().getId();
        var players = users.findForRatingUpdate(List.of(blackId, redId));
        var black = players.stream().filter(player -> player.getId().equals(blackId)).findFirst().orElseThrow();
        var red = players.stream().filter(player -> player.getId().equals(redId)).findFirst().orElseThrow();
        // The player can already be managed when two games finish at the same time.
        for (var player : players) entityManager.refresh(player, LockModeType.PESSIMISTIC_WRITE);
        int blackBefore = black.getRating();
        int redBefore = red.getRating();
        double score = switch (game.getWinner()) {
            case BLACK -> 1;
            case RED -> 0;
            case DRAW -> .5;
        };
        double expected = 1 / (1 + Math.pow(10, (redBefore - blackBefore) / 400.0));
        int delta = (int) Math.round(ELO_FACTOR * (score - expected));
        black.setRating(Math.max(0, blackBefore + delta));
        red.setRating(Math.max(0, redBefore - delta));
        game.setBlackRatingDelta(black.getRating() - blackBefore);
        game.setRedRatingDelta(red.getRating() - redBefore);
    }
}
