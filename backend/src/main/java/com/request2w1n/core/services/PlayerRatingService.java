package com.request2w1n.core.services;

import com.request2w1n.core.dto.RankedHistoryDto;
import com.request2w1n.core.dto.RatingDto;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.models.PlayerRating;
import com.request2w1n.core.models.User;
import com.request2w1n.core.repositorues.*;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class PlayerRatingService {
    private static final int CALIBRATION_GAMES = 3;
    private final PlayerRatingRepository ratings;
    private final RankedMatchRepository matches;
    private final EntityManager entityManager;

    public RatingDto profile(Long userId) {
        PlayerRating rating = internal(userId);
        boolean calibrating = rating.getPlayed() < CALIBRATION_GAMES;
        return new RatingDto(
                calibrating,
                rating.getPlayed(),
                CALIBRATION_GAMES,
                calibrating ? null : rating.getRating());
    }

    /** Для серверных сервисов; DTO профиля всегда скрывает рейтинг до третьей игры. */
    public PlayerRating internal(Long userId) {
        User user = entityManager.find(User.class, userId, LockModeType.PESSIMISTIC_WRITE);
        if (user == null) throw ApiException.notFound("Пользователь не найден");
        return ratings.findById(userId).orElseGet(() -> ratings.save(new PlayerRating(userId)));
    }

    public List<RankedHistoryDto> history(Long userId, int page) {
        boolean hidden = internal(userId).getPlayed() < CALIBRATION_GAMES;
        return matches.findHistory(userId, PageRequest.of(page, 20)).stream()
                .map(
                        match -> {
                            boolean first = match.getFirstPlayerId().equals(userId);
                            String result =
                                    userId.equals(match.getAbandonedBy())
                                            ? "ABANDONED"
                                            : match.getWinnerId() == null
                                                    ? "DRAW"
                                                    : userId.equals(match.getWinnerId())
                                                            ? "WIN"
                                                            : "LOSS";
                            return new RankedHistoryDto(
                                    match.getId(),
                                    match.getRoomId(),
                                    result,
                                    first ? match.getFirstArea() : match.getSecondArea(),
                                    hidden
                                            ? null
                                            : first
                                                    ? match.getFirstDelta()
                                                    : match.getSecondDelta(),
                                    match.getFinishedAt());
                        })
                .toList();
    }
}
