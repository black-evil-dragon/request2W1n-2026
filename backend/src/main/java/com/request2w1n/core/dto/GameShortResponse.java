package com.request2w1n.core.dto;


import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.GameMode;

import java.time.LocalDateTime;

/**
 * Краткая карточка партии для лобби.
 */
public record GameShortResponse(
    Long id,
    int size,
    GameMode mode,
    Long blackPlayerId,
    LocalDateTime createdAt
) {

    public static GameShortResponse from(Game game) {
        return new GameShortResponse(
            game.getId(),
            game.getSize(),
            game.getMode(),
            game.getBlackPlayer() == null ? null : game.getBlackPlayer().getId(),
            game.getCreatedAt()
        );
    }
}
