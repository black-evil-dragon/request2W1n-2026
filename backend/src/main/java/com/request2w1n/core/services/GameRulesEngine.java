package com.request2w1n.core.services;

import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.PlayerColor;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

public class GameRulesEngine {
    public GameRulesEngine() {
    }

    // * ======================== Логика захвата и подсчёта ========================
    BoardState applyCapture(BoardState board, BoardState.Wall newWall, List capturedWalls) {
        List<BoardState.Wall> nextWalls = new ArrayList<BoardState.Wall>();
        for (int i = 0; i < board.walls().size(); i++) {
            if (!capturedWalls.contains(i + 1)) {
                nextWalls.add(board.walls().get(i));
            }
        }
        nextWalls.add(newWall);
        List<BoardState.Point> nextPoints = new ArrayList<BoardState.Point>();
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

    double scoreOf(BoardState board, PlayerColor color, Game game) {
        List<BoardState.Wall> playerWalls = board.walls().stream()
                .filter(wall -> wall.owner() == color)
                .toList();
        int bonus = PolygonValidationService.getCapturedBonusPoints(
                game.getBonusPoints(),
                playerWalls
        ).stream().mapToInt(BoardState.BonusPoint::cost).sum();
        return playerWalls.stream().mapToDouble(wall -> PolygonGeometry.area(wall.boundary())).sum()
                + bonus;
    }

    boolean isInsideAnyWall(BoardState board, int x, int y) {
        return board.walls().stream().anyMatch(wall -> PolygonGeometry.strictlyInside(x, y, wall.boundary()));
    }

    void validateNewPoint(Game game, BoardState board, int x, int y, PlayerColor mover) {
        if (x < 0 || y < 0 || x > game.getSize() || y > game.getSize()) {
            throw ApiException.badRequest("Точка (" + x + ", " + y + ") вне поля");
        }
        if (board.hasPoint(x, y)) {
            throw ApiException.badRequest("На этой точке уже стоит точка");
        }
        if (isInsideAnyWall(board, x, y)) {
            throw ApiException.badRequest("Нельзя ставить точку внутри захваченной территории");
        }

        // проверяем соседство точек
        boolean playerHasPoints = board.points().stream().anyMatch(p -> p.color() == mover);
        if (playerHasPoints && !hasNeighborPoint(board, x, y, mover)) {
            throw ApiException.badRequest("Точку можно ставить только рядом со своей уже поставленной точкой");
        }
    }

    boolean hasNeighborPoint(BoardState board, int x, int y, PlayerColor mover) {
        return board.points().stream().anyMatch(p ->
                p.color() == mover && Math.abs(p.x() - x) <= 1 && Math.abs(p.y() - y) <= 1
        );
    }

    boolean hasFreePoint(BoardState board, int size) {
        return IntStream.rangeClosed(0, size).anyMatch(y ->
                IntStream.rangeClosed(0, size).anyMatch(x -> !board.hasPoint(x, y) && !isInsideAnyWall(board, x, y))
        );
    }

    List<BoardState.BonusPoint> generateBonusPoints(int count, Game game) {
        int size = game.getSize() + 1;
        List<BoardState.BonusPoint> bonusPoints = new ArrayList<BoardState.BonusPoint>();
        for (int i = 0; i < count; i++) {
            bonusPoints.add(
                    new BoardState.BonusPoint(new BoardState.Coords(
                            (int) (Math.random() * (size + 1)),
                            (int) (Math.random() * (size + 1))
                    ), 5)
            );
        }
        return bonusPoints;
    }
}