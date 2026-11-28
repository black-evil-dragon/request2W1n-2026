package com.request2w1n.core.dto;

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
 */
public record MoveRequest(
    Integer x,
    Integer y,
    List<Coordinate> boundary
) {

    public record Coordinate(int x, int y) {
    }
}
