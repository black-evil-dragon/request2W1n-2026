package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.enums.PlayerColor;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Проверка новой стены-многоугольника и определение поглощённых территорий.
 */
@Service
public class PolygonValidationService {

    /**
     * @param size     размер поля (координаты 0..size)
     * @param points   все поставленные точки поля
     * @param walls    уже захваченные территории
     * @param boundary новая граница в порядке обхода
     * @param owner    цвет игрока, строящего стену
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

        // Проверка выхода за пределы, наличия точек и их цвета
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

        int boundarySize = outline.size();

        // "Not neighbors"
        for (int i = 0; i < boundarySize; i++) {
            if (checkEdgeDistance(outline.get(i), outline.get((i+1) % boundarySize))) {
                return Result.invalid("Точки не являются соседними");
            }
        }

        // "Self-intersection"
        Set<BoardState.Coords> boundarySet = new HashSet<>();
        for (BoardState.Coords coords : outline) {
            if (!boundarySet.add(coords)) {
                return Result.invalid("Самопересечения в новой территории");
            }
        }
        for (int i = 0; i < boundarySize; i++) {
            if (checkDiagonal(outline.get(i), outline.get((i+1) % boundarySize), outline, boundarySet)) {
                return Result.invalid("Самопересечения в новой территории");
            }
        }

        // "Duplicate"
        for (var wall : walls) {
            if (wall.boundary().size() == boundarySize) {
                if (new HashSet<>(wall.boundary()).equals(boundarySet)) {
                    return Result.invalid("Новая граница совпадает с уже существующей");
                }
            }
        }

        // "Inside"
        for (var wall : walls) {
            if (isAnyBoundaryPointInsideWall(size, wall.boundary(), outline)) {
                return Result.invalid("Часть границы новой территории лежит внутри уже занятой территории");
            }
        }

        Set<BoardState.Coords> insidePoints = getInsidePoints(size, outline);
        List<Integer> overlappedWalls = getOverlappedWalls(walls, insidePoints, boundarySet);

        return Result.valid(outline, overlappedWalls);
    }

    /**
     * Результат проверки границы.
     *
     * @param valid         корректна ли граница
     * @param boundary      итоговая (незамкнутая) граница
     * @param capturedWalls индексы стен, оказавшихся внутри новой границы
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

    private List<Integer> getOverlappedWalls(
            List<BoardState.Wall> walls,
            Set<BoardState.Coords> insidePoints,
            Set<BoardState.Coords> boundarySet
    ) {
        List<Integer> overlappedWalls = new ArrayList<>();

        for (int i = 0; i < walls.size(); i++) {
            List<BoardState.Coords> wallBoundary = walls.get(i).boundary();
            boolean isOverlapped = false;

            for (BoardState.Coords c : wallBoundary) {
                // Если точка существующей стены лежит внутри новой или на её границе
                if (insidePoints.contains(c) || boundarySet.contains(c)) {
                    isOverlapped = true;
                    break;
                }
            }

            if (isOverlapped) {
                overlappedWalls.add(i + 1); // Индексация с единицы
            }
        }
        return overlappedWalls;
    }

    private boolean checkEdgeDistance(BoardState.Coords p1, BoardState.Coords p2) {
        return !(Math.abs(p1.x() - p2.x()) <= 1) || !(Math.abs(p1.y() - p2.y()) <= 1);
    }

    private boolean checkDiagonal(
            BoardState.Coords p1,
            BoardState.Coords p2,
            List<BoardState.Coords> boundary,
            Set<BoardState.Coords> boundarySet
    ) {
        if ((Math.abs(p1.x() - p2.x()) == 1) && (Math.abs(p1.y() - p2.y()) == 1)) {
            return false;
        }
        int count = 2;

        int xMin = Math.min(p1.x(), p2.x());
        int xMax = Math.max(p1.x(), p2.x());
        int yMin = Math.min(p1.y(), p2.y());
        int yMax = Math.max(p1.y(), p2.y());

        List<BoardState.Coords> pointsInSquare = List.of(
                new BoardState.Coords(xMin, yMin),
                new BoardState.Coords(xMin, yMax),
                new BoardState.Coords(xMax, yMin),
                new BoardState.Coords(xMax, yMax)
        );

        List<BoardState.Coords> remainingPoints = pointsInSquare.stream()
                .filter(p -> !p.equals(p1) && !p.equals(p2))
                .toList();

        for (var point : remainingPoints) {
            if (boundarySet.contains(point)) count++;
        }

        if (count != 4) return false;

        int diff = Math.abs(boundary.indexOf(remainingPoints.get(0)) - boundary.indexOf(remainingPoints.get(1)));
        return (diff == 1) || (diff == boundary.size() - 1);
    }

    private boolean isAnyBoundaryPointInsideWall(
            int size,
            List<BoardState.Coords> wall,
            List<BoardState.Coords> boundary
    ) {
        if (wall.isEmpty()) return false;

        int xMin = Integer.MAX_VALUE;
        int xMax = Integer.MIN_VALUE;
        int yMin = Integer.MAX_VALUE;
        int yMax = Integer.MIN_VALUE;
        for (BoardState.Coords p : wall) {
            xMin = Math.min(xMin, p.x());
            xMax = Math.max(xMax, p.x());
            yMin = Math.min(yMin, p.y());
            yMax = Math.max(yMax, p.y());
        }

        boolean intersectsBox = false;
        for (BoardState.Coords p : boundary) {
            if (p.x() > xMin && p.x() < xMax && p.y() > yMin && p.y() < yMax) {
                intersectsBox = true;
                break;
            }
        }
        if (!intersectsBox) return false;

        int limit = size + 1;
        int startX = Math.max(0, xMin - 1);
        int endX = Math.min(limit - 1, xMax + 1);
        int startY = Math.max(0, yMin - 1);
        int endY = Math.min(limit - 1, yMax + 1);

        boolean[][] visited = new boolean[limit][limit];
        for (BoardState.Coords p : wall) {
            visited[p.y()][p.x()] = true;
        }

        Queue<BoardState.Coords> queue = new ArrayDeque<>();
        for (int i = startY; i <= endY; i++) {
            if (!visited[i][startX]) { visited[i][startX] = true; queue.add(new BoardState.Coords(startX, i)); }
            if (!visited[i][endX]) { visited[i][endX] = true; queue.add(new BoardState.Coords(endX, i)); }
        }
        for (int j = startX; j <= endX; j++) {
            if (!visited[startY][j]) { visited[startY][j] = true; queue.add(new BoardState.Coords(j, startY)); }
            if (!visited[endY][j]) { visited[endY][j] = true; queue.add(new BoardState.Coords(j, endY)); }
        }

        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};

        while (!queue.isEmpty()) {
            BoardState.Coords p = queue.poll();
            for (int i = 0; i < 4; i++) {
                int nx = p.x() + dx[i];
                int ny = p.y() + dy[i];
                if (nx >= startX && nx <= endX && ny >= startY && ny <= endY && !visited[ny][nx]) {
                    visited[ny][nx] = true;
                    queue.add(new BoardState.Coords(nx, ny));
                }
            }
        }

        for (BoardState.Coords p : boundary) {
            if (p.x() > xMin && p.x() < xMax && p.y() > yMin && p.y() < yMax) {
                if (!visited[p.y()][p.x()] && !wall.contains(p)) {
                    return true;
                }
            }
        }

        return false;
    }

    private Set<BoardState.Coords> getInsidePoints(int size, List<BoardState.Coords> boundary) {
        int limit = size + 1;
        boolean[][] visited = new boolean[limit][limit];

        for (BoardState.Coords p : boundary) {
            visited[p.y()][p.x()] = true;
        }

        Queue<BoardState.Coords> queue = new ArrayDeque<>();

        for (int i = 0; i < limit; i++) {
            if (!visited[i][0]) { visited[i][0] = true; queue.add(new BoardState.Coords(0, i)); }
            if (!visited[i][limit - 1]) { visited[i][limit - 1] = true; queue.add(new BoardState.Coords(limit - 1, i)); }
        }
        for (int j = 0; j < limit; j++) {
            if (!visited[0][j]) { visited[0][j] = true; queue.add(new BoardState.Coords(j, 0)); }
            if (!visited[limit - 1][j]) { visited[limit - 1][j] = true; queue.add(new BoardState.Coords(j, limit - 1)); }
        }

        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};

        while (!queue.isEmpty()) {
            BoardState.Coords p = queue.poll();
            for (int i = 0; i < 4; i++) {
                int nx = p.x() + dx[i];
                int ny = p.y() + dy[i];

                if (nx >= 0 && nx < limit && ny >= 0 && ny < limit && !visited[ny][nx]) {
                    visited[ny][nx] = true;
                    queue.add(new BoardState.Coords(nx, ny));
                }
            }
        }

        Set<BoardState.Coords> inside = new HashSet<>();
        for (int y = 0; y < limit; y++) {
            for (int x = 0; x < limit; x++) {
                if (!visited[y][x]) {
                    inside.add(new BoardState.Coords(x, y));
                }
            }
        }
        return inside;
    }


    /**
     * Возвращает список бонусных точек, которые находятся внутри хотя бы одной из стен.
     */
    public static List<BoardState.BonusPoint> getCapturedBonusPoints(
            List<BoardState.BonusPoint> bonusPoints,
            List<BoardState.Wall> walls
    ) {
        if (bonusPoints == null || bonusPoints.isEmpty() || walls == null || walls.isEmpty()) {
            return List.of();
        }

        List<BoardState.BonusPoint> captured = new ArrayList<>();

        for (BoardState.BonusPoint bp : bonusPoints) {
            for (BoardState.Wall wall : walls) {
                if (isPointInBoundingBox(bp.coords(), wall.boundary())) {
                    if (isPointInsideWall(bp.coords(), wall.boundary())) {
                        captured.add(bp);
                        break;
                    }
                }
            }
        }
        return captured;
    }

