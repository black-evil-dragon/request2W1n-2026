package com.request2w1n.core.dto.bot;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public record BotChoiceRequest(
        long seed,
        @NotNull @Pattern(regexp = "EASY|MEDIUM|MAX") String difficulty,
        @NotNull @Pattern(regexp = "move|offer") String situation,
        @DecimalMin("0") @DecimalMax("10000") double ownArea,
        @DecimalMin("0") @DecimalMax("10000") double enemyArea,
        @NotNull @Size(min = 1, max = 100) List<@NotNull @Valid BotOption> options) {}
