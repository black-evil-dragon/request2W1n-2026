package com.request2w1n.core.services;

import com.request2w1n.core.dto.CreateGameRequest;
import com.request2w1n.core.dto.GameShortResponse;
import com.request2w1n.core.dto.GameStateResponse;
import com.request2w1n.core.dto.LeaderboardEntryResponse;
import com.request2w1n.core.dto.MoveRequest;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.*;
import com.request2w1n.core.repositories.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Прикладная логика партии: создание, лобби, подключение, ход, завершение, рейтинг.
 * Читается сверху вниз в порядке эндпоинтов контроллера.
 * <p>
 * Геометрия проверки, захвата и подсчёта общая: {@link PolygonGeometry}.
 * {@link BoardState} остаётся чистой структурой данных, без методов-вычислений.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class GameService {

    private static final Random RANDOM = new Random();

    private final GameRepository gameRepository;
    private final CurrentUserService currentUserService;
    private final GameSseService sseService;
    private final PolygonValidationService polygonValidationService;
    private final GameMoveAvailability moveAvailability;
    private final GameRulesEngine gameRulesEngine;
    private final GameRatingService gameRatingService;

    // * ======================== POST /api/games ========================

    /**
     * LOCAL — сразу IN_PROGRESS, первый ход случайный.
     * ONLINE — WAITING, создатель садится за случайный цвет (второй займёт свободный).
     */
    public GameStateResponse create(CreateGameRequest request, Long userId) {
        User creator = currentUserService.getById(userId);

        Game game = new Game();
        game.setSize(request.size());
        game.setMode(request.mode());
        game.setBoardState(BoardState.empty());
        game.setFirstPlayer(request.firstPlayer());
        game.setCurrentTurn(resolveFirstTurn(request.firstPlayer()));
        game.setBonusPointCount(request.bonusPointsCount());
        game.setBonusPoints(gameRulesEngine.generateBonusPoints(request.bonusPointsCount(), game));

        if (request.mode() == GameMode.LOCAL) {
            game.setStatus(GameStatus.IN_PROGRESS);
            game.setBlackPlayer(creator);
            game.setRedPlayer(null);
        } else {
            game.setStatus(GameStatus.WAITING);
            if (RANDOM.nextBoolean()) {
                game.setBlackPlayer(creator);
            } else {
                game.setRedPlayer(creator);
            }
        }

        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    private PlayerColor resolveFirstTurn(FirstPlayer firstPlayer) {
        if (firstPlayer == FirstPlayer.RED) {
            return PlayerColor.RED;
        }
        if (firstPlayer == FirstPlayer.BLACK) {
            return PlayerColor.BLACK;
        }
        return randomColor();
    }

    // * ======================== GET /api/games/waiting ========================

    /**
     * Лобби: открытые ONLINE-игры, отсортированные по близости рейтинга.
     */
    @Transactional(readOnly = true)
    public List<GameShortResponse> waiting(Long userId) {
        int myRating = gameRatingService.ratingOf(userId);

        return gameRepository.findByStatusAndModeOrderByCreatedAtDesc(GameStatus.WAITING, GameMode.ONLINE).stream()
            .sorted(Comparator.comparingInt((Game game) -> gameRatingService.ratingGap(game, myRating)))
            .map(GameShortResponse::from)
            .toList();
    }

    // * ======================== POST /api/games/matchmaking ========================

    /**
     * Нахождение открытой ONLINE-игры с минимальной разницей в рейтинге или создание новой.
     */
    public GameStateResponse matchmaking(CreateGameRequest request, long userId) {
        int myRating = gameRatingService.ratingOf(userId);

        Game best = gameRepository.findByStatusAndModeOrderByCreatedAtDesc(GameStatus.WAITING, GameMode.ONLINE).stream()
            .filter(game -> game.getSize() == request.size())
            .filter(game -> !Objects.equals(userId, idOf(game.getBlackPlayer()))
                && !Objects.equals(userId, idOf(game.getRedPlayer())))
            .min(Comparator.comparingInt((Game game) -> gameRatingService.ratingGap(game, myRating)))
            .orElse(null);

        if (best == null) {
            CreateGameRequest online = new CreateGameRequest(request.size(), GameMode.ONLINE, 0, FirstPlayer.RANDOM);
            return create(online, userId);
        }
        return join(best.getId(), userId);
    }

    // * ======================== GET /api/leaderboard ========================

    /**
     * Таблица лидеров (топ-20 по рейтингу).
     */
    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> leaderboard() {
        return gameRatingService.leaderboard();
    }

    // * ======================== POST /api/games/{id}/join ========================

    /**
     * Второй игрок занимает свободный цвет, первый ход разыгрывается заново.
     */
    public GameStateResponse join(Long gameId, Long userId) {
        Game game = getGameForUpdate(gameId);

        if (game.getMode() != GameMode.ONLINE) {
            throw ApiException.badRequest("К локальной игре нельзя подключиться");
        }
        if (game.getStatus() != GameStatus.WAITING) {
            throw ApiException.badRequest("Игра уже не ждёт второго игрока");
        }

        User joiner = currentUserService.getById(userId);
        if (Objects.equals(userId, idOf(game.getBlackPlayer())) || Objects.equals(userId, idOf(game.getRedPlayer()))) {
            throw ApiException.badRequest("Вы уже участвуете в этой игре");
        }

        if (game.getBlackPlayer() == null) {
            game.setBlackPlayer(joiner);
        } else {
            game.setRedPlayer(joiner);
        }

        game.setStatus(GameStatus.IN_PROGRESS);
        game.setCurrentTurn(resolveFirstTurn(game.getFirstPlayer()));

        GameStateResponse response = GameStateResponse.from(gameRepository.saveAndFlush(game));
        sseService.broadcastAfterCommit(game.getId(), response);
        return response;
    }

    // * ======================== GET /api/games/{id} ========================

    @Transactional(readOnly = true)
    public GameStateResponse get(Long gameId) {
        return GameStateResponse.from(getGame(gameId));
    }

    // * ======================== GET /api/games/my ========================

    @Transactional(readOnly = true)
    public List<GameStateResponse> myActiveGames(Long userId) {
        return gameRepository.findActiveByUserId(userId).stream()
            .map(GameStateResponse::from)
            .toList();
    }

    // * ======================== POST /api/games/{id}/move ========================

    /**
     * Ход: точка и/или стена.
     */
    public GameStateResponse move(Long gameId, MoveRequest request, Long userId) {
        Game game = getGameForUpdate(gameId);

        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw ApiException.badRequest("Игра ещё не началась или уже завершена");
        }
        requireParticipant(game, userId);
        if (request.version() != null && !request.version().equals(game.getVersion())) {
            throw new ApiException(HttpStatus.CONFLICT, "GAME_STATE_CHANGED", "Состояние игры изменилось. Обновите поле.");
        }
        if (!canMove(game, userId)) {
            throw ApiException.badRequest("Сейчас ход другого игрока");
        }

        PlayerColor mover = game.getCurrentTurn();
        BoardState board = game.getBoardState();
        boolean hasWall = request.boundary() != null && !request.boundary().isEmpty();

        if ((request.x() == null) != (request.y() == null)) {
            throw ApiException.badRequest("Передайте обе координаты точки");
        }
        if (request.x() != null) {
            boolean onWall = hasWall && request.boundary().stream().anyMatch(point -> point != null
                && point.x() == request.x() && point.y() == request.y());
            boolean existingOwnPoint = board.points().stream().anyMatch(point -> point.x() == request.x()
                && point.y() == request.y() && point.color() == mover);
            // Старый UI передаёт x/y последней существующей вершины вместе со стеной.
            // Это ссылка на вершину, а не попытка поставить вторую точку в занятый узел.
            if (!(onWall && existingOwnPoint)) {
                gameRulesEngine.validateNewPoint(game, board, request.x(), request.y(), mover);
                if (hasWall && !onWall) {
                    throw ApiException.badRequest("Новая точка должна входить в строящуюся стену");
                }
                board = board.withPoint(new BoardState.Point(request.x(), request.y(), mover));
            }
        } else if (!hasWall) {
            throw ApiException.badRequest("Ход должен содержать точку или непустую стену");
        }

        // Стена (необязательна)
        if (hasWall) {
            List<BoardState.Coords> boundary = request.boundary().stream()
                .map(c -> new BoardState.Coords(c.x(), c.y()))
                .toList();

            PolygonValidationService.Result result = polygonValidationService.validateAndCapture(
                game.getSize(),
                board.points(),
                board.walls(),
                boundary,
                mover
            );

            if (!result.valid()) {
                throw ApiException.badRequest(result.error());
            }

            // Сохраняем границу от валидатора: без дубликата первой вершины
            // Стена построена -> после захвата ход остаётся у игрока (внеочередной)
            board = gameRulesEngine.applyCapture(board, new BoardState.Wall(mover, result.boundary()), result.capturedWalls());
        }

        game.setBoardState(board);

        // Счёт всегда пересчитывается из стен — без накопления ошибок
        game.setBlackScore(gameRulesEngine.scoreOf(board, PlayerColor.BLACK, game));
        game.setRedScore(gameRulesEngine.scoreOf(board, PlayerColor.RED, game));

        // * Игрок сделал обычный ход вместо ответа на предложение завершить — предложение снимается
        game.setFinishOfferedBy(null);

        // После границы даётся 1 доп. ход, но двух доп. ходов подряд не даётся
        if (hasWall && !game.isExtraTurnUsed()) {
            game.setExtraTurnUsed(true); // даём один доп. ход, currentTurn остаётся mover
        } else {
            game.setExtraTurnUsed(false);
            game.setCurrentTurn(mover.opponent());
        }

        // Отсутствие свободных точек ещё не означает конец: по ТЗ можно ходить одной стеной.
        if (!gameRulesEngine.hasFreePoint(board, game.getSize()) && !moveAvailability.hasWall(board, game.getSize(), game.getCurrentTurn())) {
            if (moveAvailability.hasWall(board, game.getSize(), game.getCurrentTurn().opponent())) {
                game.setCurrentTurn(game.getCurrentTurn().opponent());
            } else {
                finish(game);
            }
        }
        GameStateResponse response = GameStateResponse.from(gameRepository.saveAndFlush(game));
        sseService.broadcastAfterCommit(game.getId(), response);
        return response;
    }
    // * ======================== POST /api/games/{id}/finish ========================
    /**
     * LOCAL — завершает сразу. ONLINE — предложение и подтверждение соперником.
     */
    public GameStateResponse finish(Long gameId, Long userId) {
        Game game = getGameForUpdate(gameId);
        requireParticipant(game, userId);
        if (game.getStatus() == GameStatus.FINISHED) {
            return GameStateResponse.from(game);
        }
        if (game.getStatus() == GameStatus.WAITING) {
            game.setStatus(GameStatus.FINISHED);
            game.setWinner(null); // ожидание отменено, сыгранной партии и ничьей не было
            game.setFinishOfferedBy(null);
            return GameStateResponse.from(gameRepository.saveAndFlush(game));
        }
        if (game.getMode() == GameMode.LOCAL) {
            if (!Objects.equals(userId, idOf(game.getBlackPlayer()))) {
                throw ApiException.forbidden("Завершить локальную игру может только её создатель");
            }
            finish(game);
            return GameStateResponse.from(gameRepository.saveAndFlush(game));
        }
        // ONLINE: предложить / согласиться
        PlayerColor playerColor = colorOf(game, userId);
        if (playerColor == null) {
            throw ApiException.forbidden("Вы не участвуете в этой игре");
        }
        PlayerColor offeredBy = game.getFinishOfferedBy();
        if (offeredBy == null) {
            game.setFinishOfferedBy(playerColor);
        } else if (offeredBy == playerColor) {
            game.setFinishOfferedBy(null); // передумал
        } else {
            finish(game);
        }
        GameStateResponse response = GameStateResponse.from(gameRepository.saveAndFlush(game));
        sseService.broadcastAfterCommit(game.getId(), response);
        return response;
    }

    private void finish(Game game) {
        game.setBlackScore(gameRulesEngine.scoreOf(game.getBoardState(), PlayerColor.BLACK, game));
        game.setRedScore(gameRulesEngine.scoreOf(game.getBoardState(), PlayerColor.RED, game));
        game.setStatus(GameStatus.FINISHED);
        game.setFinishOfferedBy(null);
        if (game.getBlackScore() > game.getRedScore()) {
            game.setWinner(GameResult.BLACK);
        } else if (game.getRedScore() > game.getBlackScore()) {
            game.setWinner(GameResult.RED);
        } else {
            game.setWinner(GameResult.DRAW);
        }
        if (game.getMode() == GameMode.ONLINE
            && game.getBlackPlayer() != null
            && game.getRedPlayer() != null) {
            gameRatingService.applyElo(game);
        }
    }
    // * ======================== Доступ и рейтинг ========================
    private boolean canMove(Game game, Long userId) {
        if (game.getMode() == GameMode.LOCAL) {
            return Objects.equals(userId, idOf(game.getBlackPlayer()));
        }
        return colorOf(game, userId) == game.getCurrentTurn();
    }
    private PlayerColor colorOf(Game game, Long userId) {
        if (Objects.equals(userId, idOf(game.getBlackPlayer()))) {
            return PlayerColor.BLACK;
        }
        if (Objects.equals(userId, idOf(game.getRedPlayer()))) {
            return PlayerColor.RED;
        }
        return null;
    }
    private Long idOf(User user) {
        return user == null ? null : user.getId();
    }
    private void requireParticipant(Game game, Long userId) {
        if (colorOf(game, userId) == null) {
            throw ApiException.forbidden("Вы не участвуете в этой игре");
        }
    }
    private Game getGameForUpdate(Long gameId) {
        return gameRepository.findForUpdate(gameId)
            .orElseThrow(() -> ApiException.notFound("Игра не найдена: " + gameId));
    }
    private Game getGame(Long gameId) {
        return gameRepository.findById(gameId)
            .orElseThrow(() -> ApiException.notFound("Игра не найдена: " + gameId));
    }
    private PlayerColor randomColor() {
        return RANDOM.nextBoolean() ? PlayerColor.BLACK : PlayerColor.RED;
    }
}
