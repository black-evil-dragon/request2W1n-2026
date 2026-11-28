package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.BoardState.Coords;
import com.request2w1n.core.models.enums.PlayerColor;

import org.springframework.stereotype.Service;

import java.util.*;

/** Проверка стены в порядке ошибок из ТЗ. Номера поглощённых стен начинаются с единицы. */
@Service
public class PolygonValidationService {
    public Result validateAndCapture(
            int size,
            List<BoardState.Point> points,
            List<BoardState.Wall> walls,
            List<Coords> boundary,
            PlayerColor owner) {
        if (boundary == null || boundary.stream().anyMatch(Objects::isNull))
            return Result.invalid("Некорректная граница");
        List<Coords> outline = PolygonGeometry.normalize(boundary);
        if (outline.size() < 3 || outline.size() > (size + 1) * (size + 1))
            return Result.invalid("В границе должно быть от трёх до числа узлов поля точек");
        for (Coords point : outline)
            if (point.x() < 0 || point.y() < 0 || point.x() > size || point.y() > size)
                return Result.invalid("Точка вне поля");
        // Сначала соседство, затем наличие точек и цвет — даже когда ошибок несколько.
        for (int i = 0; i < outline.size(); i++) {
            Coords a = outline.get(i), b = outline.get((i + 1) % outline.size());
            if (Math.max(Math.abs(a.x() - b.x()), Math.abs(a.y() - b.y())) != 1)
                return Result.invalid("Точки не являются соседними");
        }
        Map<Coords, PlayerColor> colors = new HashMap<>();
        points.forEach(point -> colors.put(new Coords(point.x(), point.y()), point.color()));
        if (outline.stream().anyMatch(point -> !colors.containsKey(point)))
            return Result.invalid("В границе нет поставленной точки");
        if (owner == null || outline.stream().anyMatch(point -> colors.get(point) != owner))
            return Result.invalid("Стена строится только по своим точкам");
        if (new HashSet<>(outline).size() != outline.size())
            return Result.invalid("Самопересечения в новой территории");
        for (int i = 0; i < outline.size(); i++)
            for (int j = i + 1; j < outline.size(); j++) {
                if (PolygonGeometry.properIntersection(
                        outline.get(i),
                        outline.get((i + 1) % outline.size()),
                        outline.get(j),
                        outline.get((j + 1) % outline.size())))
                    return Result.invalid("Самопересечения в новой территории");
            }
        if (PolygonGeometry.area(outline) == 0)
            return Result.invalid("Самопересечения в новой территории");
        for (BoardState.Wall wall : walls)
            if (PolygonGeometry.sameBoundary(outline, wall.boundary()))
                return Result.invalid("Новая граница совпадает с уже существующей");
        for (BoardState.Wall wall : walls)
            for (int i = 0; i < outline.size(); i++) {
                if (PolygonGeometry.entersPolygon(
                        outline.get(i), outline.get((i + 1) % outline.size()), wall.boundary()))
                    return Result.invalid(
                            "Часть границы новой территории лежит внутри уже занятой территории");
            }
        List<Integer> captured = new ArrayList<>();
        for (int i = 0; i < walls.size(); i++)
            if (PolygonGeometry.enclosed(walls.get(i).boundary(), outline)) captured.add(i + 1);
        return Result.valid(outline, captured);
    }

    public record Result(
            boolean valid, List<Coords> boundary, List<Integer> capturedWalls, String error) {
        public static Result valid(List<Coords> boundary, List<Integer> capturedWalls) {
            return new Result(true, List.copyOf(boundary), List.copyOf(capturedWalls), null);
        }

        public static Result invalid(String error) {
            return new Result(false, List.of(), List.of(), error);
        }
    }
}
