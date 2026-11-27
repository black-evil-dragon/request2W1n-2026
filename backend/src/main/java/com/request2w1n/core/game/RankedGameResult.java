package com.request2w1n.core.game;

import java.util.UUID;

/** Итог от серверного движка; клиентского эндпоинта приёма результатов нет. */
public record RankedGameResult(
        UUID matchId,
        Long winnerId,
        Long abandonedBy,
        double firstArea,
        double secondArea,
        FinishReason reason) {
    public enum FinishReason {
        TERRITORY,
        SURRENDER,
        TIMEOUT,
        ABANDONED,
        DRAW
    }
}
