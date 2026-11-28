package com.request2w1n.core.services;

import com.request2w1n.core.exception.ApiException;
import org.springframework.http.HttpStatus;
import com.request2w1n.core.dto.CreateGameRequest;
import com.request2w1n.core.dto.GameShortResponse;
import com.request2w1n.core.dto.GameStateResponse;
import com.request2w1n.core.dto.MoveRequest;
import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.models.enums.GameResult;
import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.models.enums.PlayerColor;
import com.request2w1n.core.repositories.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Прикладная логика партии: создание, лобби, подключение, ход, завершение.
 * Читается сверху вниз в порядке эндпоинтов контроллера.
 * <p>
 * Геометрия проверки, захвата и подсчёта общая: {@link PolygonGeometry}.
 * {@link BoardState} остаётся чистой структурой данных, без методов-вычислений.
 * <p>
 * Режим ONLINE синхронизируется коротким polling'ом: фронт раз в секунду дергает
 * {@code GET /api/games/{id}}. Отсюда два следствия, заложенных в код:
 * <ul>
 *     <li>запросы двух игроков приходят одновременно → в {@link Game} есть {@code @Version};</li>
 *     <li>любое устаревшее состояние на фронте самоисправляется следующим опросом,
 *     поэтому предложение завершить игру сбрасывается обычным ходом.</li>
 * </ul>
 */
@Service
@Transactional
@RequiredArgsConstructor
public class GameService {

    private static final Random RANDOM = new Random();

    private final GameRepository gameRepository;
    private final CurrentUserService currentUserService;
    private final PolygonValidationService polygonValidationService;
    private final GameMoveAvailability moveAvailability;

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
        game.setCurrentTurn(randomColor());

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

    // * ======================== GET /api/games/waiting ========================

    /**
     * Лобби: открытые ONLINE-игры.
     */
    @Transactional(readOnly = true)
    public List<GameShortResponse> waiting() {
        return gameRepository.findByStatusAndModeOrderByCreatedAtDesc(GameStatus.WAITING, GameMode.ONLINE).stream()
            .map(GameShortResponse::from)
            .toList();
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
        game.setCurrentTurn(randomColor());

        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    // * ======================== GET /api/games/{id} ========================

    @Transactional(readOnly = true)
    public GameStateResponse get(Long gameId) {
        return GameStateResponse.from(getGame(gameId));
    }

    // * ======================== POST /api/games/{id}/move ========================

    /**
     * Ход: точка и/или стена.
     * <p>
     * Стена валидна -> захваченные территории переходят игроку, вложенные стены стираются,
     * точки внутри новой территории перекрашиваются в цвет игрока, ход остаётся за ним.
     * Иначе — ход переходит сопернику.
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
                validateNewPoint(game, board, request.x(), request.y());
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

            // * Сохраняем границу от валидатора: без дубликата первой вершины
            // * Стена построена -> после захвата ход остаётся у игрока (внеочередной)
            board = applyCapture(board, new BoardState.Wall(mover, result.boundary()), result.capturedWalls());
        }

        game.setBoardState(board);

        // Счёт всегда пересчитывается из стен — без накопления ошибок
        game.setBlackScore(scoreOf(board, PlayerColor.BLACK));
        game.setRedScore(scoreOf(board, PlayerColor.RED));

        // * Игрок сделал обычный ход вместо ответа на предложение завершить — предложение снимается
        game.setFinishOfferedBy(null);

        // Стена построена — внеочередной ход, иначе передаём сопернику
        if (!hasWall) {
            game.setCurrentTurn(mover.opponent());
        }

        // Отсутствие свободных точек ещё не означает конец: по ТЗ можно ходить одной стеной.
        if (!hasFreePoint(board, game.getSize()) && !moveAvailability.hasWall(board, game.getSize(), game.getCurrentTurn())) {
            if (moveAvailability.hasWall(board, game.getSize(), game.getCurrentTurn().opponent())) {
                game.setCurrentTurn(game.getCurrentTurn().opponent());
            } else {
                finish(game);
            }
        }

        return GameStateResponse.from(gameRepository.saveAndFlush(game));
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

        // * ONLINE: предложить / согласиться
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

        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    // * ======================== Логика захвата и подсчёта ========================

    /**
     * Применяет захват территории: удаляет поглощённые стены, добавляет новую
     * и перекрашивает точки противника, оказавшиеся строго внутри новой границы.
     */
    private BoardState applyCapture(BoardState board, BoardState.Wall newWall, List<Integer> capturedWalls) {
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

    private double scoreOf(BoardState board, PlayerColor color) {
        return board.walls().stream()
            .filter(wall -> wall.owner() == color)
            .mapToDouble(wall -> PolygonGeometry.area(wall.boundary()))
            .sum();
    }

    private boolean isInsideAnyWall(BoardState board, int x, int y) {
        return board.walls().stream().anyMatch(wall -> PolygonGeometry.strictlyInside(x, y, wall.boundary()));
    }

    private void validateNewPoint(Game game, BoardState board, int x, int y) {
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

    private boolean hasFreePoint(BoardState board, int size) {
        return IntStream.rangeClosed(0, size).anyMatch(y ->
            IntStream.rangeClosed(0, size).anyMatch(x -> !board.hasPoint(x, y) && !isInsideAnyWall(board, x, y))
        );
    }

    private void finish(Game game) {
        game.setBlackScore(scoreOf(game.getBoardState(), PlayerColor.BLACK));
        game.setRedScore(scoreOf(game.getBoardState(), PlayerColor.RED));
        game.setStatus(GameStatus.FINISHED);
        game.setFinishOfferedBy(null);

        if (game.getBlackScore() > game.getRedScore()) {
            game.setWinner(GameResult.BLACK);
        } else if (game.getRedScore() > game.getBlackScore()) {
            game.setWinner(GameResult.RED);
        } else {
            game.setWinner(GameResult.DRAW);
        }
    }

    // * ======================== Доступ ========================

    /**
     * LOCAL — ходить может только создатель партии (за одним компьютером двое играют
     * через один аккаунт, а сторонний пользователь не должен вмешиваться).
     * ONLINE — только тот, чей сейчас цвет.
     */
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
