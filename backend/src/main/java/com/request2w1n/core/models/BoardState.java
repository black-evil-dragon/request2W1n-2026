package com.request2w1n.core.models;

import com.request2w1n.core.models.enums.PlayerColor;

import java.util.ArrayList;
import java.util.List;

/**
 * Состояние поля — то, что лежит в JSONB-колонке {@code board_state}.
 * <p>
 * Содержит только поставленные точки и захваченные многоугольники; счёт,
 * чей ход и статус живут в самой {@link Game} отдельными колонками.
 */
public record BoardState(
    List<Point> points,
    List<Wall> walls
) {

    public BoardState() {
        this(List.of(), List.of());
    }

    public static BoardState empty() {
        return new BoardState(List.of(), List.of());
    }

    public BoardState withPoint(Point point) {
        List<Point> next = new ArrayList<>(points);
        next.add(point);
        return new BoardState(List.copyOf(next), walls);
    }

    public BoardState withWall(Wall wall) {
        List<Wall> next = new ArrayList<>(walls);
        next.add(wall);
        return new BoardState(points, List.copyOf(next));
    }

    /**
     * Есть ли на поле точка нужного цвета.
     */
    public boolean hasPoint(int x, int y) {
        return points.stream().anyMatch(p -> p.x() == x && p.y() == y);
    }

    /**
     * Поставленная точка на поле: нужна и для проверки цвета, и для отрисовки.
     */
    public record Point(int x, int y, PlayerColor color) {
    }

    /**
     * Захваченная территория: замкнутая граница в порядке обхода.
     *
     * @param owner    чья территория
     * @param boundary вершины стены
     */
    public record Wall(PlayerColor owner, List<Coords> boundary) {
    }

    /**
     * Координата узла на поле (0..N по обеим осям).
     */
    public record Coords(int x, int y) {
    }

    /**
     * Точки, при захвате которых даются дополнительные очки
     */
    public record BonusPoint(Coords coords, int cost) {
    }
}
