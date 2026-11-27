package com.request2w1n.core.dto;

import java.time.Instant;
import java.util.UUID;

public record RankedHistoryDto(
        UUID matchId,
        UUID roomId,
        String result,
        double area,
        Integer ratingDelta,
        Instant finishedAt) {}
