package com.request2w1n.core.services;

import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.PlayerColor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

@Service
public class GameRulesEngine {
    /**
     * Применяет захват территории: удаляет поглощённые стены, добавляет новую
     * и перекрашивает точки противника, оказавшиеся строго внутри новой границы.
     */
    BoardState applyCapture(BoardState board, BoardState.Wall newWall, List<Integer> capturedWalls) {
        List<BoardState.Wall> nextWalls = new ArrayList<>();
        for (int i = 0; i < board.walls().size(); i++) {
            if (!capturedWalls.contains(i + 1)) {
                nextWalls.add(board.walls().get(i));
            }
        }
        nextWalls.add(newWall);

        List<BoardState.Point> nextPoints = new ArrayList<>();
        PlayerColor newOwner = newWall.owner();
        List<BoardState.Coords> boundary = newWall.boundary();

        for (BoardState.Point p : board.points()) {
            if (p.color() != newOwner && PolygonGeometry.strictlyInside(p.x(), p.y(), boundary)) {
                nextPoints.add(new BoardState.Point(p.x(), p.y(), newOwner));
            } else {
                nextPoints.add(p);
            }
        }

        return new BoardState(List.copyOf(nextPoints), List.copyOf(nextWalls));
    }

    void recalculateScores(Game game) {
        var walls = game.getBoardState().walls();
        game.setBlackScore(TerritoryScoring.score(walls, PlayerColor.BLACK, game.getTreasures()));
        game.setRedScore(TerritoryScoring.score(walls, PlayerColor.RED, game.getTreasures()));
    }

    private boolean isInsideAnyWall(BoardState board, int x, int y) {
        return board.walls().stream().anyMatch(wall -> PolygonGeometry.strictlyInside(x, y, wall.boundary()));
    }

    void validateNewPoint(Game game, BoardState board, int x, int y) {
        if (x < 0 || y < 0 || x > game.getSize() || y > game.getSize()) {
            throw ApiException.badRequest("Точка (" + x + ", " + y + ") вне поля");
        }
        if (board.hasPoint(x, y)) {
            throw ApiException.badRequest("На этой точке уже стоит точка");
        }
        if (isInsideAnyWall(board, x, y)) {
            throw ApiException.badRequest("Нельзя ставить точку внутри захваченной территории");
        }
    }

    boolean hasFreePoint(BoardState board, int size) {
        return IntStream.rangeClosed(0, size).anyMatch(y ->
            IntStream.rangeClosed(0, size).anyMatch(x -> !board.hasPoint(x, y) && !isInsideAnyWall(board, x, y))
        );
    }

    List<BoardState.Coords> generateTreasures(int size, int count, Random random) {
        if (count == 0) return List.of();
        var cells = new ArrayList<BoardState.Coords>(size * size);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) cells.add(new BoardState.Coords(x, y));
        Collections.shuffle(cells, random);
        return List.copyOf(cells.subList(0, count));
    }

}
