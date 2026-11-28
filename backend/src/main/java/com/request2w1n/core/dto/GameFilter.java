package com.request2w1n.core.dto;

import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.models.enums.GameStatus;

import jakarta.validation.constraints.*;

public record GameFilter(
        GameStatus status,
        GameMode mode,
        @Min(4) @Max(20) Integer size,
        @Positive Long playerId
) {}
