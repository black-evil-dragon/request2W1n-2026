package com.request2w1n.core.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Ход игрока.
 * <p>
 * <ul>
 *     <li>{@code x}, {@code y} — поставить новую точку (необязательно при игре только стеной);</li>
 *     <li>{@code boundary} — замкнутая стена по уже существующим точкам (необязательно).</li>
 * </ul>
 * Если стена не передана — ход просто переходит сопернику. Если передана и валидна —
 * игрок получает внеочередной ход.
 * {@code version} — необязательная версия снимка для отклонения устаревшего хода.
 * При стене x/y могут ссылаться на её существующую свою вершину для совместимости UI.
 */
public record MoveRequest(
        @Min(0) @Max(20) Integer x,
        @Min(0) @Max(20) Integer y,
        @Size(max = 442) List<@NotNull @Valid Coordinate> boundary,
        @PositiveOrZero Long version
) {
    public MoveRequest(Integer x, Integer y, List<Coordinate> boundary) {
        this(x, y, boundary, null);
    }

    public record Coordinate(@Min(0) @Max(20) int x, @Min(0) @Max(20) int y) {
    }
}
