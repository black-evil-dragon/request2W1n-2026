package com.request2w1n.core.game;

import java.util.UUID;

/** Внутренний контракт: стартовые рейтинги никогда не отправляются клиенту. */
public record RankedGameStart(
        UUID matchId,
        UUID roomId,
        Long firstPlayerId,
        Long secondPlayerId,
        int firstRating,
        int secondRating,
        int boardSize,
        int timeMinutes) {}
