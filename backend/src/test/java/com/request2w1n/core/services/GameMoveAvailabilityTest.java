package com.request2w1n.core.services;

import static com.request2w1n.core.models.enums.PlayerColor.*;
import static com.request2w1n.core.services.GameFixtures.*;

import static org.junit.jupiter.api.Assertions.*;

import com.request2w1n.core.models.BoardState.*;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.*;

class GameMoveAvailabilityTest {
    final GameMoveAvailability availability =
            new GameMoveAvailability(new PolygonValidationService());

    @Test
    void seesTriangleAndRejectsOnlyTwoPoints() {
        assertTrue(availability.hasWall(board(points(BLACK, coords(0, 0, 1, 0, 0, 1))), 4, BLACK));
        assertFalse(availability.hasWall(board(points(BLACK, coords(0, 0, 1, 0))), 4, BLACK));
    }

    @Test
    void seesLongRingWithoutTriangles() {
        var ring = coords(3, 0, 4, 1, 5, 2, 6, 3, 5, 4, 4, 5, 3, 6, 2, 5, 1, 4, 0, 3, 1, 2, 2, 1);
        assertTrue(availability.hasWall(board(points(BLACK, ring)), 6, BLACK));
    }

    @Test
    void existingWallIsNotAnAvailableMoveButMergingAdjacentWallsIs() {
        var first = rectangle(0, 0, 1, 1);
        var second = rectangle(1, 0, 1, 1);
        assertFalse(
                availability.hasWall(
                        board(points(BLACK, first), new Wall(BLACK, first)), 4, BLACK));
        assertTrue(
                availability.hasWall(
                        board(
                                merge(points(BLACK, first), points(BLACK, second)),
                                new Wall(BLACK, first),
                                new Wall(BLACK, second)),
                        4,
                        BLACK));
    }

    @Test
    void enclosedPointsCannotStartAnotherWall() {
        var outer = rectangle(0, 0, 4, 4);
        var all = merge(points(BLACK, outer), points(RED, coords(1, 1, 2, 1, 1, 2)));
        assertFalse(availability.hasWall(board(all, new Wall(BLACK, outer)), 4, RED));
    }

    @Test
    void filledMaximumFieldWithOnlyOuterWallHasNoMoveAndFinishesPromptly() {
        List<Point> all = new ArrayList<>();
        for (int y = 0; y <= 20; y++) for (int x = 0; x <= 20; x++) all.add(new Point(x, y, BLACK));
        var board = board(all, new Wall(BLACK, rectangle(0, 0, 20, 20)));
        assertTimeout(
                Duration.ofSeconds(3), () -> assertFalse(availability.hasWall(board, 20, BLACK)));
    }
}