    /**
     * Ray Casting
     */
    private static boolean isPointInsideWall(BoardState.Coords point, List<BoardState.Coords> wall) {
        boolean inside = false;
        int n = wall.size();

        if (wall.contains(point)) {
            return true;
        }

        for (int i = 0; i < n; i++) {
            BoardState.Coords p1 = wall.get(i);
            BoardState.Coords p2 = wall.get((i + 1) % n);

            if ((p1.y() > point.y()) != (p2.y() > point.y())) {
                double intersectX = (double) (p2.x() - p1.x()) * (point.y() - p1.y()) / (p2.y() - p1.y()) + p1.x();

                if (point.x() < intersectX) {
                    inside = !inside;
                }
            }
        }
        return inside;
    }

    private static boolean isPointInBoundingBox(BoardState.Coords point, List<BoardState.Coords> wall) {
        int xMin = Integer.MAX_VALUE;
        int xMax = Integer.MIN_VALUE;
        int yMin = Integer.MAX_VALUE;
        int yMax = Integer.MIN_VALUE;

        for (BoardState.Coords p : wall) {
            xMin = Math.min(xMin, p.x());
            xMax = Math.max(xMax, p.x());
            yMin = Math.min(yMin, p.y());
            yMax = Math.max(yMax, p.y());
        }

        return point.x() >= xMin && point.x() <= xMax &&
                point.y() >= yMin && point.y() <= yMax;
    }
}