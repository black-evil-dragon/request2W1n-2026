package com.request2w1n.core.services;

import static com.request2w1n.core.models.enums.PlayerColor.BLACK;
import static com.request2w1n.core.services.GameFixtures.*;

import static org.junit.jupiter.api.Assertions.*;

import com.request2w1n.core.models.BoardState.*;

import org.junit.jupiter.api.Test;

import java.awt.geom.*;
import java.util.*;

/** Независимый эталон — булевы операции java.awt.geom.Area, а не код валидатора. */
class PolygonOracleTest {
    Area shape(List<Coords> boundary) {
        Path2D.Double path = new Path2D.Double();
        path.moveTo(boundary.getFirst().x(), boundary.getFirst().y());
        for (int i = 1; i < boundary.size(); i++)
            path.lineTo(boundary.get(i).x(), boundary.get(i).y());
        path.closePath();
        return new Area(path);
    }

    @Test
    void comparesAllSmallTrianglesAndQuadrilateralsWithIndependentAreaOperations() {
        List<List<Coords>> polygons = new ArrayList<>();
        for (int a = 0; a < 9; a++)
            for (int b = a + 1; b < 9; b++)
                for (int c = a + 1; c < 9; c++) {
                    if (c == b) continue;
                    add(polygons, List.of(point(a), point(b), point(c)));
                    for (int d = b + 1; d < 9; d++)
                        if (d != c) add(polygons, List.of(point(a), point(b), point(c), point(d)));
                }
        var validator = new PolygonValidationService();
        int checked = 0;
        for (var proposed : polygons)
            for (var existing : polygons) {
                Area proposedArea = shape(proposed),
                        oldArea = shape(existing),
                        intersection = new Area(proposedArea);
                intersection.intersect(oldArea);
                Area outside = new Area(oldArea);
                outside.subtract(proposedArea);
                Area additional = new Area(proposedArea);
                additional.subtract(oldArea);
                boolean duplicate = outside.isEmpty() && additional.isEmpty();
                boolean valid = !duplicate && (intersection.isEmpty() || outside.isEmpty());
                var result =
                        validator.validateAndCapture(
                                2,
                                merge(points(BLACK, proposed), points(BLACK, existing)),
                                List.of(new Wall(BLACK, existing)),
                                proposed,
                                BLACK);
                assertEquals(
                        valid,
                        result.valid(),
                        "new=" + proposed + ", old=" + existing + ", error=" + result.error());
                if (valid)
                    assertEquals(
                            !intersection.isEmpty() && outside.isEmpty(),
                            !result.capturedWalls().isEmpty());
                checked++;
            }
        assertTrue(checked > 1000, "Reference corpus must include many polygon pairs");
    }

    Coords point(int id) {
        return new Coords(id % 3, id / 3);
    }

    void add(List<List<Coords>> polygons, List<Coords> boundary) {
        if (new HashSet<>(boundary).size() != boundary.size()) return;
        for (int i = 0; i < boundary.size(); i++) {
            Coords a = boundary.get(i), b = boundary.get((i + 1) % boundary.size());
            if (Math.max(Math.abs(a.x() - b.x()), Math.abs(a.y() - b.y())) != 1) return;
            for (int j = i + 1; j < boundary.size(); j++) {
                if (j == i + 1 || i == 0 && j == boundary.size() - 1) continue;
                Coords c = boundary.get(j), d = boundary.get((j + 1) % boundary.size());
                if (Line2D.linesIntersect(a.x(), a.y(), b.x(), b.y(), c.x(), c.y(), d.x(), d.y()))
                    return;
            }
        }
        if (!shape(boundary).isEmpty()) polygons.add(boundary);
    }
}
