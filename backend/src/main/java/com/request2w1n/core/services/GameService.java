package com.request2w1n.core.services;

import com.request2w1n.core.dto.CreateGameRequest;
import com.request2w1n.core.dto.GameShortResponse;
import com.request2w1n.core.dto.GameStateResponse;
import com.request2w1n.core.dto.MoveRequest;
import com.request2w1n.core.dto.bot.BotDemoResponse;
import com.request2w1n.core.dto.bot.BotTurnResponse;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.models.enums.BotDifficulty;
import org.springframework.http.HttpStatus;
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
 * Вся логика партии в одном классе: создание, лобби, подключение, ход, завершение.
 * Читается сверху вниз в порядке эндпоинтов контроллера.
 * <p>
 * Геометрия вынесена в {@link PolygonGeometry}.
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
    private final BotMovePlanner botPlanner;
    private final BotClient botClient;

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

        if (request.mode() == GameMode.BOT) {
            game.setStatus(GameStatus.IN_PROGRESS);
            game.setBlackPlayer(creator);
            game.setCurrentTurn(PlayerColor.BLACK);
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

        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    // * ======================== GET /api/games/waiting ========================

    /**
     * Лобби: открытые ONLINE-игры.
     */
    @Transactional(readOnly = true)
    public List<GameShortResponse> waiting() {
        return gameRepository.findByStatusOrderByCreatedAtDesc(GameStatus.WAITING).stream()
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
            throw new IllegalStateException("К локальной игре нельзя подключиться");
        }
        if (game.getStatus() != GameStatus.WAITING) {
            throw new IllegalStateException("Игра уже не ждёт второго игрока");
        }

        User joiner = currentUserService.getById(userId);
        if (Objects.equals(userId, idOf(game.getBlackPlayer())) || Objects.equals(userId, idOf(game.getRedPlayer()))) {
            throw new IllegalStateException("Вы уже участвуете в этой игре");
        }

        if (game.getBlackPlayer() == null) {
            game.setBlackPlayer(joiner);
        } else {
            game.setRedPlayer(joiner);
        }

        game.setStatus(GameStatus.IN_PROGRESS);
        game.setCurrentTurn(randomColor());

        return GameStateResponse.from(gameRepository.save(game));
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
            throw new IllegalStateException("Игра ещё не началась или уже завершена");
        }
        if (!canMove(game, userId)) {
            throw new IllegalStateException("Сейчас ход другого игрока");
        }

        applyMove(game, request);
        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    public GameStateResponse setDifficulty(Long gameId, Long userId, BotDifficulty difficulty) {
        Game game = ownedBotGame(gameId, userId);
        game.setBotDifficulty(difficulty);
        return GameStateResponse.from(gameRepository.saveAndFlush(game));
    }

    public BotTurnResponse botTurn(Long gameId, Long userId, Long version) {
        Game game = ownedBotGame(gameId, userId);
        if (game.getCurrentTurn() != PlayerColor.RED || !Objects.equals(game.getVersion(), version)) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_BOT_TURN", "Позиция уже изменилась");
        }
        var candidate = chooseBotMove(game, RANDOM.nextLong());
        applyMove(game, candidate.move());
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
        var moves = botPlanner.candidates(game.getBoardState(), game.getSize(),
                PlayerColor.RED, game.getBotDifficulty(), seed);
        if (moves.isEmpty()) throw ApiException.badRequest("У компьютера нет разрешённых ходов");
        var request = botPlanner.request(moves, game.getBotDifficulty(), seed, game.getRedScore(), game.getBlackScore());
        String choice = botClient.choose(request).choiceId();
        return moves.stream().filter(move -> move.option().id().equals(choice)).findFirst().orElseThrow();
    }

    private Game ownedBotGame(Long gameId, Long userId) {
        Game game = getGameForUpdate(gameId);
        if (game.getMode() != GameMode.BOT || !Objects.equals(userId, idOf(game.getBlackPlayer()))) {
            throw ApiException.forbidden("Управлять ботом может только участник этой партии");
        }
        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.CONFLICT, "GAME_OVER", "Партия уже завершена");
        }
        return game;
    }

    private void applyMove(Game game, MoveRequest request) {
        PlayerColor mover = game.getCurrentTurn();
        BoardState board = game.getBoardState();
        boolean hasWall = request.boundary() != null && !request.boundary().isEmpty();

        if ((request.x() == null) != (request.y() == null)) {
            throw ApiException.badRequest("Передайте обе координаты точки");
        }
        // Новая точка (необязательна, если игрок ходит только стеной)
        if (request.x() != null && request.y() != null) {
            validateNewPoint(game, board, request.x(), request.y());
            board = board.withPoint(new BoardState.Point(request.x(), request.y(), mover));
        } else if (!hasWall) {
            // * Иначе ход был бы пустым: ни точки, ни стены — очередь просто перешла бы сопернику
            throw new IllegalStateException("Ход должен содержать точку или непустую стену");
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
                throw new IllegalStateException(result.error());
            }

            if (request.x() != null && !result.boundary().contains(new BoardState.Coords(request.x(), request.y()))) {
                throw ApiException.badRequest("Стена должна проходить через новую точку");
            }
            board = applyCapture(board, new BoardState.Wall(mover, result.boundary()), result.capturedWalls());
        }

        game.setBoardState(board);

        // Счёт всегда пересчитывается из стен — без накопления ошибок
        game.setBlackScore(scoreOf(board, PlayerColor.BLACK));
        game.setRedScore(scoreOf(board, PlayerColor.RED));

        // * Игрок сделал обычный ход вместо ответа на предложение завершить — предложение снимается
        game.setFinishOfferedBy(null);

        boolean extraTurn = hasWall && !game.isExtraTurn();
        game.setExtraTurn(extraTurn);
        if (!extraTurn) game.setCurrentTurn(mover.opponent());
        if (!hasFreePoint(board, game.getSize())
                && !botPlanner.hasWall(board, game.getSize(), game.getCurrentTurn())) {
            if (botPlanner.hasWall(board, game.getSize(), game.getCurrentTurn().opponent())) {
                game.setCurrentTurn(game.getCurrentTurn().opponent());
                game.setExtraTurn(false);
            } else {
                finish(game);
            }
        }
    }

    // * ======================== POST /api/games/{id}/finish ========================

    /**
     * LOCAL — завершает сразу. ONLINE — предложение и подтверждение соперником.
     */
    public GameStateResponse finish(Long gameId, Long userId) {
        Game game = getGameForUpdate(gameId);

        if (game.getStatus() == GameStatus.FINISHED) {
            throw new IllegalStateException("Игра уже завершена");
        }

        if (game.getMode() == GameMode.LOCAL) {
            if (!Objects.equals(userId, idOf(game.getBlackPlayer()))) {
                throw new IllegalStateException("Завершить локальную игру может только её создатель");
            }
            finish(game);
            return GameStateResponse.from(gameRepository.save(game));
        }

        if (game.getMode() == GameMode.BOT) {
            if (!Objects.equals(userId, idOf(game.getBlackPlayer()))) {
                throw ApiException.forbidden("Завершить партию может только её участник");
            }
            if (game.getRedScore() >= game.getBlackScore()) finish(game);
            return GameStateResponse.from(gameRepository.saveAndFlush(game));
        }

        // * ONLINE: предложить / согласиться
        PlayerColor playerColor = colorOf(game, userId);
        if (playerColor == null) {
            throw new IllegalStateException("Вы не участвуете в этой игре");
        }

        PlayerColor offeredBy = game.getFinishOfferedBy();
        if (offeredBy == null) {
            game.setFinishOfferedBy(playerColor);
        } else if (offeredBy == playerColor) {
            game.setFinishOfferedBy(null); // передумал
        } else {
            finish(game);
        }

        return GameStateResponse.from(gameRepository.save(game));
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
        return BotMovePlanner.blocked(board, new BoardState.Coords(x, y));
    }

    private void validateNewPoint(Game game, BoardState board, int x, int y) {
        if (x < 0 || y < 0 || x > game.getSize() || y > game.getSize()) {
            throw new IllegalStateException("Точка (" + x + ", " + y + ") вне поля");
        }
        if (board.hasPoint(x, y)) {
            throw new IllegalStateException("На этой точке уже стоит точка");
        }
        if (isInsideAnyWall(board, x, y)) {
            throw new IllegalStateException("Нельзя ставить точку внутри захваченной территории");
        }
    }

    private boolean hasFreePoint(BoardState board, int size) {
        return IntStream.rangeClosed(0, size).anyMatch(y ->
            IntStream.rangeClosed(0, size).anyMatch(x -> !board.hasPoint(x, y) && !isInsideAnyWall(board, x, y))
        );
    }

    private void finish(Game game) {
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

    private Game getGame(Long gameId) {
        return gameRepository.findById(gameId)
            .orElseThrow(() -> new IllegalStateException("Игра не найдена: " + gameId));
    }

    private Game getGameForUpdate(Long gameId) {
        return gameRepository.findForUpdate(gameId)
                .orElseThrow(() -> ApiException.notFound("Игра не найдена"));
    }

    private PlayerColor randomColor() {
        return RANDOM.nextBoolean() ? PlayerColor.BLACK : PlayerColor.RED;
    }
}
