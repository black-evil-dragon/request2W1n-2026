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

        int boundarySize = outline.size();

        for (int i = 0; i < boundarySize; i++) {
            if (checkEdgeDistance(outline.get(i), outline.get((i + 1) % boundarySize))) {
                return Result.invalid("Точки не являются соседними");
            }
        }

        Set<PlayerColor> colors = new HashSet<>();

        for (BoardState.Coords coords : outline) {
            if (coords.x() < 0 || coords.y() < 0 || coords.x() > size || coords.y() > size) {
                return Result.invalid("Точка (" + coords.x() + ", " + coords.y() + ") вне поля");
            }

            BoardState.Point point = findPoint(points, coords);

            if (point == null) {
                return Result.invalid("В точке (" + coords.x() + ", " + coords.y() + ") нет поставленной точки");
            }

            colors.add(point.color());
        }

        if (colors.size() > 1) {
            return Result.invalid("Different colors");
        }

        if (!colors.isEmpty() && !colors.contains(owner)) {
            return Result.invalid("Стена строится только по своим точкам");
        }

        Set<BoardState.Coords> boundarySet = new HashSet<>();

        for (BoardState.Coords coords : outline) {
            if (!boundarySet.add(coords)) {
                return Result.invalid("Самопересечения в новой территории");
            }
        }

        for (int i = 0; i < boundarySize; i++) {
            if (checkDiagonal(outline.get(i), outline.get((i + 1) % boundarySize), outline, boundarySet)) {
                return Result.invalid("Самопересечения в новой территории");
            }
        }

        for (var wall : walls) {
            if (sameCycle(wall.boundary(), outline)) {
                return Result.invalid("Новая граница совпадает с уже существующей");
            }
        }

        for (var wall : walls) {
            if (isAnyBoundaryPointInsideWall(size, wall.boundary(), outline)) {
                return Result.invalid("Часть границы новой территории лежит внутри уже занятой территории");
            }
        }

        List<Integer> overlappedWalls = getOverlappedWalls(walls, outline);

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
            List<BoardState.Coords> boundary
    ) {
        List<Integer> overlappedWalls = new ArrayList<>();

        for (int i = 0; i < walls.size(); i++) {
            List<BoardState.Coords> wallBoundary = walls.get(i).boundary();

            if (wallBoundary == null || wallBoundary.isEmpty()) {
                continue;
            }

            double[] point = interiorPoint(wallBoundary);

            if (pointInPolygonStrict(point[0], point[1], boundary)) {
                overlappedWalls.add(i + 1); // Индексация с 1
            }
        }

        return overlappedWalls;
    }

    private boolean checkEdgeDistance(BoardState.Coords p1, BoardState.Coords p2) {
        int dx = Math.abs(p1.x() - p2.x());
        int dy = Math.abs(p1.y() - p2.y());

        return !(dx <= 1 && dy <= 1 && dx + dy > 0);
    }

    private boolean checkDiagonal(
            BoardState.Coords p1,
            BoardState.Coords p2,
            List<BoardState.Coords> boundary,
            Set<BoardState.Coords> boundarySet
    ) {
        int n = boundary.size();
        int index = boundary.indexOf(p1);

        if (index < 0) {
            return false;
        }

        int next = (index + 1) % n;

        for (int i = 0; i < n; i++) {
            if (i == index || i == next) {
                continue;
            }

            if ((i + 1) % n == index || (i + 1) % n == next) {
                continue;
            }

            BoardState.Coords q1 = boundary.get(i);
            BoardState.Coords q2 = boundary.get((i + 1) % n);

            if (segmentsIntersect(p1, p2, q1, q2)) {
                return true;
            }
        }

        return false;
    }

    private static long orient(BoardState.Coords a, BoardState.Coords b, BoardState.Coords c) {
        return (long) (b.x() - a.x()) * (c.y() - a.y())
                - (long) (b.y() - a.y()) * (c.x() - a.x());
    }

    private static boolean onSegment(BoardState.Coords a, BoardState.Coords b, BoardState.Coords c) {
        return Math.min(a.x(), b.x()) <= c.x()
                && c.x() <= Math.max(a.x(), b.x())
                && Math.min(a.y(), b.y()) <= c.y()
                && c.y() <= Math.max(a.y(), b.y());
    }

    private static boolean segmentsIntersect(
            BoardState.Coords a,
            BoardState.Coords b,
            BoardState.Coords c,
            BoardState.Coords d
    ) {
        long o1 = orient(a, b, c);
        long o2 = orient(a, b, d);
        long o3 = orient(c, d, a);
        long o4 = orient(c, d, b);

        if (o1 == 0 && onSegment(a, b, c)) {
            return true;
        }

        if (o2 == 0 && onSegment(a, b, d)) {
            return true;
        }

        if (o3 == 0 && onSegment(c, d, a)) {
            return true;
        }

        if (o4 == 0 && onSegment(c, d, b)) {
            return true;
        }

        return ((o1 > 0 && o2 < 0) || (o1 < 0 && o2 > 0))
                && ((o3 > 0 && o4 < 0) || (o3 < 0 && o4 > 0));
    }

    private boolean sameCycle(
            List<BoardState.Coords> first,
            List<BoardState.Coords> second
    ) {
        int n = first.size();

        if (n != second.size()) {
            return false;
        }

        for (int shift = 0; shift < n; shift++) {
            boolean ok = true;

            for (int i = 0; i < n; i++) {
                if (!first.get(i).equals(second.get((i + shift) % n))) {
                    ok = false;
                    break;
                }
            }

            if (ok) {
                return true;
            }

            ok = true;

            for (int i = 0; i < n; i++) {
                int index = ((shift - i) % n + n) % n;

                if (!first.get(i).equals(second.get(index))) {
                    ok = false;
                    break;
                }
            }

            if (ok) {
                return true;
            }
        }

        return false;
    }

    private boolean isAnyBoundaryPointInsideWall(
            int size,
            List<BoardState.Coords> wall,
            List<BoardState.Coords> boundary
    ) {
        if (wall == null || wall.isEmpty() || boundary == null || boundary.isEmpty()) {
            return false;
        }

        for (BoardState.Coords point : boundary) {
            if (pointInPolygonStrict(point.x(), point.y(), wall)) {
                return true;
            }
        }

        int boundarySize = boundary.size();
        double[] parts = {0.25, 0.5, 0.75};

        for (int i = 0; i < boundarySize; i++) {
            BoardState.Coords a = boundary.get(i);
            BoardState.Coords b = boundary.get((i + 1) % boundarySize);

            for (double part : parts) {
                double x = a.x() + (b.x() - a.x()) * part;
                double y = a.y() + (b.y() - a.y()) * part;

                if (pointInPolygonStrict(x, y, wall)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean pointInPolygonStrict(double x, double y, List<BoardState.Coords> polygon) {
        int n = polygon.size();
        boolean inside = false;

        for (int i = 0, j = n - 1; i < n; j = i++) {
            BoardState.Coords a = polygon.get(i);
            BoardState.Coords b = polygon.get(j);

            if (pointOnSegment(x, y, a, b)) {
                return false;
            }

            boolean aAbove = a.y() > y;
            boolean bAbove = b.y() > y;

            if (aAbove != bAbove) {
                double xIntersection = (double) (b.x() - a.x()) * (y - a.y())
                        / (b.y() - a.y()) + a.x();

                if (x < xIntersection) {
                    inside = !inside;
                }
            }
        }

        return inside;
    }

    private static boolean pointOnSegment(
            double x,
            double y,
            BoardState.Coords a,
            BoardState.Coords b
    ) {
        double cross = (x - a.x()) * (b.y() - a.y())
                - (y - a.y()) * (b.x() - a.x());

        if (Math.abs(cross) > 1e-9) {
            return false;
        }

        double minX = Math.min(a.x(), b.x());
        double maxX = Math.max(a.x(), b.x());
        double minY = Math.min(a.y(), b.y());
        double maxY = Math.max(a.y(), b.y());

        return x >= minX - 1e-9 && x <= maxX + 1e-9
                && y >= minY - 1e-9 && y <= maxY + 1e-9;
    }

    private static double[] interiorPoint(List<BoardState.Coords> polygon) {
        int n = polygon.size();
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;

        for (BoardState.Coords point : polygon) {
            minY = Math.min(minY, point.y());
            maxY = Math.max(maxY, point.y());
        }

        for (double y = minY + 0.5; y < maxY; y += 1.0) {
            List<Double> intersections = new ArrayList<>();

            for (int i = 0; i < n; i++) {
                BoardState.Coords a = polygon.get(i);
                BoardState.Coords b = polygon.get((i + 1) % n);

                if ((a.y() <= y && b.y() > y) || (b.y() <= y && a.y() > y)) {
                    double x = a.x() + (double) (b.x() - a.x()) * (y - a.y())
                            / (b.y() - a.y());
                    intersections.add(x);
                }
            }

            Collections.sort(intersections);

            for (int i = 0; i + 1 < intersections.size(); i += 2) {
                double x1 = intersections.get(i);
                double x2 = intersections.get(i + 1);

                if (x2 - x1 > 1e-9) {
                    return new double[]{(x1 + x2) / 2.0, y};
                }
            }
        }

        double sumX = 0;
        double sumY = 0;

        for (BoardState.Coords point : polygon) {
            sumX += point.x();
            sumY += point.y();
        }

        return new double[]{sumX / n, sumY / n};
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