package com.request2w1n.core.services;

import static com.request2w1n.core.models.enums.PlayerColor.*;
import static com.request2w1n.core.services.GameFixtures.*;

import static org.junit.jupiter.api.Assertions.*;

import com.request2w1n.core.models.BoardState.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class PolygonValidationServiceTest {
    final PolygonValidationService validator = new PolygonValidationService();

    PolygonValidationService.Result validate(List<Coords> boundary, Wall... walls) {
        List<Point> all = new ArrayList<>(points(BLACK, boundary));
        for (var wall : walls) all.addAll(points(wall.owner(), wall.boundary()));
        return validator.validateAndCapture(6, all, List.of(walls), boundary, BLACK);
    }

    @Test
    void acceptsHalfCellTriangle() {
        assertTrue(validate(coords(0, 0, 1, 0, 0, 1)).valid());
    }

    @Test
    void acceptsClosedInputAndNormalizesIt() {
        var result = validate(coords(0, 0, 1, 0, 0, 1, 0, 0));
        assertTrue(result.valid());
        assertEquals(3, result.boundary().size());
    }

    @Test
    void checksClosingEdge() {
        var result = validate(coords(0, 0, 1, 0, 2, 1));
        assertFalse(result.valid());
        assertTrue(result.error().contains("соседними"));
    }

    @Test
    void neighborErrorComesBeforeMissingPoint() {
        var result =
                validator.validateAndCapture(
                        4, List.of(), List.of(), coords(0, 0, 1, 0, 2, 1), BLACK);
        assertTrue(result.error().contains("соседними"));
    }

    @Test
    void missingPointComesBeforeColorError() {
        var result =
                validator.validateAndCapture(
                        4,
                        List.of(new Point(0, 0, RED)),
                        List.of(),
                        coords(0, 0, 1, 0, 0, 1),
                        BLACK);
        assertTrue(result.error().contains("нет поставленной"));
    }

    @Test
    void rejectsOpponentsPoints() {
        var boundary = coords(0, 0, 1, 0, 0, 1);
        assertTrue(
                validator
                        .validateAndCapture(4, points(RED, boundary), List.of(), boundary, BLACK)
                        .error()
                        .contains("своим"));
    }

    @Test
    void rejectsCrossingDiagonals() {
        assertTrue(validate(coords(0, 0, 1, 1, 1, 0, 0, 1)).error().contains("Самопересечения"));
    }

    @Test
    void rejectsRepeatedVertices() {
        assertTrue(
                validate(coords(0, 0, 1, 0, 1, 1, 1, 0, 0, 1)).error().contains("Самопересечения"));
    }

    @Test
    void duplicateCanStartElsewhereAndRunInReverse() {
        var old = coords(0, 0, 1, 0, 1, 1, 0, 1, 0, 0);
        assertTrue(
                validate(coords(1, 1, 1, 0, 0, 0, 0, 1), new Wall(BLACK, old))
                        .error()
                        .contains("совпадает"));
    }

    @Test
    void rejectsAChordInsideWallEvenWithoutInternalVertices() {
        assertTrue(
                validate(coords(0, 0, 1, 1, 1, 0), new Wall(BLACK, rectangle(0, 0, 1, 1)))
                        .error()
                        .contains("внутри"));
    }

    @Test
    void rejectsCrossingAnotherWallDiagonal() {
        assertTrue(
                validate(coords(0, 0, 0, 1, 1, 0), new Wall(BLACK, coords(0, 0, 1, 0, 1, 1)))
                        .error()
                        .contains("внутри"));
    }

    @Test
    void mayShareAVertexWithoutCapturingNeighbor() {
        var result = validate(coords(0, 0, 1, 0, 1, 1), new Wall(BLACK, coords(1, 1, 2, 1, 1, 2)));
        assertTrue(result.valid(), result.error());
        assertEquals(List.of(), result.capturedWalls());
    }

    @Test
    void mayShareAnEdgeWithoutCapturingNeighbor() {
        var result = validate(rectangle(1, 0, 1, 1), new Wall(BLACK, rectangle(0, 0, 1, 1)));
        assertTrue(result.valid(), result.error());
        assertEquals(List.of(), result.capturedWalls());
    }

    @Test
    void surroundsOwnAndEnemyTerritoriesUsingOneBasedNumbers() {
        var outer = rectangle(0, 0, 4, 4);
        var walls =
                List.of(
                        new Wall(BLACK, coords(1, 1, 2, 1, 1, 2)),
                        new Wall(RED, coords(2, 2, 3, 2, 3, 3)));
        var all =
                merge(
                        points(BLACK, outer),
                        points(BLACK, walls.get(0).boundary()),
                        points(RED, walls.get(1).boundary()));
        var result = validator.validateAndCapture(6, all, walls, outer, BLACK);
        assertTrue(result.valid(), result.error());
        assertEquals(List.of(1, 2), result.capturedWalls());
    }

    @Test
    void officialExampleCapturesFirstAndThirdWalls() {
        String[] rows = {".RRBR", "RBBRR", "RBBR.", "RRRBB", ".BBB."};
        List<Point> all = new ArrayList<>();
        for (int y = 0; y < 5; y++)
            for (int x = 0; x < 5; x++)
                if (rows[y].charAt(x) != '.')
                    all.add(new Point(x, y, rows[y].charAt(x) == 'B' ? BLACK : RED));
        var walls =
                List.of(
                        new Wall(BLACK, coords(1, 1, 2, 1, 2, 2, 1, 2)),
                        new Wall(BLACK, coords(3, 3, 3, 4, 4, 3)),
                        new Wall(RED, coords(3, 1, 3, 2, 4, 1)));
        var result =
                validator.validateAndCapture(
                        4,
                        all,
                        walls,
                        coords(1, 0, 2, 0, 3, 1, 4, 1, 3, 2, 2, 3, 1, 3, 0, 2, 0, 1),
                        RED);
        assertTrue(result.valid(), result.error());
        assertEquals(List.of(1, 3), result.capturedWalls());
    }

    @Test
    void malformedBoundaryDoesNotCrash() {
        assertFalse(validator.validateAndCapture(4, List.of(), List.of(), null, BLACK).valid());
        assertFalse(
                validator
                        .validateAndCapture(
                                4,
                                List.of(),
                                List.of(),
                                Arrays.asList(new Coords(0, 0), null, new Coords(0, 1)),
                                BLACK)
                        .valid());
        assertFalse(validate(coords(-1, 0, 0, 0, 0, 1)).valid());
    }
}
