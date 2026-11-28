package com.request2w1n.core.services;

import static com.request2w1n.core.models.enums.PlayerColor.*;
import static com.request2w1n.core.services.GameFixtures.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.request2w1n.core.models.*;
import com.request2w1n.core.dto.bot.BotDecision;
import com.request2w1n.core.models.BoardState.*;
import com.request2w1n.core.models.enums.*;
import com.request2w1n.core.repositories.GameRepository;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import tools.jackson.databind.*;

import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("game-test")
class GameApiIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired GameRepository games;
    @Autowired GameService service;
    @MockitoBean BotClient bot;
    @LocalServerPort int port;
    final HttpClient http = HttpClient.newHttpClient();

    record Account(long id, String token) {}

    record Response(int status, JsonNode body) {}

    @BeforeEach
    void clearOwnTestDatabase() {
        jdbc.update("delete from games");
        jdbc.update("delete from refresh_token");
        jdbc.update("delete from users");
    }

    Response call(Account account, String method, String path, Object body) throws Exception {
        var request =
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                        .header("Content-Type", "application/json");
        if (account != null) request.header("Authorization", "Bearer " + account.token());
        request.method(
                method,
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Response(response.statusCode(), json.readTree(response.body()));
    }

    Account user(String name) throws Exception {
        var response =
                call(
                        null,
                        "POST",
                        "/api/auth/signup",
                        Map.of("email", name + "@example.test", "password", "StrongTest123!"));
        assertEquals(200, response.status(), response.body().toString());
        return new Account(
                response.body().path("user").path("id").asLong(),
                response.body().path("token").asString());
    }

    JsonNode create(Account owner, String mode, int size) throws Exception {
        var response = call(owner, "POST", "/api/games", Map.of("mode", mode, "size", size));
        assertEquals(200, response.status(), response.body().toString());
        return response.body();
    }

    long id(JsonNode game) {
        return game.path("id").asLong();
    }

    JsonNode get(Account who, long id) throws Exception {
        var response = call(who, "GET", "/api/games/" + id, null);
        assertEquals(200, response.status());
        return response.body();
    }

    Game seeded(Account owner, List<Point> points, Wall... walls) throws Exception {
        long id = id(create(owner, "LOCAL", 6));
        var game = games.findById(id).orElseThrow();
        game.setCurrentTurn(BLACK);
        game.setBoardState(board(points, walls));
        return games.saveAndFlush(game);
    }

    @Test
    void listsAllStatusesAndModesAndCombinesFilters() throws Exception {
        var a = user("a");
        var b = user("b");
        var waiting = create(a, "ONLINE", 4);
        var active = create(b, "LOCAL", 10);
        var closed = create(a, "ONLINE", 10);
        assertEquals(200, call(a, "POST", "/api/games/" + id(closed) + "/finish", null).status());
        var all = call(a, "GET", "/api/games", null);
        assertEquals(200, all.status());
        assertEquals(3, all.body().size());
        assertTrue(all.body().get(0).has("status"));
        assertTrue(all.body().get(0).has("blackPlayerId"));
        var filtered =
                call(a, "GET", "/api/games?status=WAITING&mode=ONLINE&size=4&mine=true", null);
        assertEquals(1, filtered.body().size());
        assertEquals(id(waiting), filtered.body().get(0).path("id").asLong());
        assertEquals(
                1, call(a, "GET", "/api/games?mode=LOCAL&playerId=" + b.id(), null).body().size());
        assertEquals(1, call(a, "GET", "/api/games?status=FINISHED", null).body().size());
        assertEquals(0, call(a, "GET", "/api/games?status=WAITING&mode=LOCAL", null).body().size());
        assertEquals(200, call(a, "GET", "/api/games/" + id(active), null).status());
    }

    @Test
    void listsBotGamesAndRejectsBotTurnsQueuedBeforeADifficultyChange() throws Exception {
        var owner = user("owner");
        var outsider = user("outsider");
        var created = call(owner, "POST", "/api/games",
                Map.of("mode", "BOT", "size", 4, "botDifficulty", "EASY"));
        assertEquals(200, created.status());
        String path = "/api/games/" + id(created.body());
        assertEquals(id(created.body()),
                call(owner, "GET", "/api/games?mine=true&mode=BOT", null)
                        .body().get(0).path("id").asLong());
        assertEquals(0, call(outsider, "GET", "/api/games?mine=true&mode=BOT", null).body().size());

        var moved = call(owner, "POST", path + "/move",
                Map.of("x", 0, "y", 0, "version", created.body().path("version").asLong()));
        assertEquals(200, moved.status());
        long queuedVersion = moved.body().path("version").asLong();
        assertEquals(403, call(outsider, "PATCH", path + "/bot/difficulty", Map.of("difficulty", "MAX")).status());
        var updated = call(owner, "PATCH", path + "/bot/difficulty", Map.of("difficulty", "MAX"));
        assertEquals(200, updated.status());
        assertEquals("MAX", updated.body().path("botDifficulty").asString());
        assertEquals(409, call(owner, "POST", path + "/bot/turn",
                Map.of("version", queuedVersion)).status());
        assertEquals(1, get(owner, id(created.body())).path("points").size());
    }

    @Test
    void appliesTurnPresetsStartsAfterJoinAndPassesExpiredTurns() throws Exception {
        var owner = user("owner");
        var opponent = user("opponent");
        for (var preset : Map.of("FAST", 10, "STANDARD", 30, "LONG", 60).entrySet()) {
            var game = call(owner, "POST", "/api/games",
                    Map.of("mode", "LOCAL", "size", 4, "turnTime", preset.getKey())).body();
            var now = java.time.Instant.parse(game.path("serverTime").asString());
            var deadline = java.time.Instant.parse(game.path("turnDeadline").asString());
            assertEquals(preset.getValue() * 1000d, java.time.Duration.between(now, deadline).toMillis(), 1000);
        }
        assertTrue(create(owner, "LOCAL", 4).path("turnDeadline").isNull());
        assertEquals(400, call(owner, "POST", "/api/games",
                Map.of("mode", "LOCAL", "size", 4, "turnTime", "OTHER")).status());

        var waiting = call(owner, "POST", "/api/games",
                Map.of("mode", "ONLINE", "size", 4, "turnTime", "FAST")).body();
        assertTrue(waiting.path("turnDeadline").isNull());
        long room = id(waiting);
        var joined = call(opponent, "POST", "/api/games/" + room + "/join", null).body();
        assertFalse(joined.path("turnDeadline").isNull());
        var actor = joined.path("currentTurn").asString();
        long version = joined.path("version").asLong();
        var mover = (actor.equals("BLACK") ? joined.path("blackPlayerId") : joined.path("redPlayerId"))
                .asLong() == owner.id() ? owner : opponent;
        jdbc.update("update games set turn_deadline = now() - interval '1 second' where id = ?", room);
        assertEquals(409, call(mover, "POST", "/api/games/" + room + "/move",
                Map.of("x", 0, "y", 0, "version", version)).status());
        var advanced = get(owner, room);
        for (int attempt = 0; attempt < 40 && advanced.path("version").asLong() == version; attempt++) {
            Thread.sleep(75);
            advanced = get(owner, room);
        }
        assertEquals(version + 1, advanced.path("version").asLong());
        assertEquals(0, advanced.path("turnNumber").asInt());
        assertNotEquals(actor, advanced.path("currentTurn").asString());
        assertEquals(0, advanced.path("points").size());
        assertEquals(200, call(mover, "POST", "/api/games/" + room + "/leave", null).status());
        var frames = call(owner, "GET", "/api/games/" + room + "/replay", null).body().path("frames");
        assertTrue(frames.isEmpty());
    }

    @Test
    void archivesActualMovesAndShowsWhoLeftInHistory() throws Exception {
        var owner = user("owner");
        var other = user("other");
        var created = create(owner, "LOCAL", 4);
        long room = id(created);
        String path = "/api/games/" + room;
        assertEquals(400, call(owner, "GET", path + "/replay", null).status());

        var polygon = coords(1, 0, 2, 0, 3, 1, 2, 2, 1, 1);
        for (int i = 0; i < polygon.size() - 1; i++) {
            var point = polygon.get(i);
            assertEquals(200, call(owner, "POST", path + "/move",
                    Map.of("x", point.x(), "y", point.y())).status());
            assertEquals(200, call(owner, "POST", path + "/move", Map.of("x", i, "y", 4)).status());
        }
        var last = polygon.getLast();
        assertEquals(200, call(owner, "POST", path + "/move",
                Map.of("x", last.x(), "y", last.y(), "boundary", polygon)).status());
        assertEquals(403, call(other, "POST", path + "/leave", null).status());
        var left = call(owner, "POST", path + "/leave", null);
        assertEquals(200, left.status());
        assertEquals("BLACK", left.body().path("leftBy").asString());
        assertEquals("RED", left.body().path("winner").asString());
        assertEquals(403, call(other, "GET", path + "/replay", null).status());

        var replay = call(owner, "GET", path + "/replay?after=8", null);
        assertEquals(200, replay.status());
        assertEquals(9, replay.body().path("totalTurns").asInt());
        var frames = replay.body().path("frames");
        assertEquals(1, frames.size());
        assertEquals(9, frames.get(0).path("number").asInt());
        assertEquals(2.5, frames.get(0).path("wallArea").asDouble());
        assertEquals(1, frames.get(0).path("board").path("walls").size());
        var history = call(owner, "GET", "/api/games/history", null).body().path("games");
        assertEquals(room, history.get(0).path("id").asLong());
        assertEquals("BLACK", history.get(0).path("leftBy").asString());
        assertTrue(call(other, "GET", "/api/games/history", null).body().path("games").isEmpty());
    }

    @Test
    void createsUniqueTreasureCellsAndPersistsWeightedScoresInReplay() throws Exception {
        var owner = user("owner");
        var created = call(owner, "POST", "/api/games",
                Map.of("mode", "LOCAL", "size", 4, "bonusPointsCount", 10, "firstPlayer", "RED"));
        assertEquals(200, created.status());
        assertEquals("RED", created.body().path("currentTurn").asString());
        var cells = created.body().path("treasures");
        assertEquals(10, cells.size());
        var unique = new HashSet<List<Integer>>();
        for (var cell : cells) {
            int x = cell.path("x").asInt(), y = cell.path("y").asInt();
            assertTrue(x >= 0 && x < 4 && y >= 0 && y < 4);
            assertTrue(unique.add(List.of(x, y)));
        }
        assertEquals(400, call(owner, "POST", "/api/games",
                Map.of("mode", "LOCAL", "size", 4, "bonusPointsCount", 11)).status());

        var board = games.findById(id(created.body())).orElseThrow();
        board.setTreasures(List.of(new Coords(0, 0)));
        board.setBoardState(board(points(RED, coords(0, 0, 1, 0, 0, 1))));
        games.saveAndFlush(board);
        String path = "/api/games/" + board.getId();
        var half = call(owner, "POST", path + "/move", Map.of("boundary", coords(0, 0, 1, 0, 0, 1)));
        assertEquals(200, half.status());
        assertEquals(2, half.body().path("redScore").asDouble());
        assertEquals("RED", half.body().path("currentTurn").asString());
        var full = call(owner, "POST", path + "/move",
                Map.of("x", 1, "y", 1, "boundary", coords(0, 0, 1, 0, 1, 1, 0, 1)));
        assertEquals(200, full.status());
        assertEquals(5, full.body().path("redScore").asDouble());
        assertEquals("BLACK", full.body().path("currentTurn").asString());
        assertEquals(200, call(owner, "POST", path + "/finish", null).status());
        var replay = call(owner, "GET", path + "/replay", null).body().path("frames");
        assertEquals(2, replay.get(0).path("redScore").asDouble());
        assertEquals(5, replay.get(1).path("redScore").asDouble());
    }

    @Test
    void ratesCompletedOnlineMatchesExactlyOnceEvenWhenTheyFinishConcurrently() throws Exception {
        var winner = user("winner");
        var loser = user("loser");
        long first = id(create(winner, "ONLINE", 4));
        long second = id(create(winner, "ONLINE", 4));
        for (long room : List.of(first, second))
            assertEquals(200, call(loser, "POST", "/api/games/" + room + "/join", null).status());
        try (var pool = Executors.newFixedThreadPool(2)) {
            var one = pool.submit(() -> call(loser, "POST", "/api/games/" + first + "/leave", null));
            var two = pool.submit(() -> call(loser, "POST", "/api/games/" + second + "/leave", null));
            assertEquals(200, one.get(10, TimeUnit.SECONDS).status());
            assertEquals(200, two.get(10, TimeUnit.SECONDS).status());
        }
        assertEquals(200, call(loser, "POST", "/api/games/" + second + "/leave", null).status());
        long cancelled = id(create(winner, "ONLINE", 4));
        assertEquals(200, call(winner, "POST", "/api/games/" + cancelled + "/finish", null).status());
        long local = id(create(winner, "LOCAL", 4));
        assertEquals(200, call(winner, "POST", "/api/games/" + local + "/finish", null).status());
        var ranks = call(winner, "GET", "/api/leaderboard", null).body();
        assertEquals(winner.id(), ranks.get(0).path("id").asLong());
        assertEquals(1029, ranks.get(0).path("rating").asInt());
        assertEquals(loser.id(), ranks.get(1).path("id").asLong());
        assertEquals(971, ranks.get(1).path("rating").asInt());
        for (var player : List.of(winner, loser)) {
            var history = call(player, "GET", "/api/games/history", null).body();
            boolean won = player.equals(winner);
            assertEquals(won ? 1029 : 971, history.path("rating").asInt());
            var deltas = new java.util.ArrayList<Integer>();
            for (var entry : history.path("games")) {
                long gameId = entry.path("id").asLong();
                if (gameId == first || gameId == second) deltas.add(entry.path("ratingDelta").asInt());
                else assertTrue(entry.path("ratingDelta").isNull());
            }
            deltas.sort(Integer::compareTo);
            assertEquals(won ? List.of(14, 15) : List.of(-15, -14), deltas);
        }
    }

    @Test
    void countsOnlineAccountsOnceAcrossRepeatedHeartbeats() throws Exception {
        var first = user("first");
        var second = user("second");
        String path = "/api/players/heartbeat";
        long initial = call(first, "POST", path, null).body().path("count").asLong();
        assertTrue(initial > 0);
        assertEquals(initial, call(first, "POST", path, null).body().path("count").asLong());
        assertEquals(initial + 1, call(second, "POST", path, null).body().path("count").asLong());
    }

    @Test
    void historyShowsWhenAndAgainstWhomTheOnlineGameWasPlayed() throws Exception {
        var owner = user("owner");
        var opponent = user("opponent");
        var room = create(owner, "ONLINE", 4);
        String path = "/api/games/" + id(room);
        var joined = call(opponent, "POST", path + "/join", null).body();
        assertEquals(200, call(owner, "POST", path + "/leave", null).status());
        for (var player : List.of(owner, opponent)) {
            var entries = call(player, "GET", "/api/games/history", null).body().path("games");
            var item = entries.get(0);
            assertEquals(id(room), item.path("id").asLong());
            assertEquals(joined.path("createdAt").asString(), item.path("createdAt").asString());
            assertEquals("ONLINE", item.path("mode").asString());
            assertEquals(joined.path("blackPlayerEmail"), item.path("blackPlayerEmail"));
            assertEquals(joined.path("redPlayerEmail"), item.path("redPlayerEmail"));
            assertEquals("FINISHED", item.path("status").asString());
        }
    }

    @Test
    void playsDemoForBothColorsUsingTheirChosenStrategiesAndKeepsAReplay() throws Exception {
        var owner = user("owner");
        var other = user("other");
        var strategies = new ArrayList<String>();
        when(bot.choose(any())).thenAnswer(invocation -> {
            com.request2w1n.core.dto.bot.BotChoiceRequest request = invocation.getArgument(0);
            strategies.add(request.difficulty());
            return new BotDecision(request.options().getFirst().id(), 0);
        });
        var created = call(owner, "POST", "/api/games", Map.of("mode", "DEMO", "size", 4,
                "firstPlayer", "BLACK", "blackBotDifficulty", "EASY", "botDifficulty", "MAX", "turnTime", "FAST"));
        assertEquals(200, created.status());
        var start = created.body();
        assertEquals("EASY", start.path("blackBotDifficulty").asString());
        assertEquals("MAX", start.path("botDifficulty").asString());
        assertTrue(start.path("turnDeadline").isNull());
        String path = "/api/games/" + id(start);
        assertEquals(400, call(owner, "POST", path + "/move", Map.of("x", 0, "y", 0)).status());
        long version = start.path("version").asLong();
        assertEquals(403, call(other, "POST", path + "/bot/turn", Map.of("version", version)).status());
        var black = call(owner, "POST", path + "/bot/turn", Map.of("version", version));
        assertEquals(200, black.status());
        assertEquals("BLACK", black.body().path("game").path("points").get(0).path("color").asString());
        assertEquals(409, call(owner, "POST", path + "/bot/turn", Map.of("version", version)).status());
        var red = call(owner, "POST", path + "/bot/turn",
                Map.of("version", black.body().path("game").path("version").asLong()));
        assertEquals(200, red.status());
        assertEquals("RED", red.body().path("game").path("points").get(1).path("color").asString());
        assertEquals(List.of("EASY", "MAX"), strategies);
        assertEquals(200, call(owner, "POST", path + "/finish", null).status());
        var replay = call(owner, "GET", path + "/replay", null);
        assertEquals(200, replay.status());
        assertEquals(2, replay.body().path("totalTurns").asInt());
    }

    @Test
    void participantFilterFindsCreatorInEitherSeatAndEmptyOtherSeat() throws Exception {
        var a = user("a");
        var response = create(a, "ONLINE", 4);
        var game = games.findById(id(response)).orElseThrow();
        var creator = game.getBlackPlayer() != null ? game.getBlackPlayer() : game.getRedPlayer();
        game.setBlackPlayer(null);
        game.setRedPlayer(creator);
        games.saveAndFlush(game);
        var found = call(a, "GET", "/api/games?playerId=" + a.id(), null);
        assertEquals(1, found.body().size());
        assertEquals(1, call(a, "GET", "/api/games?mine=true", null).body().size());
    }

    @Test
    void paginationHasStableOrderingEvenWithSameTimestamp() throws Exception {
        var a = user("a");
        var first = create(a, "ONLINE", 4);
        var second = create(a, "LOCAL", 4);
        var third = create(a, "ONLINE", 4);
        jdbc.update("update games set created_at='2026-11-28 00:00:00'");
        var page0 = call(a, "GET", "/api/games?page=0&limit=1", null);
        var page1 = call(a, "GET", "/api/games?page=1&limit=1", null);
        assertEquals(id(third), page0.body().get(0).path("id").asLong());
        assertEquals(id(second), page1.body().get(0).path("id").asLong());
        assertEquals(0, call(a, "GET", "/api/games?page=99&limit=1", null).body().size());
        assertNotEquals(id(first), page0.body().get(0).path("id").asLong());
    }

    @Test
    void validatesFiltersAndRequiresExistingJwtAuthentication() throws Exception {
        var a = user("a");
        for (String query :
                List.of(
                        "limit=0",
                        "limit=101",
                        "page=-1",
                        "size=3",
                        "size=21",
                        "playerId=0",
                        "status=INVALID",
                        "mode=INVALID",
                        "mine=true&playerId=999999"))
            assertEquals(400, call(a, "GET", "/api/games?" + query, null).status(), query);
        assertEquals(401, call(null, "GET", "/api/games", null).status());
    }

    @Test
    void waitingCanBeCancelledOnlyByCreatorAndDisappearsFromLobby() throws Exception {
        var a = user("a");
        var b = user("b");
        long id = id(create(a, "ONLINE", 4));
        var lobby = call(a, "GET", "/api/games/waiting", null).body().get(0);
        assertEquals("WAITING", lobby.path("status").asString());
        assertEquals(a.id(), lobby.path("creatorId").asLong());
        assertTrue(lobby.path("blackPlayerId").isNull() || lobby.path("redPlayerId").isNull());
        assertTrue(
                lobby.path("blackPlayerId").asLong(0) == a.id()
                        || lobby.path("redPlayerId").asLong(0) == a.id());
        assertEquals(403, call(b, "POST", "/api/games/" + id + "/finish", null).status());
        var finish = call(a, "POST", "/api/games/" + id + "/finish", null);
        assertEquals(200, finish.status());
        assertEquals("FINISHED", finish.body().path("status").asString());
        assertTrue(finish.body().path("winner").isNull());
        assertEquals(0, call(a, "GET", "/api/games/waiting", null).body().size());
        assertEquals(200, call(a, "POST", "/api/games/" + id + "/finish", null).status());
        assertEquals(400, call(b, "POST", "/api/games/" + id + "/join", null).status());
        assertEquals(
                400,
                call(a, "POST", "/api/games/" + id + "/move", Map.of("x", 0, "y", 0)).status());
    }

    @Test
    void localGameAndOnlineGameFinishUsingTheirExistingProtocols() throws Exception {
        var a = user("a");
        var b = user("b");
        long local = id(create(a, "LOCAL", 4));
        assertEquals(403, call(b, "POST", "/api/games/" + local + "/finish", null).status());
        assertEquals(
                "DRAW",
                call(a, "POST", "/api/games/" + local + "/finish", null)
                        .body()
                        .path("winner")
                        .asString());
        long online = id(create(a, "ONLINE", 4));
        call(b, "POST", "/api/games/" + online + "/join", null);
        var offer = call(a, "POST", "/api/games/" + online + "/finish", null);
        assertEquals("IN_PROGRESS", offer.body().path("status").asString());
        assertEquals(
                "FINISHED",
                call(b, "POST", "/api/games/" + online + "/finish", null)
                        .body()
                        .path("status")
                        .asString());
    }

    @Test
    void rejectsMalformedMovesWithoutAdvancingVersionOrChangingBoard() throws Exception {
        var a = user("a");
        long id = id(create(a, "LOCAL", 4));
        var initial = get(a, id);
        long version = initial.path("version").asLong();
        for (Object body :
                List.of(
                        Map.of("x", 1),
                        Map.of("y", 1),
                        Map.of("x", -1, "y", 0),
                        Map.of("x", 5, "y", 0),
                        Map.of(),
                        Collections.singletonMap("boundary", Arrays.asList((Object) null))))
            assertEquals(400, call(a, "POST", "/api/games/" + id + "/move", body).status());
        var current = get(a, id);
        assertEquals(version, current.path("version").asLong());
        assertEquals(0, current.path("points").size());
    }

    @Test
    void wallFromExistingUiPayloadWorksAndInvalidWallRollsBack() throws Exception {
        var a = user("a");
        var triangle = coords(0, 0, 1, 0, 0, 1);
        var game = seeded(a, points(BLACK, triangle));
        var result =
                call(
                        a,
                        "POST",
                        "/api/games/" + game.getId() + "/move",
                        Map.of("x", 0, "y", 1, "boundary", triangle));
        assertEquals(200, result.status(), result.body().toString());
        assertEquals(.5, result.body().path("blackScore").asDouble());
        assertEquals(3, result.body().path("points").size());
        long version = result.body().path("version").asLong();
        var invalid =
                call(
                        a,
                        "POST",
                        "/api/games/" + game.getId() + "/move",
                        Map.of("x", 4, "y", 4, "boundary", triangle));
        assertEquals(400, invalid.status());
        assertEquals(version, get(a, game.getId()).path("version").asLong());
        assertEquals(3, get(a, game.getId()).path("points").size());
    }

    @Test
    void realJsonbCaptureRemovesRightWallsAndPersistsRecoloredPointsAndScore() throws Exception {
        var a = user("a");
        var outer = rectangle(0, 0, 3, 3);
        var inner = coords(1, 1, 2, 1, 1, 2);
        var external = coords(4, 4, 5, 4, 4, 5);
        var game =
                seeded(
                        a,
                        merge(points(BLACK, outer), points(RED, inner), points(RED, external)),
                        new Wall(RED, inner),
                        new Wall(RED, external));
        var result =
                call(a, "POST", "/api/games/" + game.getId() + "/move", Map.of("boundary", outer));
        assertEquals(200, result.status(), result.body().toString());
        var saved = get(a, game.getId());
        assertEquals(9, saved.path("blackScore").asDouble());
        assertEquals(.5, saved.path("redScore").asDouble());
        assertEquals(2, saved.path("walls").size());
        assertEquals(
                PolygonGeometry.area(external),
                games.findById(game.getId()).orElseThrow().getRedScore());
    }

    @Test
    void crossingWallIsRejectedAtHttpBoundary() throws Exception {
        var a = user("a");
        var bow = coords(0, 0, 1, 1, 1, 0, 0, 1);
        var game = seeded(a, points(BLACK, bow));
        assertEquals(
                400,
                call(a, "POST", "/api/games/" + game.getId() + "/move", Map.of("boundary", bow))
                        .status());
        assertEquals(0, get(a, game.getId()).path("walls").size());
    }

    @Test
    void missingGameIs404AndOutsiderCannotMoveLocalGame() throws Exception {
        var a = user("a");
        var b = user("b");
        long id = id(create(a, "LOCAL", 4));
        assertEquals(404, call(a, "GET", "/api/games/999999999", null).status());
        assertEquals(404, call(a, "POST", "/api/games/999999999/join", null).status());
        assertEquals(
                403,
                call(b, "POST", "/api/games/" + id + "/move", Map.of("x", 0, "y", 0)).status());
    }

    @Test
    void concurrentJoinsDoNotOverwriteOneAnother() throws Exception {
        var a = user("a");
        var b = user("b");
        var c = user("c");
        long id = id(create(a, "ONLINE", 4));
        try (var pool = Executors.newFixedThreadPool(2)) {
            var one = pool.submit(() -> call(b, "POST", "/api/games/" + id + "/join", null));
            var two = pool.submit(() -> call(c, "POST", "/api/games/" + id + "/join", null));
            var statuses =
                    List.of(
                            one.get(15, TimeUnit.SECONDS).status(),
                            two.get(15, TimeUnit.SECONDS).status());
            assertEquals(1, statuses.stream().filter(code -> code == 200).count());
            assertTrue(
                    statuses.stream().allMatch(code -> code == 200 || code == 400 || code == 409));
        }
        var saved = get(a, id);
        Set<Long> players =
                Set.of(saved.path("blackPlayerId").asLong(), saved.path("redPlayerId").asLong());
        assertTrue(players.contains(a.id()));
        assertEquals(
                1,
                players.stream().filter(idValue -> idValue == b.id() || idValue == c.id()).count());
    }

    @Test
    void concurrentMovesWithSameVersionOnlyApplyOnce() throws Exception {
        var a = user("a");
        var initial = create(a, "LOCAL", 4);
        long id = id(initial), version = initial.path("version").asLong();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var one =
                    pool.submit(
                            () ->
                                    call(
                                            a,
                                            "POST",
                                            "/api/games/" + id + "/move",
                                            Map.of("x", 0, "y", 0, "version", version)));
            var two =
                    pool.submit(
                            () ->
                                    call(
                                            a,
                                            "POST",
                                            "/api/games/" + id + "/move",
                                            Map.of("x", 1, "y", 0, "version", version)));
            Set<Integer> statuses =
                    Set.of(
                            one.get(15, TimeUnit.SECONDS).status(),
                            two.get(15, TimeUnit.SECONDS).status());
            assertEquals(Set.of(200, 409), statuses);
        }
        var saved = get(a, id);
        assertEquals(1, saved.path("points").size());
        assertTrue(saved.path("version").asLong() > version);
    }

    @Test
    void waitingCancellationRacingWithJoinKeepsConsistentState() throws Exception {
        var a = user("a");
        var b = user("b");
        long id = id(create(a, "ONLINE", 4));
        Response joined;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var join = pool.submit(() -> call(b, "POST", "/api/games/" + id + "/join", null));
            var finish = pool.submit(() -> call(a, "POST", "/api/games/" + id + "/finish", null));
            joined = join.get(15, TimeUnit.SECONDS);
            assertEquals(200, finish.get(15, TimeUnit.SECONDS).status());
        }
        var saved = get(a, id);
        if (joined.status() == 200) {
            assertEquals("IN_PROGRESS", saved.path("status").asString());
            assertFalse(saved.path("blackPlayerId").isNull());
            assertFalse(saved.path("redPlayerId").isNull());
            assertFalse(saved.path("finishOfferedBy").isNull());
        } else {
            assertEquals("FINISHED", saved.path("status").asString());
            assertTrue(saved.path("winner").isNull());
            assertTrue(saved.path("blackPlayerId").isNull() || saved.path("redPlayerId").isNull());
        }
    }
}
