package com.request2w1n.core.services;

import com.request2w1n.core.exception.ApiException;
import org.springframework.http.HttpStatus;
import com.request2w1n.core.dto.CreateGameRequest;
import com.request2w1n.core.dto.GameShortResponse;
import com.request2w1n.core.dto.GameStateResponse;
import com.request2w1n.core.dto.MoveRequest;
import com.request2w1n.core.dto.GameReplayPage;
import com.request2w1n.core.dto.bot.BotDemoResponse;
import com.request2w1n.core.dto.bot.BotTurnResponse;
import com.request2w1n.core.models.enums.BotDifficulty;
import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.GameTurn;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.models.enums.GameResult;
import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.models.enums.PlayerColor;
import com.request2w1n.core.models.enums.TurnTime;
import com.request2w1n.core.models.enums.FirstPlayer;
import com.request2w1n.core.repositories.GameRepository;
import com.request2w1n.core.repositories.GameTurnRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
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
    private final BotMovePlanner botPlanner;
    private final BotClient botClient;
    private final GameTurnRepository gameTurns;
    private final GameRatingService ratings;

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
        game.setCurrentTurn(firstTurn(request));
        game.setTreasures(generateTreasures(game.getSize(), Objects.requireNonNullElse(request.bonusPointsCount(), 0)));
        game.setTurnTime(request.mode() == GameMode.DEMO ? TurnTime.UNLIMITED
                : Objects.requireNonNullElse(request.turnTime(), TurnTime.UNLIMITED));
        game.setReplayEnabled(true);

        if (request.mode() == GameMode.DEMO) {
            game.setStatus(GameStatus.IN_PROGRESS);
            game.setBlackPlayer(creator);
            game.setBlackBotDifficulty(Objects.requireNonNullElse(request.blackBotDifficulty(), BotDifficulty.MEDIUM));
            game.setBotDifficulty(Objects.requireNonNullElse(request.botDifficulty(), BotDifficulty.MAX));
        } else if (request.mode() == GameMode.BOT) {
            game.setStatus(GameStatus.IN_PROGRESS);
            game.setBlackPlayer(creator);
            game.setBotDifficulty(request.botDifficulty() == null ? BotDifficulty.MEDIUM : request.botDifficulty());
        } else if (request.mode() == GameMode.LOCAL) {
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

        resetClock(game);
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
        resetClock(game);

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

        requireTimeRemaining(game);
        playMove(game, request);
        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    public GameStateResponse setDifficulty(Long gameId, Long userId, BotDifficulty difficulty) {
        Game game = ownedBotGame(gameId, userId);
        if (game.getMode() != GameMode.BOT) throw ApiException.badRequest("Стратегии демопартии задаются при создании");
        game.setBotDifficulty(difficulty);
        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    public BotTurnResponse botTurn(Long gameId, Long userId, Long version) {
        Game game = ownedBotGame(gameId, userId);
        if ((game.getMode() == GameMode.BOT && game.getCurrentTurn() != PlayerColor.RED) ||
                !Objects.equals(game.getVersion(), version)) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_BOT_TURN", "Позиция уже изменилась");
        }
        requireTimeRemaining(game);
        var candidate = chooseBotMove(game, RANDOM.nextLong());
        requireTimeRemaining(game);
        playMove(game, candidate.move());
        return new BotTurnResponse(GameStateResponse.from(gameRepository.saveAndFlush(game)),
                candidate.move(), candidate.option());
    }

    @Transactional(readOnly = true)
    public BotDemoResponse demonstrate(String position) {
        Game game = new Game();
        game.setSize(4);
        game.setMode(GameMode.BOT);
        game.setStatus(GameStatus.IN_PROGRESS);
        game.setCurrentTurn(PlayerColor.RED);
        game.setBotDifficulty(BotDifficulty.MAX);
        boolean block = switch (position) {
            case "capture" -> false;
            case "block" -> true;
            default -> throw ApiException.badRequest("Неизвестная демонстрационная позиция");
        };
        PlayerColor shape = block ? PlayerColor.BLACK : PlayerColor.RED;
        game.setBoardState(new BoardState(List.of(
                new BoardState.Point(1, 2, shape),
                new BoardState.Point(2, 1, shape),
                new BoardState.Point(3, 2, shape),
                new BoardState.Point(2, 2, shape.opponent())), List.of()));
        GameStateResponse before = GameStateResponse.from(game);
        var candidate = chooseBotMove(game, 0);
        applyMove(game, candidate.move());
        return new BotDemoResponse(before, new BotTurnResponse(GameStateResponse.from(game),
                candidate.move(), candidate.option()));
    }

    private BotMovePlanner.Candidate chooseBotMove(Game game, long seed) {
        PlayerColor color = game.getCurrentTurn();
        BotDifficulty difficulty = color == PlayerColor.BLACK ? game.getBlackBotDifficulty() : game.getBotDifficulty();
        var moves = botPlanner.candidates(game.getBoardState(), game.getSize(), color, difficulty, seed, game.getTreasures());
        if (moves.isEmpty()) {
            var boundary = moveAvailability.findWall(game.getBoardState(), game.getSize(), color);
            var wall = botPlanner.wallOnly(game.getBoardState(), game.getSize(), color, boundary,
                    game.getTreasures());
            if (wall == null) throw ApiException.badRequest("У компьютера нет разрешённых ходов");
            moves = List.of(wall);
        }
        boolean red = color == PlayerColor.RED;
        var request = botPlanner.request(moves, difficulty, seed,
                red ? game.getRedScore() : game.getBlackScore(), red ? game.getBlackScore() : game.getRedScore());
        String choice = botClient.choose(request).choiceId();
        return moves.stream().filter(move -> move.option().id().equals(choice)).findFirst().orElseThrow();
    }

    private Game ownedBotGame(Long gameId, Long userId) {
        Game game = getGameForUpdate(gameId);
        if ((game.getMode() != GameMode.BOT && game.getMode() != GameMode.DEMO) ||
                !Objects.equals(userId, idOf(game.getBlackPlayer()))) {
            throw ApiException.forbidden("Управлять ботом может только участник этой партии");
        }
        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.CONFLICT, "GAME_OVER", "Партия уже завершена");
        }
        return game;
    }

    private void playMove(Game game, MoveRequest request) {
        PlayerColor actor = game.getCurrentTurn();
        Double wallArea = applyMove(game, request);
        resetClock(game);
        recordTurn(game, actor, wallArea);
    }

    private Double applyMove(Game game, MoveRequest request) {
        PlayerColor mover = game.getCurrentTurn();
        BoardState board = game.getBoardState();
        boolean hasWall = request.boundary() != null && !request.boundary().isEmpty();
        Double wallArea = null;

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
            if (request.boundary().stream().anyMatch(Objects::isNull)) {
                throw ApiException.badRequest("Некорректная вершина стены");
            }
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
            wallArea = PolygonGeometry.area(result.boundary());
        }

        game.setBoardState(board);

        // Счёт всегда пересчитывается из стен — без накопления ошибок
        recalculateScores(game);

        // * Игрок сделал обычный ход вместо ответа на предложение завершить — предложение снимается
        game.setFinishOfferedBy(null);

        boolean extraTurn = hasWall && !game.isExtraTurn();
        game.setExtraTurn(extraTurn);
        if (!extraTurn) game.setCurrentTurn(mover.opponent());

        advanceIfNoLegalMove(game);
        return wallArea;
    }

    private void advanceIfNoLegalMove(Game game) {
        BoardState board = game.getBoardState();
        if (!hasFreePoint(board, game.getSize()) && !moveAvailability.hasWall(board, game.getSize(), game.getCurrentTurn())) {
            if (moveAvailability.hasWall(board, game.getSize(), game.getCurrentTurn().opponent())) {
                game.setCurrentTurn(game.getCurrentTurn().opponent());
                game.setExtraTurn(false);
            } else {
                finish(game);
            }
        }

    }

    public void expireTurn(Long id) {
        var game = gameRepository.findForUpdate(id).orElse(null);
        if (game == null || game.getStatus() != GameStatus.IN_PROGRESS || !deadlineReached(game)) return;
        PlayerColor actor = game.getCurrentTurn();
        game.setCurrentTurn(actor.opponent());
        game.setExtraTurn(false);
        game.setFinishOfferedBy(null);
        advanceIfNoLegalMove(game);
        resetClock(game);
    }

    @Transactional(readOnly = true)
    public GameReplayPage replay(Long id, Long userId, int after) {
        Game game = getGame(id);
        requireParticipant(game, userId);
        if (game.getStatus() != GameStatus.FINISHED) {
            throw ApiException.badRequest("Повтор доступен после завершения партии");
        }
        if (!game.isReplayEnabled()) return new GameReplayPage(0, List.of());
        var frames = gameTurns.findByGameIdAndTurnNumberGreaterThanOrderByTurnNumber(id, after, PageRequest.of(0, 100))
                .stream().map(GameReplayPage.Frame::from).toList();
        return new GameReplayPage(game.getTurnNumber(), frames);
    }

    public GameStateResponse leave(Long id, Long userId) {
        Game game = getGameForUpdate(id);
        requireParticipant(game, userId);
        if (game.getStatus() == GameStatus.FINISHED) return GameStateResponse.from(game);
        if (game.getStatus() == GameStatus.WAITING) return finish(id, userId);
        if (game.getMode() == GameMode.DEMO) return finish(id, userId);

        PlayerColor leavingColor = colorOf(game, userId);
        game.setLeftBy(leavingColor);
        recalculateScores(game);
        completeGame(game, leavingColor == PlayerColor.BLACK ? GameResult.RED : GameResult.BLACK);
        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    private void resetClock(Game game) {
        TurnTime time = game.getTurnTime();
        game.setTurnDeadline(game.getStatus() == GameStatus.IN_PROGRESS && time.seconds() > 0
                ? Instant.now().plusSeconds(time.seconds()) : null);
    }

    private boolean deadlineReached(Game game) {
        return game.getTurnDeadline() != null && !game.getTurnDeadline().isAfter(Instant.now());
    }

    private void requireTimeRemaining(Game game) {
        if (deadlineReached(game)) {
            throw new ApiException(HttpStatus.CONFLICT, "TURN_EXPIRED", "Время на ход истекло");
        }
    }

    private void recordTurn(Game game, PlayerColor actor, Double wallArea) {
        if (!game.isReplayEnabled()) return;
        game.setTurnNumber(game.getTurnNumber() + 1);
        gameTurns.save(new GameTurn(game, actor, wallArea));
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

        if (game.getMode() == GameMode.LOCAL || game.getMode() == GameMode.DEMO) {
            if (!Objects.equals(userId, idOf(game.getBlackPlayer()))) {
                throw ApiException.forbidden("Завершить локальную игру может только её создатель");
            }
            finish(game);
            return GameStateResponse.from(gameRepository.saveAndFlush(game));
        }

        if (game.getMode() == GameMode.BOT) {
            if (game.getRedScore() >= game.getBlackScore()) finish(game);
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

    private void recalculateScores(Game game) {
        var walls = game.getBoardState().walls();
        game.setBlackScore(TerritoryScoring.score(walls, PlayerColor.BLACK, game.getTreasures()));
        game.setRedScore(TerritoryScoring.score(walls, PlayerColor.RED, game.getTreasures()));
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
        recalculateScores(game);
        int difference = Double.compare(game.getBlackScore(), game.getRedScore());
        completeGame(game, difference == 0 ? GameResult.DRAW : difference > 0 ? GameResult.BLACK : GameResult.RED);
    }

    private void completeGame(Game game, GameResult winner) {
        game.setStatus(GameStatus.FINISHED);
        game.setFinishOfferedBy(null);
        game.setTurnDeadline(null);
        game.setWinner(winner);
        ratings.applyResult(game);
    }

    // * ======================== Доступ ========================

    /**
     * LOCAL — ходить может только создатель партии (за одним компьютером двое играют
     * через один аккаунт, а сторонний пользователь не должен вмешиваться).
     * ONLINE — только тот, чей сейчас цвет.
     */
    private boolean canMove(Game game, Long userId) {
        if (game.getMode() == GameMode.DEMO) return false;
        if (game.getMode() == GameMode.LOCAL) {
            return Objects.equals(userId, idOf(game.getBlackPlayer()));
        }
        return colorOf(game, userId) == game.getCurrentTurn();
    }

    private PlayerColor colorOf(Game game, Long userId) {
        if (userId == null) return null;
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

    private PlayerColor firstTurn(CreateGameRequest request) {
        if (request.mode() == GameMode.ONLINE) return randomColor();
        FirstPlayer fallback = request.mode() == GameMode.BOT ? FirstPlayer.BLACK : FirstPlayer.RANDOM;
        return switch (Objects.requireNonNullElse(request.firstPlayer(), fallback)) {
            case RANDOM -> randomColor();
            case BLACK -> PlayerColor.BLACK;
            case RED -> PlayerColor.RED;
        };
    }

    private List<BoardState.Coords> generateTreasures(int size, int count) {
        if (count == 0) return List.of();
        var cells = new ArrayList<BoardState.Coords>(size * size);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) cells.add(new BoardState.Coords(x, y));
        Collections.shuffle(cells, RANDOM);
        return List.copyOf(cells.subList(0, count));
    }
}
