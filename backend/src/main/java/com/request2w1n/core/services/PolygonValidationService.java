package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.enums.PlayerColor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Проверка новой стены-многоугольника и определение поглощённых территорий.
 * <p>
 * <b>Заглушка для Части 1.</b> Реальный геометрический алгоритм пишет другой разработчик:
 * его нужно вставить только в {@link #validateAndCapture}, не меняя сигнатуру, {@link Result}
 * и вызовы из {@link GameService}.
 * <p>
 * Сейчас проверяется только минимум: вершина внутри поля, есть точка, граница не вырождена.
 */
@Service
public class PolygonValidationService {

    /**
     * @param size     размер поля (координаты 0..size)
     * @param points   все поставленные точки поля
     * @param walls    уже захваченные территории
     * @param boundary новая граница в порядке обхода
     */
    public Result validateAndCapture(
        int size,
        List<BoardState.Point> points,
        List<BoardState.Wall> walls,
        List<BoardState.Coords> boundary,
        PlayerColor owner
    ) {
        if (boundary != null && boundary.size() > 1 && boundary.getFirst().equals(boundary.get(boundary.size() - 1))) {
            boundary = boundary.subList(0, boundary.size() - 1);
        }

        if (boundary == null || boundary.size() < 3) {
            return Result.invalid("В границе должно быть не менее трёх точек");
        }

        for (BoardState.Coords coords : boundary) {
            if (coords.x() < 0 || coords.y() < 0 || coords.x() > size || coords.y() > size) {
                return Result.invalid("Точка (" + coords.x() + ", " + coords.y() + ") вне поля");
            }
            BoardState.Point point = findPoint(points, coords);
            if (point == null) {
                return Result.invalid("В точке (" + coords.x() + ", " + coords.y() + ") нет поставленной точки");
            }
            if (point.color() != owner) {
                return Result.invalid("Стена строится только по своим точкам");
            }
        }

        // fixme это костыль временный, убрать когда появится решение по 1 пункту
        for (int i = 0; i < boundary.size(); i++) {
            BoardState.Coords a = boundary.get(i);
            BoardState.Coords b = boundary.get((i + 1) % boundary.size());
            int dx = Math.abs(a.x() - b.x());
            int dy = Math.abs(a.y() - b.y());
            if (dx > 1 || dy > 1 || (dx == 0 && dy == 0)) {
                return Result.invalid("Not neighbors");
            }
        }

        // * TODO (Часть 1): соседство, самопересечения, вложенность, дубликаты,
        // *  подсчёт поглощённых территорий. Пока — всё валидно и ничего не поглощено
        return Result.valid(List.of());
    }

    private BoardState.Point findPoint(List<BoardState.Point> points, BoardState.Coords coords) {
        return points.stream()
            .filter(p -> p.x() == coords.x() && p.y() == coords.y())
            .findFirst()
            .orElse(null);
    }

    /**
     * Результат проверки границы.
     *
     * @param valid         корректна ли граница
     * @param capturedWalls индексы (с нуля) стен, оказавшихся внутри новой границы
     * @param error         причина отказа (null при успехе)
     */
    public record Result(
        boolean valid,
        List<Integer> capturedWalls,
        String error
    ) {

        public static Result valid(List<Integer> capturedWalls) {
            return new Result(true, capturedWalls == null ? List.of() : capturedWalls, null);
        }

        public static Result invalid(String error) {
            return new Result(false, new ArrayList<>(), error);
        }
    }
}
