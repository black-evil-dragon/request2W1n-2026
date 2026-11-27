package com.request2w1n.core.dto;

import java.time.Instant;
import java.util.UUID;

/** Калибровочный рейтинг и email соперника в ответ не входят. */
public record RankedStateDto(
        String status,
        boolean available,
        long revision,
        Instant serverNow,
        String notice,
        Instant queuedAt,
        Integer position,
        UUID matchId,
        Long opponentId,
        boolean accepted,
        boolean opponentAccepted,
        Instant deadline,
        Instant blockedUntil,
        UUID roomId) {}
