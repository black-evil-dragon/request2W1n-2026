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
import com.request2w1n.core.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.stream.IntStream;

import static com.request2w1n.core.services.PolygonGeometry.area;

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
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final GameSseService sseService;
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
        game.setFirstPlayer(request.firstPlayer());
        game.setCurrentTurn(resolveFirstTurn(request.firstPlayer()));
        game.setBonusPointCount(request.bonusPointsCount());
        game.setBonusPoints(generateBonusPoints(request.bonusPointsCount(), game));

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
        int myRating = ratingOf(userId);

        return gameRepository.findByStatusAndModeOrderByCreatedAtDesc(GameStatus.WAITING, GameMode.ONLINE).stream()
            .sorted(Comparator.comparingInt((Game game) -> ratingGap(game, myRating)))
            .map(GameShortResponse::from)
            .toList();
    }

    // * ======================== POST /api/games/matchmaking ========================

    /**
     * Нахождение открытой ONLINE-игры с минимальной разницей в рейтинге или создание новой.
     */
    public GameStateResponse matchmaking(CreateGameRequest request, long userId) {
        int myRating = ratingOf(userId);

        Game best = gameRepository.findByStatusAndModeOrderByCreatedAtDesc(GameStatus.WAITING, GameMode.ONLINE).stream()
            .filter(game -> game.getSize() == request.size())
            .filter(game -> !Objects.equals(userId, idOf(game.getBlackPlayer()))
                && !Objects.equals(userId, idOf(game.getRedPlayer())))
            .min(Comparator.comparingInt((Game game) -> ratingGap(game, myRating)))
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
        return userRepository.findAllByOrderByRatingDesc(PageRequest.of(0, 20)).stream()
            .map(LeaderboardEntryResponse::from)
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
                validateNewPoint(game, board, request.x(), request.y(), mover);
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
            board = applyCapture(board, new BoardState.Wall(mover, result.boundary()), result.capturedWalls());
        }

        game.setBoardState(board);

        // Счёт всегда пересчитывается из стен — без накопления ошибок
        game.setBlackScore(scoreOf(board, PlayerColor.BLACK, game));
        game.setRedScore(scoreOf(board, PlayerColor.RED, game));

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
        if (!hasFreePoint(board, game.getSize()) && !moveAvailability.hasWall(board, game.getSize(), game.getCurrentTurn())) {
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
    // * ======================== Логика захвата и подсчёта ========================
    private BoardState applyCapture(BoardState board, BoardState.Wall newWall, List capturedWalls) {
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

    /**
     * Алгоритм Ray Casting (метод луча) для проверки строгого вхождения точки в полигон.
     * Работает за O(N), где N — количество вершин границы.
     *
     * @param px       координата X проверяемой точки
     * @param py       координата Y проверяемой точки
     * @param boundary вершины полигона в порядке обхода
     * @return true, если точка находится строго внутри (не на границе)
     */
    private boolean isStrictlyInside(int px, int py, List<BoardState.Coords> boundary) {
        boolean inside = false;
        int n = boundary.size();

        for (int i = 0, j = n - 1; i < n; j = i++) {
            BoardState.Coords vi = boundary.get(i);
            BoardState.Coords vj = boundary.get(j);

            if (isPointOnSegment(px, py, vi, vj)) {
                return false;
            }

            boolean intersect = ((vi.y() > py) != (vj.y() > py))
                && (px < (vj.x() - vi.x()) * (py - vi.y()) / (double) (vj.y() - vi.y()) + vi.x());

            if (intersect) {
                inside = !inside;
            }
        }
        return inside;
    }

    private boolean isPointOnSegment(int px, int py, BoardState.Coords a, BoardState.Coords b) {
        // Векторное произведение == 0 -> точки на одной прямой
        long cross = (long) (px - a.x()) * (b.y() - a.y()) - (long) (py - a.y()) * (b.x() - a.x());
        if (cross != 0) {
            return false;
        }
        // Проверяем, что (px, py) лежит внутри ограничивающего прямоугольника отрезка
        return  px >= Math.min(a.x(), b.x()) &&
                px <= Math.max(a.x(), b.x()) &&
                py >= Math.min(a.y(), b.y()) &&
                py <= Math.max(a.y(), b.y());
    }

    private double scoreOf(BoardState board, PlayerColor color, Game game) {
        List<BoardState.Wall> playerWalls = board.walls().stream()
                .filter(wall -> wall.owner() == color)
                        .toList();
        int bonus = PolygonValidationService.getCapturedBonusPoints(
                game.getBonusPoints(),
                playerWalls
        ).stream().mapToInt(BoardState.BonusPoint::cost).sum();
        return playerWalls.stream().mapToDouble(wall -> area(wall.boundary())).sum()
                + bonus;
    }
    private boolean isInsideAnyWall(BoardState board, int x, int y) {
        return board.walls().stream().anyMatch(wall -> PolygonGeometry.strictlyInside(x, y, wall.boundary()));
    }
    private void validateNewPoint(Game game, BoardState board, int x, int y, PlayerColor mover) {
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

    private boolean hasNeighborPoint(BoardState board, int x, int y, PlayerColor mover) {
        return board.points().stream().anyMatch(p ->
                p.color() == mover && Math.abs(p.x() - x) <= 1 && Math.abs(p.y() - y) <= 1
        );
    }

    private boolean hasFreePoint(BoardState board, int size) {
        return IntStream.rangeClosed(0, size).anyMatch(y ->
            IntStream.rangeClosed(0, size).anyMatch(x -> !board.hasPoint(x, y) && !isInsideAnyWall(board, x, y))
        );
    }
    private void finish(Game game) {
        game.setBlackScore(scoreOf(game.getBoardState(), PlayerColor.BLACK, game));
        game.setRedScore(scoreOf(game.getBoardState(), PlayerColor.RED, game));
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
            applyElo(game);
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
    private int ratingGap(Game game, int myRating) {
        User creator = game.getBlackPlayer() != null ? game.getBlackPlayer() : game.getRedPlayer();
        if (creator == null) {
            return Integer.MAX_VALUE;
        }
        return Math.abs(creator.getRating() - myRating);
    }
    private void applyElo(Game game) {
        User black = game.getBlackPlayer();
        User red = game.getRedPlayer();
        int ratingA = black.getRating();
        int ratingB = red.getRating();
        double expectedBlack = 1.0 / (1.0 + Math.pow(10.0, (ratingB - ratingA) / 400.0));
        double expectedRed = 1.0 - expectedBlack;
        double scoreBlack = switch (game.getWinner()) {
            case BLACK -> 1.0;
            case RED -> 0.0;
            case DRAW -> 0.5;
        };
        double scoreRed = 1.0 - scoreBlack;
        black.setRating(Math.max(0, ratingA + (int) Math.round(30 * (scoreBlack - expectedBlack))));
        red.setRating(Math.max(0, ratingB + (int) Math.round(30 * (scoreRed - expectedRed))));
    }
    private Long idOf(User user) {
        return user == null ? null : user.getId();
    }
    private int ratingOf(Long userId) {
        return currentUserService.getById(userId).getRating();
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

    private List<BoardState.BonusPoint> generateBonusPoints(int count, Game game) {
        int size = game.getSize() + 1;
        List<BoardState.BonusPoint> bonusPoints = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            bonusPoints.add(
                    new BoardState.BonusPoint (new BoardState.Coords(
                            (int) (Math.random() * (size+1)),
                            (int) (Math.random() * (size+1))
                    ), 5)
            );
        }
        return bonusPoints;
    }
}
