package com.request2w1n.core.dto;


import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.BotDifficulty;
import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.models.enums.GameResult;
import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.models.enums.PlayerColor;
import com.request2w1n.core.models.enums.TurnTime;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Полное состояние партии для фронта: поле, стены, счёт, чей ход.
 */
public record GameStateResponse(
    Long id,
    int size,
    GameMode mode,
    GameStatus status,
    PlayerColor currentTurn,
    Long blackPlayerId,
    String blackPlayerEmail,
    Long redPlayerId,
    String redPlayerEmail,
    double blackScore,
    double redScore,
    GameResult winner,
    PlayerColor finishOfferedBy,
    List<BoardState.Point> points,
    List<BoardState.Wall> walls,
    LocalDateTime createdAt,
    Long version,
    BotDifficulty botDifficulty,
    BotDifficulty blackBotDifficulty,
    TurnTime turnTime,
    Instant turnDeadline,
    Instant serverTime,
    PlayerColor leftBy,
    boolean replayEnabled,
    int turnNumber,
    List<BoardState.Coords> treasures
) {

    public static GameStateResponse from(Game game) {
        BoardState board = game.getBoardState() == null ? BoardState.empty() : game.getBoardState();

        return new GameStateResponse(
            game.getId(),
            game.getSize(),
            game.getMode(),
            game.getStatus(),
            game.getCurrentTurn(),
            game.getBlackPlayer() == null ? null : game.getBlackPlayer().getId(),
            game.getBlackPlayer() == null ? null : game.getBlackPlayer().getEmail(),
            game.getRedPlayer() == null ? null : game.getRedPlayer().getId(),
            game.getRedPlayer() == null ? null : game.getRedPlayer().getEmail(),
            game.getBlackScore(),
            game.getRedScore(),
            game.getWinner(),
            game.getFinishOfferedBy(),
            board.points(),
            board.walls(),
            game.getCreatedAt(),
            game.getVersion(),
            game.getBotDifficulty(),
            game.getBlackBotDifficulty(),
            game.getTurnTime(),
            game.getTurnDeadline(),
            game.getTurnDeadline() == null ? null : Instant.now(),
            game.getLeftBy(),
            game.isReplayEnabled(),
            game.getTurnNumber(),
            game.getTreasures()
        );
    }
}
