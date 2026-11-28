package com.request2w1n.core.dto;

import com.request2w1n.core.models.enums.BotDifficulty;
import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.models.enums.FirstPlayer;
import com.request2w1n.core.models.enums.TurnTime;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Создание партии: размер поля 4..20 и режим.
 */
public record CreateGameRequest(

    @NotNull(message = "Размер поля обязателен")
    @Min(value = 4, message = "Минимальный размер поля — 4")
    @Max(value = 20, message = "Максимальный размер поля — 20")
    Integer size,

    @NotNull(message = "Режим игры обязателен")
    GameMode mode,
    BotDifficulty botDifficulty,
    TurnTime turnTime,
    @Min(0) @Max(10) Integer bonusPointsCount,
    FirstPlayer firstPlayer,
    BotDifficulty blackBotDifficulty
) {
}
