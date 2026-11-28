package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.BoardState.Coords;
import com.request2w1n.core.models.enums.PlayerColor;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.*;

/** На заполненном поле может оставаться ход стеной по ранее поставленным точкам. */
@Service
@RequiredArgsConstructor
public class GameMoveAvailability {
    private final PolygonValidationService validator;

    public boolean hasWall(BoardState board, int size, PlayerColor color) {
        return !findWall(board, size, color).isEmpty();
    }

    public List<Coords> findWall(BoardState board, int size, PlayerColor color) {
        Map<Integer, Coords> vertices = new TreeMap<>();
        for (BoardState.Point point : board.points()) {
            if (point.color() == color
                    && board.walls().stream()
                            .noneMatch(
                                    wall ->
                                            PolygonGeometry.strictlyInside(
                                                    point.x(), point.y(), wall.boundary())))
                vertices.put(point.y() * (size + 1) + point.x(), new Coords(point.x(), point.y()));
        }
        Map<Integer, List<Integer>> edges = new TreeMap<>();
        for (var entry : vertices.entrySet()) {
            Coords a = entry.getValue();
            List<Integer> neighbors = new ArrayList<>();
            for (int dy = -1; dy <= 1; dy++)
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0) continue;
                    int x = a.x() + dx, y = a.y() + dy;
                    if (x < 0 || y < 0 || x > size || y > size) continue;
                    int id = y * (size + 1) + x;
                    Coords b = vertices.get(id);
                    if (b != null
                            && board.walls().stream()
                                    .noneMatch(
                                            wall ->
                                                    PolygonGeometry.entersPolygon(
                                                            a, b, wall.boundary())))
                        neighbors.add(id);
                }
            edges.put(entry.getKey(), neighbors);
        }
        // При двух пересекающихся диагоналях одного цвета сначала найдётся треугольник.
        for (int start : edges.keySet())
            for (int a : edges.get(start))
                for (int b : edges.get(a)) {
                    if (start >= a || a >= b || !edges.get(b).contains(start)) continue;
                    var triangle = List.of(vertices.get(start), vertices.get(a), vertices.get(b));
                    if (valid(board, size, color, triangle)) return triangle;
                }
        for (int start : edges.keySet()) {
            List<Integer> path = new ArrayList<>();
            path.add(start);
            Set<Integer> used = new HashSet<>();
            used.add(start);
            var result = search(board, size, color, vertices, edges, path, used, start);
            if (!result.isEmpty()) return result;
        }
        return List.of();
    }

    private List<Coords> search(
            BoardState board,
            int size,
            PlayerColor color,
            Map<Integer, Coords> vertices,
            Map<Integer, List<Integer>> edges,
            List<Integer> path,
            Set<Integer> used,
            int start) {
        int last = path.getLast();
        for (int next : edges.get(last)) {
            if (next == start
                    && path.size() >= 3
                    && path.get(1) < last) {
                var boundary = path.stream().map(vertices::get).toList();
                if (valid(board, size, color, boundary)) return boundary;
            }
            if (next <= start || used.contains(next)) continue;
            boolean crosses = false;
            for (int i = 0; i + 2 < path.size(); i++)
                if (PolygonGeometry.properIntersection(
                        vertices.get(last),
                        vertices.get(next),
                        vertices.get(path.get(i)),
                        vertices.get(path.get(i + 1)))) {
                    crosses = true;
                    break;
                }
            if (crosses) continue;
            used.add(next);
            path.add(next);
            if (canReturn(edges, used, next, start)) {
                var result = search(board, size, color, vertices, edges, path, used, start);
                if (!result.isEmpty()) return result;
            }
            path.removeLast();
            used.remove(next);
        }
        return List.of();
    }

    private boolean canReturn(
            Map<Integer, List<Integer>> edges, Set<Integer> used, int from, int start) {
        Set<Integer> visited = new HashSet<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(from);
        visited.add(from);
        while (!queue.isEmpty())
            for (int next : edges.get(queue.removeFirst())) {
                if (next == start) return true;
                if (next > start && !used.contains(next) && visited.add(next)) queue.add(next);
            }
        return false;
    }

    private boolean valid(BoardState board, int size, PlayerColor color, List<Coords> boundary) {
        return validator
                .validateAndCapture(size, board.points(), board.walls(), boundary, color)
                .valid();
    }
}
