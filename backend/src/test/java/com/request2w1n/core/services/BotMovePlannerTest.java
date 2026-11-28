package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.BoardState.Coords;
import com.request2w1n.core.models.BoardState.Point;
import com.request2w1n.core.models.enums.BotDifficulty;
import com.request2w1n.core.models.enums.PlayerColor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BotMovePlannerTest {
    private final BotMovePlanner planner = new BotMovePlanner(new PolygonValidationService());

    @Test
    void canCloseTheDiamondThroughANewPoint() {
        var moves = planner.candidates(diamond(PlayerColor.RED, false), 4, PlayerColor.RED, BotDifficulty.MAX, 0, List.of());
        assertTrue(moves.stream().anyMatch(candidate ->
                Integer.valueOf(2).equals(candidate.move().x()) && Integer.valueOf(3).equals(candidate.move().y())
                        && candidate.move().boundary().size() == 4 && candidate.option().gain() == 2));
    }

    @Test
    void findsExistingWallsAndOpponentThreats() {
        var existing = diamond(PlayerColor.RED, true);
        var boundary = new GameMoveAvailability(new PolygonValidationService()).findWall(existing, 4, PlayerColor.RED);
        var wall = planner.wallOnly(existing, 4, PlayerColor.RED, boundary, List.of());
        assertNotNull(wall);
        assertNull(wall.move().x());
        assertTrue(wall.move().boundary().size() >= 3);
        var moves = planner.candidates(diamond(PlayerColor.BLACK, false), 4, PlayerColor.RED, BotDifficulty.MAX, 0, List.of());
        assertTrue(moves.stream().anyMatch(candidate ->
                Integer.valueOf(2).equals(candidate.move().x()) && Integer.valueOf(3).equals(candidate.move().y())
                        && candidate.option().threat() == 2));
    }

    @Test
    void detectsAWallBeyondTheShortSearchDepth() {
        var points = new java.util.ArrayList<Point>();
        for (int y = 2; y <= 12; y++) {
            for (int x = 2; x <= 12; x++) {
                if (x == 2 || x == 12 || y == 2 || y == 12) {
                    points.add(new Point(x, y, PlayerColor.RED));
                }
            }
        }
        var board = new BoardState(points, List.of());
        var moves = planner.candidates(board, 20, PlayerColor.RED, BotDifficulty.MAX, 0, List.of());
        assertTrue(moves.stream().anyMatch(candidate ->
                candidate.move().x() == null && candidate.move().boundary().size() > 18));
    }

    @Test
    void valuesTheTreasureInsideAHalfCell() {
        var moves = planner.candidates(diamond(PlayerColor.RED, false), 4, PlayerColor.RED,
                BotDifficulty.MAX, 0, List.of(new Coords(1, 1)));
        assertTrue(moves.stream().anyMatch(candidate ->
                Integer.valueOf(2).equals(candidate.move().x()) && Integer.valueOf(3).equals(candidate.move().y())
                        && candidate.move().boundary().size() == 4 && candidate.option().gain() == 3.5));
    }

    private BoardState diamond(PlayerColor color, boolean closed) {
        var points = new java.util.ArrayList<>(List.of(
                new Point(1, 2, color), new Point(2, 1, color), new Point(3, 2, color),
                new Point(2, 2, color.opponent())));
        if (closed) points.add(new Point(2, 3, color));
        return new BoardState(points, List.of());
    }
}
