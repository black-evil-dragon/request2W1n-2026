package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.BoardState.*;
import com.request2w1n.core.models.enums.PlayerColor;

import java.util.*;

final class GameFixtures {
    private GameFixtures() {}

    static List<Coords> coords(int... xy) {
        List<Coords> result = new ArrayList<>();
        for (int i = 0; i < xy.length; i += 2) result.add(new Coords(xy[i], xy[i + 1]));
        return List.copyOf(result);
    }

    static List<Coords> rectangle(int x, int y, int width, int height) {
        List<Coords> result = new ArrayList<>();
        for (int i = 0; i < width; i++) result.add(new Coords(x + i, y));
        for (int i = 0; i < height; i++) result.add(new Coords(x + width, y + i));
        for (int i = width; i > 0; i--) result.add(new Coords(x + i, y + height));
        for (int i = height; i > 0; i--) result.add(new Coords(x, y + i));
        return List.copyOf(result);
    }

    static List<Point> points(PlayerColor color, List<Coords> boundary) {
        return boundary.stream().distinct().map(p -> new Point(p.x(), p.y(), color)).toList();
    }

    static List<Point> merge(List<Point>... lists) {
        Map<Coords, Point> result = new LinkedHashMap<>();
        for (var list : lists) for (var p : list) result.put(new Coords(p.x(), p.y()), p);
        return List.copyOf(result.values());
    }

    static BoardState board(List<Point> points, Wall... walls) {
        return new BoardState(points, List.of(walls));
    }
}
