package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.enums.PlayerColor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Проверка новой стены-многоугольника и определение поглощённых территорий.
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
        if (boundary == null) {
            return Result.invalid("В границе должно быть не менее трёх точек");
        }

        // Фронт присылает контур замкнутым (последняя вершина = первой)
        List<BoardState.Coords> outline = closeOutline(boundary);

        if (outline.size() < 3) {
            return Result.invalid("В границе должно быть не менее трёх точек");
        }

        for (BoardState.Coords coords : outline) {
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

        // * TODO (Часть 1): соседство, самопересечения, вложенность, дубликаты,
        // *  подсчёт поглощённых территорий. Пока — всё валидно и ничего не поглощено
        return Result.valid(outline, List.of());
    }

    /**
     * Если первая и последняя вершины совпадают — отрезает последнюю.
     * Возвращает независимый список: исходный {@code boundary} не меняется.
     */
    private List<BoardState.Coords> closeOutline(List<BoardState.Coords> boundary) {
        if (boundary.size() > 3 && boundary.getFirst().equals(boundary.getLast())) {
            return List.copyOf(boundary.subList(0, boundary.size() - 1));
        }
        return boundary;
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
        List<BoardState.Coords> boundary,
        List<Integer> capturedWalls,
        String error
    ) {

        public static Result valid(List<BoardState.Coords> boundary, List<Integer> capturedWalls) {
            return new Result(
                true,
                boundary == null ? List.of() : boundary,
                capturedWalls == null ? List.of() : capturedWalls,
                null
            );
        }
        public static Result invalid(String error) {
            return new Result(false, List.of(), new ArrayList<>(), error);
        }
    }
}
