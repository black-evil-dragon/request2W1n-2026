package com.request2w1n.core.services;

import static com.request2w1n.core.models.enums.PlayerColor.*;
import static com.request2w1n.core.services.GameFixtures.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.request2w1n.core.dto.*;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.models.*;
import com.request2w1n.core.models.BoardState.*;
import com.request2w1n.core.models.enums.*;
import com.request2w1n.core.repositories.GameRepository;

import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;

import java.util.*;

class GameServiceTest {
    GameRepository repository;
    GameService service;
    Game game;
    User owner;

    @BeforeEach
    void setup() {
        repository = mock(GameRepository.class);
        var validator = new PolygonValidationService();
        service =
                new GameService(
                        repository,
                        mock(CurrentUserService.class),
                        validator,
                        new GameMoveAvailability(validator),
                        new BotMovePlanner(validator),
                        mock(BotClient.class),
                        mock(com.request2w1n.core.repositories.GameTurnRepository.class),
                        mock(GameRatingService.class),
                        mock(GameSseService.class),
                        new GameRulesEngine());
        owner = user(1);
        game = new Game();
        game.setId(42L);
        game.setVersion(0L);
        game.setSize(4);
        game.setMode(GameMode.LOCAL);
        game.setStatus(GameStatus.IN_PROGRESS);
        game.setBlackPlayer(owner);
        game.setCurrentTurn(BLACK);
        when(repository.findForUpdate(42L)).thenAnswer(call -> Optional.of(game));
        when(repository.findById(42L)).thenAnswer(call -> Optional.of(game));
        when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    User user(long id) {
        User result = new User();
        result.setId(id);
        result.setEmail("u" + id + "@example.test");
        return result;
    }

    MoveRequest wall(List<Coords> boundary) {
        return new MoveRequest(
                null,
                null,
                boundary.stream().map(p -> new MoveRequest.Coordinate(p.x(), p.y())).toList());
    }

    @Test
    void waitingRoomCanBeCancelledByRedCreatorWithoutOpponent() {
        game.setMode(GameMode.ONLINE);
        game.setStatus(GameStatus.WAITING);
        game.setBlackPlayer(null);
        game.setRedPlayer(owner);
        var cancelled = service.finish(42L, 1L);
        assertEquals(GameStatus.FINISHED, cancelled.status());
        assertNull(cancelled.winner());
        assertNull(cancelled.finishOfferedBy());
        assertEquals(cancelled, service.finish(42L, 1L));
    }

    @Test
    void outsiderCannotCancelWaitingRoomOrMoveLocalGame() {
        assertEquals(
                HttpStatus.FORBIDDEN,
                assertThrows(
                                ApiException.class,
                                () -> service.move(42L, new MoveRequest(0, 0, null), 2L))
                        .getStatus());
        game.setMode(GameMode.ONLINE);
        game.setStatus(GameStatus.WAITING);
        assertEquals(
                HttpStatus.FORBIDDEN,
                assertThrows(ApiException.class, () -> service.finish(42L, 2L)).getStatus());
    }

    @Test
    void finishOnlineNeedsBothPlayersAndCanBeWithdrawn() {
        game.setMode(GameMode.ONLINE);
        game.setRedPlayer(user(2));
        assertEquals(BLACK, service.finish(42L, 1L).finishOfferedBy());
        assertNull(service.finish(42L, 1L).finishOfferedBy());
        service.finish(42L, 1L);
        assertEquals(GameStatus.FINISHED, service.finish(42L, 2L).status());
        assertEquals(GameResult.DRAW, game.getWinner());
    }

    @Test
    void normalMovePassesTurnAndWithdrawsFinishOffer() {
        game.setFinishOfferedBy(RED);
        var response = service.move(42L, new MoveRequest(0, 0, null), 1L);
        assertEquals(RED, response.currentTurn());
        assertNull(response.finishOfferedBy());
        assertEquals(1, response.points().size());
    }

    @Test
    void wallKeepsTurnAndNormalizesClosingVertex() {
        var triangle = coords(0, 0, 1, 0, 0, 1);
        game.setBoardState(board(points(BLACK, triangle)));
        var result = service.move(42L, wall(coords(0, 0, 1, 0, 0, 1, 0, 0)), 1L);
        assertEquals(BLACK, result.currentTurn());
        assertEquals(.5, result.blackScore());
        assertEquals(3, result.walls().getFirst().boundary().size());
    }

    @Test
    void supportsExistingUiSendingAnOccupiedWallVertex() {
        var triangle = coords(0, 0, 1, 0, 0, 1);
        game.setBoardState(board(points(BLACK, triangle)));
        var request = wall(triangle);
        var result = service.move(42L, new MoveRequest(0, 1, request.boundary()), 1L);
        assertEquals(3, result.points().size());
        assertEquals(.5, result.blackScore());
    }

    @Test
    void pointAndWallAreAtomicAndNewPointMustBelongToWall() {
        var triangle = coords(0, 0, 1, 0, 0, 1);
        game.setBoardState(board(points(BLACK, triangle)));
        assertThrows(
                ApiException.class,
                () -> service.move(42L, new MoveRequest(4, 4, wall(triangle).boundary()), 1L));
        assertEquals(3, game.getBoardState().points().size());
        assertTrue(game.getBoardState().walls().isEmpty());
    }

    @Test
    void mayAddNewPointAndCaptureInSameRequest() {
        game.setBoardState(board(points(BLACK, coords(0, 0, 1, 0))));
        var result =
                service.move(
                        42L, new MoveRequest(0, 1, wall(coords(0, 0, 1, 0, 0, 1)).boundary()), 1L);
        assertEquals(3, result.points().size());
        assertEquals(.5, result.blackScore());
    }

    @Test
    void removesCapturedFirstWallButPreservesExternalSecondWallAndRecolorsPoints() {
        game.setSize(6);
        var outer = rectangle(0, 0, 3, 3);
        var inner = coords(1, 1, 2, 1, 1, 2);
        var external = coords(4, 4, 5, 4, 4, 5);
        game.setBoardState(
                board(
                        merge(points(BLACK, outer), points(RED, inner), points(RED, external)),
                        new Wall(RED, inner),
                        new Wall(RED, external)));
        var result = service.move(42L, wall(outer), 1L);
        assertEquals(2, result.walls().size());
        assertEquals(external, result.walls().getFirst().boundary());
        assertEquals(9, result.blackScore());
        assertEquals(.5, result.redScore());
        assertEquals(
                BLACK,
                result.points().stream()
                        .filter(p -> p.x() == 1 && p.y() == 1)
                        .findFirst()
                        .orElseThrow()
                        .color());
    }

    @Test
    void fullFieldDoesNotEndWhileOldPointsCanFormWallAndSkipsBlockedPlayer() {
        List<Point> all = new ArrayList<>();
        for (int y = 0; y <= 4; y++)
            for (int x = 0; x <= 4; x++) if (x != 4 || y != 4) all.add(new Point(x, y, BLACK));
        game.setBoardState(board(all));
        var result = service.move(42L, new MoveRequest(4, 4, null), 1L);
        assertEquals(GameStatus.IN_PROGRESS, result.status());
        assertEquals(BLACK, result.currentTurn());
        assertNull(result.winner());
    }

    @Test
    void fullEnclosureEndsWhenNeitherPlayerHasAnyMove() {
        List<Point> all = new ArrayList<>();
        for (int y = 0; y <= 4; y++) for (int x = 0; x <= 4; x++) all.add(new Point(x, y, BLACK));
        game.setBoardState(board(all));
        var result = service.move(42L, wall(rectangle(0, 0, 4, 4)), 1L);
        assertEquals(GameStatus.FINISHED, result.status());
        assertEquals(GameResult.BLACK, result.winner());
        assertEquals(16, result.blackScore());
    }

    @Test
    void occupiedPointAndPartialCoordinatesAreRejected() {
        game.setBoardState(board(points(BLACK, coords(0, 0))));
        assertThrows(ApiException.class, () -> service.move(42L, new MoveRequest(0, 0, null), 1L));
        assertThrows(
                ApiException.class, () -> service.move(42L, new MoveRequest(0, null, null), 1L));
    }

    @Test
    void staleVersionCannotChangeState() {
        game.setVersion(3L);
        assertEquals(
                HttpStatus.CONFLICT,
                assertThrows(
                                ApiException.class,
                                () -> service.move(42L, new MoveRequest(0, 0, null, 2L), 1L))
                        .getStatus());
        assertTrue(game.getBoardState().points().isEmpty());
    }
}
