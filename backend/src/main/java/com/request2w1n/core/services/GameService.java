package com.request2w1n.core.services;

import com.request2w1n.core.dto.*;
import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.User;
import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.models.enums.GameResult;
import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.models.enums.PlayerColor;
import com.request2w1n.core.repositories.GameRepository;
import com.request2w1n.core.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.IntStream;

/**
 * Вся логика партии в одном классе: создание, лобби, подключение, ход, завершение.
 * Читается сверху вниз в порядке эндпоинтов контроллера.
 * <p>
 * Вся геометрия — здесь: {@link #isStrictlyInside} (ray casting) и {@link #isInsideAnyWall}.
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
    private final UserRepository userRepository;

    private final CurrentUserService currentUserService;
    private final PolygonValidationService polygonValidationService;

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

        return GameStateResponse.from(gameRepository.save(game));
    }

    // * ======================== GET /api/games/waiting ========================

    /**
     * Лобби: открытые ONLINE-игры.
     */
    @Transactional(readOnly = true)
    public List<GameShortResponse> waiting(Long userId) {
        int myRating = currentUserService.getById(userId).getRating();

        return gameRepository.findByStatusOrderByCreatedAtDesc(GameStatus.WAITING).stream()
            .sorted(Comparator.comparingInt((Game game) -> ratingGap(game, myRating)))
            .map(GameShortResponse::from)
            .toList();
    }

    // нахождение игры по рейтингу
    public GameStateResponse matchmaking(CreateGameRequest request, long userId){
        Game best = gameRepository.findByStatusOrderByCreatedAtDesc(GameStatus.WAITING).stream()
            .filter(game -> game.getSize() == request.size())
            .filter(game -> !Objects.equals(userId, idOf(game.getBlackPlayer())))
            .min(Comparator.comparingInt((Game game) -> ratingGap(game, ratingOf(userId))))
            .orElse(null);

        if (best == null){
            // Вне зависимости от запроса с фронта, кидаем в онлайн-мод
            CreateGameRequest online = new CreateGameRequest(request.size(), GameMode.ONLINE);
            return create(online, userId);
        }
        return join(best.getId(), userId);
    }

    // todo проверить работоспособность
    // доска лидеров
    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> leaderboard(){
        return userRepository.findAllByOrderByRatingDesc(PageRequest.of(0, 20)).stream()
            .map(LeaderboardEntryResponse::from)
            .toList();
    }

    // * ======================== POST /api/games/{id}/join ========================

    /**
     * Второй игрок занимает свободный цвет, первый ход разыгрывается заново.
     */
    public GameStateResponse join(Long gameId, Long userId) {
        Game game = getGame(gameId);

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
     * <p>
     * Стена валидна -> захваченные территории переходят игроку, вложенные стены стираются,
     * точки внутри новой территории перекрашиваются в цвет игрока, ход остаётся за ним.
     * Иначе — ход переходит сопернику.
     */
    public GameStateResponse move(Long gameId, MoveRequest request, Long userId) {
        Game game = getGame(gameId);

        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException("Игра ещё не началась или уже завершена");
        }
        if (!canMove(game, userId)) {
            throw new IllegalStateException("Сейчас ход другого игрока");
        }

        PlayerColor mover = game.getCurrentTurn();
        BoardState board = game.getBoardState();
        boolean hasWall = request.boundary() != null && !request.boundary().isEmpty();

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

            // * Сохраняем границу от валидатора: без дубликата первой вершины
            // * Стена построена -> после захвата ход остаётся у игрока (внеочередной)
            board = applyCapture(board, new BoardState.Wall(mover, boundary), result.capturedWalls());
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

        // Конец игры: свободных узлов вне стен не осталось
        if (!hasFreePoint(board, game.getSize())) {
            finish(game);
        }

        return GameStateResponse.from(gameRepository.save(game));
    }

    // * ======================== POST /api/games/{id}/finish ========================

    /**
     * LOCAL — завершает сразу. ONLINE — предложение и подтверждение соперником.
     */
    public GameStateResponse finish(Long gameId, Long userId) {
        Game game = getGame(gameId);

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
            if (!capturedWalls.contains(i)) {
                nextWalls.add(board.walls().get(i));
            }
        }
        nextWalls.add(newWall);

        List<BoardState.Point> nextPoints = new ArrayList<>();
        PlayerColor newOwner = newWall.owner();
        List<BoardState.Coords> boundary = newWall.boundary();

        for (BoardState.Point p : board.points()) {
            if (p.color() != newOwner && isStrictlyInside(p.x(), p.y(), boundary)) {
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

    private double scoreOf(BoardState board, PlayerColor color) {
        return board.walls().stream()
            .filter(wall -> wall.owner() == color)
            .mapToDouble(wall -> area(wall.boundary()))
            .sum();
    }

    private boolean isInsideAnyWall(BoardState board, int x, int y) {
        return board.walls().stream().anyMatch(wall -> isStrictlyInside(x, y, wall.boundary()));
    }

    /**
     * Площадь многоугольника по формуле Гаусса, в клетках.
     * <p>
     * Тип {@code double}, а не {@code int}: фигура из целочисленных узлов может иметь
     * полуцелую площадь (например, треугольник (0,0)-(3,0)-(0,1) = 1.5 клетки),
     * и целочисленное деление теряло бы половину очков.
     */
    private double area(List<BoardState.Coords> boundary) {
        long twiceArea = 0;
        for (int i = 0; i < boundary.size(); i++) {
            BoardState.Coords a = boundary.get(i);
            BoardState.Coords b = boundary.get((i + 1) % boundary.size());
            twiceArea += (long) a.x() * b.y() - (long) b.x() * a.y();
        }
        return Math.abs(twiceArea) / 2.0;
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

        if (game.getMode() == GameMode.ONLINE
            && game.getBlackPlayer() != null
            && game.getRedPlayer() != null) {
            applyElo(game);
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

        // шанс на победу
        double expectedBlack = 1.0 / (1.0 + Math.pow(10.0, (ratingB - ratingA) / 400.0));
        double expectedRed = 1.0 - expectedBlack;

        double scoreBlack = switch (game.getWinner()) {
            case BLACK -> 1.0;
            case RED -> 0.0;
            case DRAW -> 0.5;
        };
        double scoreRed = 1.0 - scoreBlack;

        // 30 - стандартная ставка
        black.setRating(Math.max(0, ratingA + (int) Math.round(30 * (scoreBlack - expectedBlack))));
        red.setRating(Math.max(0, ratingB + (int) Math.round(30 * (scoreRed - expectedRed))));
    }

    private Long idOf(User user) {
        return user == null ? null : user.getId();
    }

    private int ratingOf(Long userId) {
        return currentUserService.getById(userId).getRating();
    }

    private Game getGame(Long gameId) {
        return gameRepository.findById(gameId)
            .orElseThrow(() -> new IllegalStateException("Игра не найдена: " + gameId));
    }

    private PlayerColor randomColor() {
        return RANDOM.nextBoolean() ? PlayerColor.BLACK : PlayerColor.RED;
    }
}
