package com.request2w1n.core.dto;


import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.GameMode;

import java.time.LocalDateTime;

/**
 * Краткая карточка партии для лобби.
 */
public record GameShortResponse(
    Long id,
    int size,
    GameMode mode,
    Long creatorId,
    String creatorEmail,
    int creatorRating,
    LocalDateTime createdAt
) {
    public static GameShortResponse from(Game game) {
        User creator = game.getBlackPlayer() != null ? game.getBlackPlayer() : game.getRedPlayer();
        return new GameShortResponse(
            game.getId(),
            game.getSize(),
            game.getMode(),
            creator == null ? null : creator.getId(),
            creator == null ? null : creator.getEmail(),
            creator == null ? 1000 : creator.getRating(),
            game.getCreatedAt()
        );
    }
}